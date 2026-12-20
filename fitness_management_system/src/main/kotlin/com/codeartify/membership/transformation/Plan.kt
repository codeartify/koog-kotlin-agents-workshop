package com.codeartify.membership.transformation

import java.time.LocalDate
import kotlin.math.roundToInt

data class Strength(val machine: String, val kg: Double)
data class Reading(
    val date: LocalDate,
    val weight: Double,
    val waist: Double? = null,
    val muscle: Double? = null,
    val fat: Double? = null,
    val visceral: Double? = null,
    val gait: String,
    val strength: List<Strength>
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

    fun checkIntake(i: Intake) {
        require(i.screened && i.age in 18..100 && i.days in 1..6 && i.maintenance in 1200..6000)
        require(i.focus in listOf("fat", "gain", "both", "maintain"))
        require(i.commitment in listOf("assessment", "trial", "quarter", "year"))
        require(i.support in listOf("none", "single", "four", "twelve"))
        require(i.selected.distinct() == i.selected && machines().containsAll(i.selected))
        with(i.reading) {
            require(!date.isAfter(LocalDate.now()) && weight in 30.0..350.0)
            require(waist == null || waist in 30.0..300.0)
            require(listOfNotNull(muscle, fat).all { it > 0 && it < weight })
            require((muscle ?: 0.0) + (fat ?: 0.0) <= weight)
            require(visceral == null || visceral in 0.0..100.0)
            require(strength.size == strength.distinctBy { it.machine }.size)
            require(strength.all { it.machine in ids("EGYM") && it.kg in 0.1..1500.0 })
        }
        require(listOf(i.goals, i.history, i.diet, i.recovery, i.experience, i.reading.gait)
            .all { it.isNotBlank() && it.length <= 1500 } && i.notes.length <= 1500)
    }

    fun eligible(i: Intake): List<String> = buildList {
        add("assessment")
        if (i.commitment != "assessment") add(i.commitment)
        if (i.support != "none") add(i.support)
        if (i.running) addAll(ids("RUN"))
    }.filter { id -> items.any { it.id == id && it.kind in setOf("SERVICE","PASS","CHECK","RUN") } }

    fun validate(i: Intake, plan: Plan) = with(plan) {
        checkIntake(i)
        require(phases.size in 1..8)
        val ends = phases.map { it.throughWeek }
        require(ends == ends.distinct().sorted() && ends.all { it in 1..52 })
        require(checkIns.isNotEmpty() && checkIns == checkIns.distinct().sorted())
        require(checkIns.all { it in 1..ends.last() })
        require(offers.distinct() == offers && eligible(i).containsAll(offers))
        require(offers.count { it in ids("RUN") } <= 1)
        require(offers.count { it in ids("PASS") } <= 1)
        require(listOf(nutrition, sleep, movement, tracking, rationale).plus(phases.map { it.focus })
            .all { it.isNotBlank() && it.length <= 1500 })
        phases.forEach { phase ->
            require(phase.exercises.size in 1..24)
            require(phase.exercises.distinctBy { it.machine to it.session }.size == phase.exercises.size)
            phase.exercises.forEach {
                require(it.machine in machines() && it.sets in 1..5 && it.reps in 1..30)
                require(it.session in listOf("A","B") && (i.days > 1 || it.session == "A"))
            }
        }
        with(macros) {
            require(protein in 20..400 && carbs in 1..1200 && fat in 20..300)
            require(calories in 1200..6500 && calories.toDouble() in i.maintenance * .8..i.maintenance * 1.2)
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
