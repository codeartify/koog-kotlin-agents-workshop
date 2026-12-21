package com.codeartify.membership.transformation

import com.codeartify.membership.Language
import com.fasterxml.jackson.databind.ObjectMapper
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.security.MessageDigest
import java.util.UUID

enum class CoachingTopic {
    BEGINNER, EXPERIENCED, MOBILITY, WALKING_TECHNIQUE, MEAL_ROUTINE, SLEEP_ROUTINE
}

// The only customer-derived values available to the model. Never accept this object from a client.
data class CoachingBrief(
    val goal: String,
    val daysPerWeek: Int,
    val selected: List<String>,
    val commitment: String,
    val support: String,
    val running: Boolean,
    val topics: Set<CoachingTopic>,
    val language: Language
)

data class Disclosure(val brief: CoachingBrief, val equipment: List<Item>, val offers: List<Item>, val guides: List<Guide>) {
    companion object {
        fun prepare(catalog: Catalog, intake: Intake, topics: Set<CoachingTopic>, language: Language = Language.GERMAN): Disclosure {
            catalog.checkIntake(intake)
            val brief = CoachingBrief(
                intake.focus, intake.days, intake.selected, intake.commitment, intake.support, intake.running, topics, language
            )
            val eligible = catalog.eligible(intake)
            return Disclosure(
                brief, catalog.items.filter { it.id in catalog.machines() },
                catalog.items.filter { it.id in eligible }, catalog.guides
            )
        }
    }
}

data class Preview(val token: UUID, val disclosure: Disclosure, val notice: String, val available: Boolean)
data class Permission(val token: UUID, val customerAgreed: Boolean)

@Repository
class PlanningPermissions(private val db: JdbcTemplate, private val json: ObjectMapper) {
    private val notice = "google-gemini-coaching-v1"

    fun preview(customer: String, disclosure: Disclosure, available: Boolean): Preview {
        db.update("delete from transformation_ai_permission where attested_at is null and expires_at <= now()")
        val token = UUID.randomUUID()
        if (!available) return Preview(token, disclosure, notice, false)
        db.update(
            """insert into transformation_ai_permission (token, customer_id, disclosure_hash, notice_version)
               values (?, ?, ?, ?)""", token, customer, fingerprint(disclosure), notice
        )
        return Preview(token, disclosure, notice, available)
    }

    fun attest(customer: String, disclosure: Disclosure, permission: Permission?) {
        if (permission?.customerAgreed != true)
            throw PlanValidation(listOf("Review the AI preview and confirm the customer's explicit agreement."))
        val updated = db.update(
            """update transformation_ai_permission set attested_at = now()
               where token = ? and customer_id = ? and disclosure_hash = ? and notice_version = ?
                 and expires_at > now() and attested_at is null""",
            permission.token, customer, fingerprint(disclosure), notice
        )
        if (updated != 1) throw PlanValidation(listOf("Open a fresh AI preview and confirm permission again."))
    }

    private fun fingerprint(disclosure: Disclosure) =
        MessageDigest.getInstance("SHA-256").digest(json.writeValueAsBytes(disclosure))
}

@org.springframework.stereotype.Component
class PrivatePlanResponses : org.springframework.web.filter.OncePerRequestFilter() {
    override fun doFilterInternal(
        request: jakarta.servlet.http.HttpServletRequest,
        response: jakarta.servlet.http.HttpServletResponse,
        chain: jakarta.servlet.FilterChain
    ) {
        if (request.servletPath.startsWith("/api/transformations/")) {
            response.setHeader("Cache-Control", "no-store")
            response.setHeader("Referrer-Policy", "no-referrer")
        }
        chain.doFilter(request, response)
    }
}
