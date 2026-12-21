package com.codeartify.membership.transformation

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import org.apache.pdfbox.Loader
import org.apache.pdfbox.text.PDFTextStripper
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.springframework.boot.DefaultApplicationArguments
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DriverManagerDataSource
import java.time.LocalDate

class TransformationTest {
    private val catalog = Catalog(listOf(
        Item("leg","EGYM","Leg press",null), Item("hip","FLEXX","Hip",null),
        Item("year","PASS","Year",999), Item("quarter","PASS","Quarter",399),
        Item("assessment","SERVICE","Assessment",69), Item("group","RUN","Running",380)
    ), listOf(Guide("gait","Walking","Observe stride","Internal")))
    private val intake = Intake(34,"private surgery","vegetarian","6 hours","beginner",
        "Improve fitness","private note","both",2,2400,"quarter","none",false,listOf("hip"),
        Reading(LocalDate.now(),80.0,gait="private gait",strength=listOf(Strength("leg",80.0))),true)
    private val plan = template(catalog,intake)

    @Test fun `walking observations can be deferred without making up a finding`() {
        val pending = intake.copy(reading = intake.reading.copy(gait = ""))
        catalog.validate(pending, template(catalog, pending))
    }

    @Test fun `all incomplete intake fields are identified without echoing sensitive text`() {
        val error = assertThrows(PlanValidation::class.java) {
            catalog.checkIntake(intake.copy(experience = " ", maintenance = 0, diet = ""))
        }
        assertEquals(3, error.issues.size)
        for (field in listOf("experience", "maintenance", "nutrition")) {
            assertTrue(error.issues.any { field in it })
        }
        assertFalse(error.message.orEmpty().contains("private"))
    }

    @Test fun `saving reports the phase and review problems together`() {
        val error = assertThrows(PlanValidation::class.java) {
            catalog.validate(intake, plan.copy(checkIns = listOf(12,12),
                phases = listOf(plan.phases.last().copy(exercises = emptyList()))))
        }
        assertTrue(error.issues.any { "Phase 1" in it })
        assertTrue(error.issues.any { "review week" in it })
    }

    @Test fun `short commitment does not produce a year or an unsolicited running package`() {
        catalog.validate(intake,plan)
        assertEquals(setOf("assessment","quarter"),plan.offers.toSet())
        assertEquals(12,plan.phases.last().throughWeek)
        assertEquals(128,plan.macros.protein)
        assertTrue(plan.macros.calories in 2278..2282)
        val tools = PlanningTools(catalog,intake,jacksonObjectMapper())
        assertFalse(tools.offers().contains("year"))
        assertTrue(tools.handbook("gait").contains("stride"))
        assertEquals("[]",tools.handbook("unknown"))
    }

    @Test fun `reject tampering even after a trainer edits a proposal`() {
        val invalid = listOf(plan.copy(offers=listOf("year")),plan.copy(offers=listOf("group")),
            plan.copy(checkIns=listOf(7,2)),plan.copy(macros=Macros(100,10,20)),
            plan.copy(phases=listOf(Phase(12,"Build",listOf(Exercise("fiction",2,8,"A"))))))
        invalid.forEach { assertThrows(IllegalArgumentException::class.java) { catalog.validate(intake,it) } }
        assertThrows(IllegalArgumentException::class.java) { catalog.checkIntake(intake.copy(screened=false)) }
        assertThrows(IllegalArgumentException::class.java) {
            catalog.checkIntake(intake.copy(reading=intake.reading.copy(strength=listOf(Strength("hip",12.0)))))
        }
    }

    @Test fun `trainer choices survive proposals and strength readings do not select machines`() {
        val changes = listOf(
            MachineSuggestion("leg", MachineAction.ADD, "Support the stated strength goal."),
            MachineSuggestion("hip", MachineAction.REMOVE, "Review the recorded mobility constraint.")
        )
        val draft = verifiedDraft(catalog, intake, AgentProposal(plan, changes), emptyList())
        assertEquals(changes, draft.suggestions)
        assertTrue(draft.plan.phases.all { it.exercises.map(Exercise::machine) == listOf("hip") })
        val empty = intake.copy(selected = emptyList())
        val unassigned = template(catalog, empty)
        catalog.validate(empty, unassigned, draft = true)
        assertThrows(PlanValidation::class.java) { catalog.validate(empty, unassigned) }
    }

    @Test fun `reject silent changes and unexplained or ineligible machine suggestions`() {
        val add = MachineSuggestion("leg", MachineAction.ADD, "Improve strength")
        val phase = plan.phases.first()
        val extra = Exercise("leg", 1, 10, "A")
        for (rows in listOf(emptyList(), phase.exercises + extra)) {
            val altered = plan.copy(phases = listOf(phase.copy(exercises = rows)) + plan.phases.drop(1))
            assertThrows(IllegalArgumentException::class.java) {
                verifiedDraft(catalog, intake, AgentProposal(altered, emptyList()), emptyList())
            }
        }
        for (invalid in listOf(add.copy(reason = " "), add.copy(machine = "fake"),
            add.copy(machine = "hip"), add.copy(action = MachineAction.REMOVE))) {
            assertThrows(IllegalArgumentException::class.java) {
                verifiedDraft(catalog, intake, AgentProposal(plan, listOf(invalid)), emptyList())
            }
        }
    }

    @Test fun `Hub readings require both test and result`() {
        val bad = intake.reading.copy(flexibility = listOf(FlexibilityTest("Shoulder", "")))
        assertThrows(PlanValidation::class.java) { catalog.checkIntake(intake.copy(reading = bad)) }
    }

    @Test fun `customer PDF omits private intake and sales data`() {
        val pdf = customerPdf("Demo Müller",Review(intake,plan.copy(rationale="private offer"),true),catalog)
        Loader.loadPDF(pdf).use {
            val text = PDFTextStripper().getText(it)
            assertTrue(text.contains("Demo Müller"))
            val fonts = it.getPage(0).resources
            assertTrue(fonts.fontNames.map { key -> fonts.getFont(key) }.any { font -> font.isEmbedded && "Roboto" in font.name })
            assertTrue(text.contains("Hip") && text.contains("128 g protein"))
            assertFalse(text.contains("private"))
            assertEquals(2,it.numberOfPages)
        }
    }

    @Test
    @EnabledIfEnvironmentVariable(named="PLAN_TEST_DATABASE",matches=".+")
    fun `review history is scoped by customer and preserves earlier measurements in postgres`() {
        val db=JdbcTemplate(DriverManagerDataSource(System.getenv("PLAN_TEST_DATABASE")))
        db.execute("create table if not exists customers(id varchar(255) primary key)")
        val id=java.util.UUID.randomUUID().toString()
        db.update("insert into customers(id) values (?)",id)
        val store=ReviewStore(db,jacksonObjectMapper().findAndRegisterModules())
        store.run(DefaultApplicationArguments())
        val c=store.catalog()
        c.validate(intake,template(c,intake))
        val measured = intake.reading.copy(flexibility = listOf(FlexibilityTest("Shoulder left", "75°")))
        val original=Review(intake.copy(reading = measured),plan,true)
        store.append(id,original)
        store.append(id,original.copy(intake=intake.copy(reading=intake.reading.copy(weight=78.0))))
        assertEquals(listOf(78.0,80.0),store.history(id).map { it.review.intake.reading.weight })
        assertEquals(measured.flexibility, store.history(id).last().review.intake.reading.flexibility)
        assertTrue(store.history("unknown").isEmpty())
    }
}
