package com.codeartify.membership.transformation

import java.time.LocalDate
import kotlin.math.roundToInt

class PlanValidation(val issues: List<String>) : IllegalArgumentException(issues.joinToString(" "))

private fun validateFields(rules: MutableList<String>.() -> Unit) {
    val issues = mutableListOf<String>().apply(rules)
    if (issues.isNotEmpty()) throw PlanValidation(issues)
}

private fun MutableList<String>.text(label: String, value: String) {
    if (value.isBlank()) add("$label is required.")
    if (value.length > 1500) add("Shorten $label to 1500 characters.")
}

data class FlexibilityTest(val area: String, val result: String)
data class Strength(val machine: String, val kg: Double)
data class Reading(
    val date: LocalDate,
    val weight: Double,
    val waist: Double? = null,
    val muscle: Double? = null,
    val fat: Double? = null,
    val visceral: Double? = null,
    val gait: String,
    val strength: List<Strength>,
    val flexibility: List<FlexibilityTest> = emptyList()
)

data class Intake(
    val age: Int, val history: String, val diet: String, val recovery: String,
    val experience: String, val goals: String, val notes: String,
    val focus: String, val days: Int, val maintenance: Int,
    val commitment: String, val support: String, val running: Boolean,
    val selected: List<String>, val reading: Reading, val screened: Boolean
)

data class Exercise(val machine: String, val sets: Int, val reps: Int, val session: String)
data class Phase(val throughWeek: Int, val focus: String, val exercises: List<Exercise>)
data class Macros(val protein: Int, val carbs: Int, val fat: Int) {
    @get:com.fasterxml.jackson.annotation.JsonProperty(access = com.fasterxml.jackson.annotation.JsonProperty.Access.READ_ONLY)
    val calories get() = 4 * (protein + carbs) + 9 * fat
}
data class Plan(
    val phases: List<Phase>, val checkIns: List<Int>,
    val nutrition: String, val sleep: String, val movement: String, val tracking: String,
    val macros: Macros, val offers: List<String>, val rationale: String
)

data class Item(val id: String, val kind: String, val label: String, val chf: Int?)
data class Guide(val id: String, val title: String, val instruction: String, val source: String)
data class Catalog(val items: List<Item>, val guides: List<Guide>) {
    fun ids(kind: String) = items.filter { it.kind == kind }.map { it.id }
    fun machines() = ids("EGYM") + ids("FLEXX")

    fun checkIntake(i: Intake) = validateFields {
        if (!i.screened) add("Confirm suitability for coaching.")
        if (i.age !in 18..100) add("Enter an age from 18 to 100.")
        if (i.days !in 1..6) add("Choose 1 to 6 training days per week.")
        if (i.maintenance !in 1200..6000) add("Enter maintenance energy from 1200 to 6000 kcal/day.")
        if (i.focus !in listOf("fat", "gain", "both", "maintain")) add("Choose a training goal.")
        if (i.commitment !in listOf("assessment", "trial", "quarter", "year")) add("Choose a commitment.")
        if (i.support !in listOf("none", "single", "four", "twelve")) add("Choose a review package.")
        if (i.selected.distinct() != i.selected || !machines().containsAll(i.selected))
            add("Select each active training station at most once.")
        text("Training goals", i.goals)
        text("Conditions, injuries and surgery", i.history)
        text("Meals and nutrition habits", i.diet)
        text("Sleep, stress and recovery", i.recovery)
        text("Training experience", i.experience)
        if (i.notes.length > 1500) add("Shorten trainer notes to 1500 characters.")
        with(i.reading) {
            if (flexibility.size > 24) add("Enter up to 24 EGYM Hub results.")
            flexibility.forEachIndexed { index, test ->
                if (test.area.isBlank() || test.area.length > 80)
                    add("Enter a test name of up to 80 characters in flexibility row ${index + 1}.")
                if (test.result.isBlank() || test.result.length > 160)
                    add("Enter a result of up to 160 characters in flexibility row ${index + 1}.")
            }
            if (gait.length > 1500) add("Shorten walking analysis to 1500 characters.")
            if (date.isAfter(LocalDate.now(java.time.ZoneId.of("Europe/Zurich"))))
                add("Choose a measurement date of today or earlier.")
            if (weight !in 30.0..350.0) add("Enter weight from 30 to 350 kg or select a seca visit.")
            if (waist != null && waist !in 30.0..300.0) add("Enter waist from 30 to 300 cm or leave it blank.")
            if (muscle != null && !(muscle > 0 && muscle < weight))
                add("Skeletal muscle must be positive and below body weight in kg.")
            if (fat != null && !(fat > 0 && fat < weight))
                add("Fat mass must be positive and below body weight in kg.")
            if ((muscle ?: 0.0) + (fat ?: 0.0) > weight)
                add("Combined muscle and fat mass cannot exceed weight. Check the units in kg.")
            if (visceral != null && visceral !in 0.0..100.0) add("Enter visceral fat from 0 to 100 litres.")
            if (strength.size != strength.distinctBy { it.machine }.size)
                add("Use each EGYM machine only once in maximum strength readings.")
            strength.forEachIndexed { index, s ->
                if (s.machine !in ids("EGYM")) add("Strength row ${index+1} needs an active EGYM machine.")
                if (s.kg !in 0.1..1500.0) add("Enter 0.1 to 1500 kg in strength row ${index+1} or remove it.")
            }
        }
    }

    fun eligible(i: Intake): List<String> = buildList {
        add("assessment")
        if (i.commitment != "assessment") add(i.commitment)
        if (i.support != "none") add(i.support)
        if (i.running) addAll(ids("RUN"))
    }.filter { id -> items.any { it.id == id && it.kind in setOf("SERVICE","PASS","CHECK","RUN") } }

    fun validate(i: Intake, plan: Plan, draft: Boolean = false) = with(plan) {
        checkIntake(i)
        validateFields {
            if (phases.size !in 1..8) add("Use 1 to 8 phases.")
            val ends = phases.map { it.throughWeek }
            if (ends != ends.distinct().sorted() || ends.any { it !in 1..52 })
                add("Phase end weeks must increase from 1 to 52 without duplicates.")
            val last = ends.lastOrNull() ?: 0
            if (checkIns.isEmpty() || checkIns != checkIns.distinct().sorted() || checkIns.any { it !in 1..last })
                add("Enter at least one review week, in ascending order from 1 to $last without duplicates.")
            if (offers.distinct() != offers || !eligible(i).containsAll(offers))
                add("Select each service once and check it matches the customer's preferences.")
            if (offers.count { it in ids("RUN") } > 1) add("Choose only one running school format.")
            if (offers.count { it in ids("PASS") } > 1) add("Choose only one membership.")
            text("Meals & habits", nutrition)
            text("Sleep & recovery", sleep)
            text("Walking & running practice", movement)
            text("Tracking progress", tracking)
            text("Reason for recommendation", rationale)
            phases.forEachIndexed { index, phase ->
                val label = "Phase ${index+1}"
                text("$label progression", phase.focus)
                if (phase.exercises.size > 24 || (phase.exercises.isEmpty() && !draft)) add("$label needs 1 to 24 exercises.")
                if (phase.exercises.distinctBy { it.machine to it.session }.size != phase.exercises.size)
                    add("$label repeats a machine in the same session.")
                phase.exercises.forEachIndexed { row, ex ->
                    val exercise = "$label exercise ${row+1}"
                    if (ex.machine !in machines()) add("$exercise needs an active machine.")
                    if (ex.sets !in 1..5 || ex.reps !in 1..30) add("$exercise needs 1–5 sets and 1–30 reps.")
                    if (ex.session !in listOf("A","B") || (i.days == 1 && ex.session != "A"))
                        add("$exercise needs session A, or B if training multiple days.")
                }
            }
            with(macros) {
                if (protein !in 20..400 || carbs !in 1..1200 || fat !in 20..300)
                    add("Check protein (20–400 g), carbohydrate (1–1200 g) and fat (20–300 g) against the maintenance estimate.")
                val low = maxOf(1200, (i.maintenance * 4 + 4) / 5)
                val high = minOf(6500, i.maintenance * 6 / 5)
                if (calories !in low..high)
                    add("Macros total $calories kcal/day. Check the maintenance estimate and goal. This plan allows $low–$high kcal/day.")
            }
        }
    }
}

// A starting estimate for trainer review, never an estimate of maintenance from BIA.
fun targets(i: Intake): Macros {
    val energy = i.maintenance * when (i.focus) {
        "fat" -> .90
        "both" -> .95
        "gain" -> 1.05
        else -> 1.0
    }
    val protein = (1.6 * i.reading.weight).roundToInt()
    val fat = (energy * .30 / 9).roundToInt()
    return Macros(protein, ((energy - 4 * protein - 9 * fat) / 4).roundToInt(), fat)
}
