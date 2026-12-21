package com.codeartify.membership.transformation

import com.fasterxml.jackson.databind.JsonNode
import com.codeartify.membership.Language
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.apache.pdfbox.Loader
import org.apache.pdfbox.text.PDFTextStripper
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.client.TestRestTemplate
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary
import java.time.LocalDate
import java.util.UUID

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = [
        "app.seed.enabled=false",
        "spring.kafka.listener.auto-startup=false",
        "ai.koog.google.enabled=false",
        "app.planning.cloud-approved=true"
    ]
)
class TransformationHttpTest(
    @Autowired private val http: TestRestTemplate,
    @Autowired private val db: org.springframework.jdbc.core.JdbcTemplate
) {
    @TestConfiguration
    class TestCloud {
        @Bean
        @Primary
        fun planner() = object : CloudPlanner {
            override fun available() = true
            override suspend fun propose(data: Disclosure): Pair<AgentProposal, List<String>> {
                val exercises = data.brief.selected.map { Exercise(it, 1, 5, "A") }
                val proposal = Plan(
                    listOf(Phase(12, "Practise", exercises)), listOf(12),
                    "Meals", "Sleep", "Walk", "Track", Macros(0, 0, 0), listOf("assessment"), "Standalone"
                )
                return AgentProposal(proposal, emptyList()) to emptyList()
            }
        }
    }

    @Test
    fun `preview shares only the coaching brief and approved reference data`() {
        val member = registerMember()
        val intake = assessment().copy(notes = "private@example.org", history = "Private surgery")
        val request = RequestDraft(intake, topics = setOf(CoachingTopic.MOBILITY))

        val response = http.postForEntity("$member/preview", request, JsonNode::class.java)

        assertThat(response.headers.cacheControl).contains("no-store")
        val disclosure = response.body!!.path("disclosure")
        assertThat(disclosure.path("brief").path("topics").first().asText()).isEqualTo("MOBILITY")
        assertThat(disclosure.toString()).doesNotContain("private@example.org", "Private surgery", "Left shoulder",
            "2025-01-15", "2400", member.substringAfterLast('/'))
        assertThat(history(member)).isEmpty()
    }

    @Test
    fun `permission is explicit and bound to one customer and one previewed plan request`() {
        val member = registerMember()
        val other = registerMember()
        val request = RequestDraft(assessment(), useAgent = true)
        val preview = http.postForObject("$member/preview", request, Preview::class.java)!!
        val permission = Permission(preview.token, true)
        val agreed = request.copy(permission = permission)

        fun reject(target: String, draft: RequestDraft) {
            val response = http.postForEntity("$target/draft", draft, JsonNode::class.java)
            assertThat(response.statusCode.value()).isEqualTo(422)
        }
        reject(member, request)
        reject(member, request.copy(permission = permission.copy(customerAgreed = false)))
        reject(other, agreed)
        reject(member, agreed.copy(topics = setOf(CoachingTopic.BEGINNER)))
        reject(member, agreed.copy(intake = assessment().copy(days = 3)))

        val draft = http.postForObject("$member/draft", agreed, Draft::class.java)!!
        assertThat(draft.plan.macros.calories).isEqualTo(2400)
        reject(member, agreed)
    }

    @Test
    fun `expired permission cannot generate a plan`() {
        val member = registerMember()
        val request = RequestDraft(assessment(), useAgent = true)
        val token = http.postForObject("$member/preview", request, Preview::class.java)!!.token
        db.update("update transformation_ai_permission set expires_at = now() - interval '1 second' where token = ?", token)

        val expired = request.copy(permission = Permission(token, true))
        val response = http.postForEntity("$member/draft", expired, JsonNode::class.java)

        assertThat(response.statusCode.value()).isEqualTo(422)
    }

    @Test
    fun `a custom topic cannot carry personal text to the model or the error response`() {
        val member = registerMember()
        val request = mapOf("intake" to assessment(), "topics" to listOf("private@example.org"))

        val response = http.postForEntity("$member/preview", request, String::class.java)

        assertThat(response.statusCode).isEqualTo(HttpStatus.BAD_REQUEST)
        assertThat(response.body.orEmpty()).doesNotContain("private@example.org")
    }

    @Test
    fun `the trainer can keep a supplement discussion private or share a reviewed product`() {
        val member = registerMember()
        val intake = assessment()
        val plan = draft(member, intake)
        val screening = SupplementReview(
            interested = true, suitabilityChecked = true, dairySuitable = true, foodProtein = 95
        )
        val options = http.postForObject("/api/transformations/supplements",
            SupplementRequest(screening, plan.macros.protein), Array<SupplementOption>::class.java)!!
        val whey = options.single().product
        assertThat(whey.id).isEqualTo("prozis-whey")

        fun approvedPdf(include: Boolean): String {
            val choice = screening.copy(selected = listOf(whey.id), includeInPdf = include)
            val review = Review(intake, plan, true, choice)
            val id = http.postForObject("$member/reviews", review, Long::class.javaObjectType)
            val bytes = http.getForObject("$member/reviews/$id/pdf", ByteArray::class.java)!!
            return Loader.loadPDF(bytes).use { PDFTextStripper().getText(it) }
        }

        assertThat(approvedPdf(false)).doesNotContain("Prozis")
        assertThat(history(member).single().review.supplements.selected).containsExactly(whey.id)
        assertThat(approvedPdf(true)).contains(whey.label, "No purchase is required")
    }

    @Test
    fun `an unapproved supplement cannot be inserted into a review via the API`() {
        val member = registerMember()
        val intake = assessment()
        val choice = SupplementReview(selected = listOf("prozis-creatine"), includeInPdf = true)
        val review = Review(intake, draft(member, intake), true, choice)
        val response = http.postForEntity("$member/reviews", review, JsonNode::class.java)
        assertThat(response.statusCode.value()).isEqualTo(422)
        assertThat(history(member)).isEmpty()
    }

    @Test
    fun `a saved Swiss German plan keeps its language when exported from an English session`() {
        val member = registerMember()
        val intake = assessment().copy(goals = "Kraft aufbauen")
        val request = HttpEntity(RequestDraft(intake), HttpHeaders().apply { set("Accept-Language", "de-CH") })
        val draft = http.postForObject("$member/draft", request, Draft::class.java)!!
        assertThat(draft.plan.nutrition).contains("Mahlzeiten")
        val review = Review(intake, draft.plan, true, language = Language.GERMAN)
        val id = http.postForObject("$member/reviews", review, Long::class.javaObjectType)
        assertThat(history(member).single().review.language).isEqualTo(Language.GERMAN)

        val bytes = http.exchange("$member/reviews/$id/pdf", org.springframework.http.HttpMethod.GET,
            HttpEntity<Void>(HttpHeaders().apply { set("Accept-Language", "en") }), ByteArray::class.java).body!!
        Loader.loadPDF(bytes).use {
            assertThat(PDFTextStripper().getText(it)).contains("Bewegungstraining", "Kohlenhydrate", "Kraft aufbauen")
                .doesNotContain("Movement practice", "ß")
        }
    }

    @Test
    fun `a language change requires a new disclosure before cloud generation`() {
        val member = registerMember()
        val request = RequestDraft(assessment(), useAgent = true)
        val german = HttpEntity(request, HttpHeaders().apply { set("Accept-Language", "de-CH") })
        val preview = http.postForObject("$member/preview", german, Preview::class.java)!!
        assertThat(preview.disclosure.brief.language).isEqualTo(Language.GERMAN)
        val english = HttpEntity(request.copy(permission = Permission(preview.token, true)),
            HttpHeaders().apply { set("Accept-Language", "en") })
        assertThat(http.postForEntity("$member/draft", english, JsonNode::class.java).statusCode.value()).isEqualTo(422)
    }

    companion object {
        @JvmStatic
        @DynamicPropertySource
        fun postgres(properties: DynamicPropertyRegistry) {
            val external = System.getenv("PLAN_TEST_DATABASE")
            properties.add("spring.datasource.url") { external ?: "jdbc:tc:postgresql:16-alpine:///plans" }
            properties.add("spring.datasource.driver-class-name") {
                if (external == null) "org.testcontainers.jdbc.ContainerDatabaseDriver" else "org.postgresql.Driver"
            }
        }
    }

    @Test
    fun `strength testing a machine does not add it to the trainer selection`() {
        val member = registerMember()
        val assessment = assessment().copy(selected = listOf("hip"))

        val result = draft(member, assessment)

        assertThat(result.phases).isNotEmpty.allSatisfy { phase ->
            assertThat(phase.exercises.map { it.machine }).containsOnly("hip")
        }
        assertThat(history(member)).isEmpty()
    }

    @Test
    fun `a check-in preserves earlier measurements for the same member only`() {
        val member = registerMember()
        val other = registerMember()
        val baseline = assessment()
        val followUp = baseline.reading.copy(date = LocalDate.of(2025, 4, 15), weight = 78.0, flexibility = emptyList())

        approve(member, baseline)
        approve(member, baseline.copy(reading = followUp))

        val readings = history(member).map { it.review.intake.reading }
        assertThat(readings.map { it.weight }).containsExactly(78.0, 80.0)
        assertThat(readings.last().flexibility).containsExactly(FlexibilityTest("Left shoulder", "75°"))
        assertThat(history(other)).isEmpty()
    }

    @Test
    fun `an unconfirmed draft cannot enter review history`() {
        val member = registerMember()
        val intake = assessment()
        val pending = Review(intake, draft(member, intake), confirmed = false)

        val response = http.postForEntity("$member/reviews", pending, JsonNode::class.java)

        assertThat(response.statusCode.value()).isEqualTo(422)
        assertThat(response.body!!.path("issues").size()).isPositive()
        assertThat(history(member)).isEmpty()
    }

    @Test
    fun `a trainer cannot save a machine outside the catalogue`() {
        val member = registerMember()
        val intake = assessment()
        val plan = draft(member, intake)
        val unknown = Exercise("not-in-catalogue", 2, 10, "A")
        val phases = plan.phases.map { it.copy(exercises = listOf(unknown)) }
        val edited = Review(intake, plan.copy(phases = phases), confirmed = true)

        val response = http.postForEntity("$member/reviews", edited, JsonNode::class.java)

        assertThat(response.statusCode.value()).isEqualTo(422)
        assertThat(history(member)).isEmpty()
    }

    @Test
    fun `the PDF contains approved edits and excludes confidential notes`() {
        val member = registerMember()
        val intake = assessment().copy(notes = "Private intake detail")
        val edited = draft(member, intake).copy(movement = "Repeat the balance drill", rationale = "Private sales detail")
        val version = approve(member, intake, edited)

        val response = http.getForEntity("$member/reviews/$version/pdf", ByteArray::class.java)

        assertThat(response.statusCode).isEqualTo(HttpStatus.OK)
        assertThat(response.headers.contentType).isEqualTo(MediaType.APPLICATION_PDF)
        Loader.loadPDF(response.body!!).use { pdf ->
            val text = PDFTextStripper().getText(pdf)
            assertThat(text).contains("Repeat the balance drill")
                .doesNotContain("Private intake detail", "Private sales detail")
        }
    }

    @Test
    fun `a review cannot be downloaded through another member's URL`() {
        val owner = registerMember()
        val other = registerMember()
        val version = approve(owner, assessment())

        val response = http.getForEntity("$other/reviews/$version/pdf", ByteArray::class.java)

        assertThat(response.statusCode).isEqualTo(HttpStatus.NOT_FOUND)
    }

    private fun registerMember(): String {
        val id = UUID.randomUUID().toString()
        val customer = mapOf("id" to id, "name" to "Alex Test", "email" to "$id@example.org", "dateOfBirth" to "1990-05-01")
        val response = http.postForEntity("/customer-cache", customer, String::class.java)
        assertThat(response.statusCode).isEqualTo(HttpStatus.OK)
        return "/api/transformations/$id"
    }

    private fun assessment() = Intake(
        age = 35, history = "None", diet = "Regular meals", recovery = "Eight hours",
        experience = "Beginner", goals = "Build strength", notes = "", focus = "maintain",
        days = 2, maintenance = 2400, commitment = "quarter", support = "none", running = false,
        selected = listOf("hip"), screened = true,
        reading = Reading(
            date = LocalDate.of(2025, 1, 15), weight = 80.0, gait = "",
            strength = listOf(Strength("leg", 90.0)), flexibility = listOf(FlexibilityTest("Left shoulder", "75°"))
        )
    )

    private fun draft(member: String, intake: Intake): Plan {
        val response = http.postForEntity("$member/draft", RequestDraft(intake), Draft::class.java)
        assertThat(response.statusCode).isEqualTo(HttpStatus.OK)
        return response.body!!.plan
    }

    private fun approve(member: String, intake: Intake, plan: Plan = draft(member, intake)): Long {
        val review = Review(intake, plan, confirmed = true)
        val response = http.postForEntity("$member/reviews", review, Long::class.javaObjectType)
        assertThat(response.statusCode).isEqualTo(HttpStatus.OK)
        return response.body!!
    }

    private fun history(member: String) = http.getForObject("$member/history", Array<Entry>::class.java).toList()
}
