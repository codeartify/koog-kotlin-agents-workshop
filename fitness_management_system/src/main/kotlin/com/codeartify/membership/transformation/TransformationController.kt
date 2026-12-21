package com.codeartify.membership.transformation

import com.codeartify.membership.Language
import com.codeartify.membership.customer_cache.CustomerCacheRepository
import com.fasterxml.jackson.databind.ObjectMapper
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.core.io.ClassPathResource
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator
import org.springframework.stereotype.Repository
import org.springframework.web.bind.annotation.*
import org.springframework.web.server.ResponseStatusException
import java.time.LocalDate
import java.time.Period

data class Member(val id: String, val name: String, val age: Int)
data class Review(
    val intake: Intake, val plan: Plan, val confirmed: Boolean,
    val supplements: SupplementReview = SupplementReview(),
    // Snapshots written before localisation were English.
    val language: Language = Language.ENGLISH
)
data class Entry(val id: Long, val review: Review)
data class RequestDraft(
    val intake: Intake, val useAgent: Boolean = false,
    val topics: Set<CoachingTopic> = emptySet(), val permission: Permission? = null
)

@Repository
class ReviewStore(private val db: JdbcTemplate, private val json: ObjectMapper) : ApplicationRunner {
    override fun run(args: ApplicationArguments) {
        ResourceDatabasePopulator(ClassPathResource("transformation.sql")).execute(requireNotNull(db.dataSource))
    }

    fun catalog() = Catalog(
        db.query("select * from transformation_item where active order by kind,id") { r, _ ->
            Item(r.getString("id"), r.getString("kind"), r.getString("label"), r.getObject("chf") as Int?)
        },
        db.query("select * from transformation_guide where active order by id") { r, _ ->
            Guide(r.getString("id"), r.getString("title"), r.getString("instruction"), r.getString("source"))
        }
    )

    fun history(id: String) = db.query(
        "select id,snapshot from transformation_review where customer_id=? order by id desc",
        { r, _ -> Entry(r.getLong("id"), json.readValue(r.getString("snapshot"), Review::class.java)) }, id
    )

    fun append(id: String, review: Review): Long = requireNotNull(db.queryForObject(
        "insert into transformation_review(customer_id,snapshot) values (?,?::jsonb) returning id",
        Long::class.java, id, json.writeValueAsString(review)
    ))
}

@RestController
@RequestMapping("/api/transformations")
class TransformationController(
    private val customers: CustomerCacheRepository, private val store: ReviewStore,
    private val agent: CloudPlanner, private val permissions: PlanningPermissions,
    @org.springframework.beans.factory.annotation.Value("\${app.planning.cloud-approved:false}") private val cloudApproved: Boolean
) {
    @GetMapping("/catalog")
    fun catalog(@RequestHeader("Accept-Language", required = false) language: String?) = store.catalog().localized(Language.from(language))

    @GetMapping("/members")
    fun members() = customers.findAllByOrderByNameAsc().map {
        Member(it.id, it.name, Period.between(it.dateOfBirth, LocalDate.now()).years)
    }.filter { it.age in 18..100 }

    @GetMapping("/{id}/history")
    fun history(@PathVariable id: String) = store.history(id)

    private fun member(id: String) = customers.findById(id).orElseThrow {
        ResponseStatusException(HttpStatus.NOT_FOUND)
    }.also { if (Period.between(it.dateOfBirth, LocalDate.now()).years !in 18..100) throw PlanValidation(listOf("Select a customer aged 18 to 100.")) }

    @PostMapping("/{id}/preview")
    fun preview(@RequestHeader("Accept-Language", required = false) language: String?, @PathVariable id: String, @RequestBody request: RequestDraft): Preview {
        member(id)
        val disclosure = Disclosure.prepare(catalog(language), request.intake, request.topics, Language.from(language))
        return permissions.preview(id, disclosure, cloudApproved && agent.available())
    }

    @PostMapping("/{id}/draft")
    suspend fun draft(@RequestHeader("Accept-Language", required = false) language: String?, @PathVariable id: String, @RequestBody request: RequestDraft): Draft {
        member(id)
        val c = catalog(language)
        val i = request.intake
        if (!request.useAgent) {
            c.checkIntake(i)
            return Draft(template(c, i, Language.from(language)).also { c.validate(i, it, draft = true) }, listOf("Local template"))
        }
        val data = Disclosure.prepare(c, i, request.topics, Language.from(language))
        if (!cloudApproved || !agent.available()) throw ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE)
        permissions.attest(id, data, request.permission)
        val (proposal, trace) = agent.propose(data)
        return try {
            verifiedDraft(c, i, proposal, trace)
        } catch (_: IllegalArgumentException) {
            throw ResponseStatusException(HttpStatus.BAD_GATEWAY, "Unverified proposal")
        }
    }

    @PostMapping("/supplements")
    fun supplements(@RequestHeader("Accept-Language", required = false) language: String?, @RequestBody request: SupplementRequest): List<SupplementOption> {
        if (request.proteinTarget !in 20..400) throw PlanValidation(listOf("Check the daily protein target."))
        return request.review.suggestions(store.catalog(), request.proteinTarget, Language.from(language))
    }

    @PostMapping("/{id}/reviews")
    fun save(@PathVariable id: String, @RequestBody review: Review): Long {
        member(id)
        if (!review.confirmed) throw PlanValidation(listOf("Confirm the trainer review before saving."))
        val catalog = store.catalog()
        catalog.validate(review.intake, review.plan)
        review.supplements.approved(catalog, review.plan.macros.protein)
        return store.append(id, review)
    }

    @GetMapping("/{id}/reviews/{version}/pdf")
    fun pdf(@PathVariable id: String, @PathVariable version: Long): ResponseEntity<ByteArray> {
        val name = member(id).name
        val saved = history(id).find { it.id == version }?.review ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        val c = store.catalog().localized(saved.language)
        if (!saved.confirmed) throw PlanValidation(listOf("Confirm the trainer review before export."))
        c.validate(saved.intake, saved.plan)
        return ResponseEntity.ok().header("Content-Disposition", "attachment; filename=transformation-$version.pdf")
            .header("Cache-Control", "no-store").header("Content-Type", "application/pdf")
            .body(customerPdf(name, saved, c))
    }

    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException::class)
    fun malformed() = ResponseEntity.badRequest().build<Void>()

    @ExceptionHandler(PlanValidation::class)
    fun invalid(error: PlanValidation, request: jakarta.servlet.http.HttpServletRequest) = ResponseEntity.unprocessableEntity()
        .body(mapOf("issues" to error.issues.map { Language.from(request.getHeader("Accept-Language")).validationMessage(it) }))
}
