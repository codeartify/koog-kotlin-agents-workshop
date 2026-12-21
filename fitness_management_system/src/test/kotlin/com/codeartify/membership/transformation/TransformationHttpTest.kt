package com.codeartify.membership.transformation

import com.fasterxml.jackson.databind.JsonNode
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
import java.time.LocalDate
import java.util.UUID

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = [
        "app.seed.enabled=false",
        "spring.kafka.listener.auto-startup=false",
        "ai.koog.google.enabled=false"
    ]
)
class TransformationHttpTest(@Autowired private val http: TestRestTemplate) {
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
