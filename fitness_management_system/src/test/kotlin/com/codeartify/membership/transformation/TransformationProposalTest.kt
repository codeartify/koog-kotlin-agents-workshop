package com.codeartify.membership.transformation

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.LocalDate

class TransformationProposalTest {
    private val catalog = Catalog(
        items = listOf(Item("hip", "FLEXX", "Hip", null), Item("row", "EGYM", "Row", null)),
        guides = emptyList()
    )
    private val intake = Intake(
        age = 35, history = "None", diet = "Regular meals", recovery = "Seven hours",
        experience = "Beginner", goals = "Build strength", notes = "", focus = "maintain",
        days = 2, maintenance = 2400, commitment = "assessment", support = "none", running = false,
        selected = listOf("hip"), screened = true,
        reading = Reading(LocalDate.of(2025, 1, 10), weight = 80.0, gait = "", strength = emptyList())
    )
    private val plan = template(catalog, intake)

    @Test
    fun `a model cannot replace the trainer's maintenance targets`() {
        val invented = plan.copy(macros = Macros(protein = 140, carbs = 240, fat = 80))

        val draft = verifiedDraft(catalog, intake, AgentProposal(invented, emptyList()), emptyList())

        assertEquals(2400, draft.plan.macros.calories)
        assertEquals(128, draft.plan.macros.protein)
    }

    @Test
    fun `two reasons for the same addition cannot create two trainer decisions`() {
        val additions = listOf(
            MachineSuggestion("row", MachineAction.ADD, "Train the pulling movement."),
            MachineSuggestion("row", MachineAction.ADD, "Support the strength goal.")
        )

        assertThrows<IllegalArgumentException> {
            verifiedDraft(catalog, intake, AgentProposal(plan, additions), emptyList())
        }
    }

    @Test
    fun `a removal suggestion cannot silently drop the selected machine from a later phase`() {
        val retained = Phase(4, "Learn", listOf(Exercise("hip", 1, 5, "A")))
        val omitted = Phase(8, "Progress", emptyList())
        val altered = plan.copy(phases = listOf(retained, omitted), checkIns = listOf(8))
        val removal = MachineSuggestion("hip", MachineAction.REMOVE, "Review mobility with the trainer.")

        assertThrows<IllegalArgumentException> {
            verifiedDraft(catalog, intake, AgentProposal(altered, listOf(removal)), emptyList())
        }
    }

    @Test
    fun `a trainer may program the same station in two separate sessions`() {
        val split = listOf(Exercise("hip", 1, 5, "A"), Exercise("hip", 2, 5, "B"))
        val programmed = plan.copy(phases = listOf(Phase(8, "Alternate sessions", split)), checkIns = listOf(8))

        val draft = verifiedDraft(catalog, intake, AgentProposal(programmed, emptyList()), emptyList())

        assertEquals(split, draft.plan.phases.single().exercises)
    }
}
