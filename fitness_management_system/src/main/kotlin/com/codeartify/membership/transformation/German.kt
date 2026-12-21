package com.codeartify.membership.transformation

import com.codeartify.membership.Language

// Translate only the supplied text. Locally customised labels and protocols remain authoritative.
private val german = mapOf(
    "fle-xx Hip" to "fle-xx Hüfte", "fle-xx Chest" to "fle-xx Brust",
    "fle-xx Calf" to "fle-xx Wade", "fle-xx Back" to "fle-xx Rücken",
    "EGYM Leg press" to "EGYM Beinpresse", "EGYM Seated row" to "EGYM Rudern sitzend",
    "EGYM Chest press" to "EGYM Brustpresse", "EGYM Leg curl" to "EGYM Beinbeuger",
    "EGYM Lat pulldown" to "EGYM Latzug", "EGYM Abdominal crunch" to "EGYM Bauchtrainer",
    "Transformation assessment" to "Standortbestimmung", "4-week trial" to "4 Wochen zur Probe",
    "3 months" to "3 Monate", "12 months" to "12 Monate", "Individual review" to "Einzelner Check-in",
    "4 extra reviews" to "4 zusätzliche Check-ins", "12 extra reviews" to "12 zusätzliche Check-ins",
    "Running school 1:1" to "Laufschule 1:1", "Running school 1:2" to "Laufschule 1:2",
    "Running school 1:3 · 6 sessions" to "Laufschule 1:3 · 6 Lektionen",
    "Strength and progression · ACSM 2026" to "Kraft und Trainingssteigerung · ACSM 2026",
    "Energy balance · ISSN position stand" to "Energiebilanz · Stellungnahme der ISSN",
    "Sleep · AASM and SRS 2015" to "Schlaf · AASM und SRS 2015",
    "Movement and reviews · trainer protocol" to "Bewegung und Check-ins · Trainerleitfaden",
    "Internal coaching protocol" to "Interner Trainingsleitfaden",
    "Start with supervised technique and mobility for observed limitations. Train major muscle groups twice weekly when possible. Increase resistance gradually after controlled repetitions. Set local doses with the trainer." to
        "Beginne bei Einschränkungen mit angeleiteten Technik- und Beweglichkeitsübungen. Trainiere die grossen Muskelgruppen möglichst zweimal pro Woche. Steigere den Widerstand nach kontrollierten Wiederholungen schrittweise. Lege den Umfang mit dem Trainer fest.",
    "For healthy adults doing resistance training, discuss about 1.6 g protein per kg per day as a starting point. Adapt meal choices to current habits." to
        "Besprich für gesunde Erwachsene im Krafttraining rund 1,6 g Protein pro kg Körpergewicht und Tag als Ausgangswert. Berücksichtige die bisherigen Essgewohnheiten.",
    "Review the trend over several weeks. A sustained energy deficit is relevant to fat loss. Individualise the starting estimate and preserve training quality." to
        "Beobachte den Verlauf über mehrere Wochen. Für den Fettabbau ist ein anhaltendes Energiedefizit relevant. Passe den Ausgangswert individuell an und erhalte die Trainingsqualität.",
    "Discuss regular sleep and a consistent wind-down routine. Adults aged 18–60 should generally sleep at least seven hours regularly." to
        "Besprich regelmässige Schlafzeiten und eine feste Abendroutine. Erwachsene von 18 bis 60 Jahren sollten in der Regel mindestens sieben Stunden schlafen.",
    "Observe walking at a comfortable speed. Recheck walking, seca, EGYM Hub flexibility and the same strength stations together. Weight-only self checks do not include BIA. Do not diagnose gait disorders." to
        "Beobachte das Gangbild bei angenehmem Tempo. Prüfe bei den Check-ins erneut Gangbild, seca, Beweglichkeit am EGYM Hub und Kraft an denselben Geräten. Selbstständiges Wiegen erfolgt ohne BIA. Stelle keine Gangdiagnosen."
)

fun Catalog.localized(language: Language): Catalog {
    if (language == Language.ENGLISH) return this
    fun translated(value: String) = german[value] ?: value
    return Catalog(items.map { it.copy(label = translated(it.label)) }, guides.map {
        it.copy(title = translated(it.title), instruction = translated(it.instruction), source = translated(it.source))
    })
}

private val validation = mapOf(
    "Confirm suitability for coaching." to "Bestätige die Eignung für die Beratung.",
    "Enter an age from 18 to 100." to "Gib ein Alter von 18 bis 100 Jahren ein.",
    "Choose 1 to 6 training days per week." to "Wähle 1 bis 6 Trainingstage pro Woche.",
    "Enter maintenance energy from 1200 to 6000 kcal/day." to "Gib einen Erhaltungsbedarf von 1200 bis 6000 kcal pro Tag ein.",
    "Choose a training goal." to "Wähle ein Trainingsziel.",
    "Choose a commitment." to "Wähle den Abo-Wunsch.",
    "Choose a review package." to "Wähle ein Check-in-Paket.",
    "Select each active training station at most once." to "Wähle jedes aktive Gerät höchstens einmal.",
    "Shorten trainer notes to 1500 characters." to "Kürze die Trainernotizen auf 1500 Zeichen.",
    "Enter up to 24 EGYM Hub results." to "Erfasse höchstens 24 EGYM-Hub-Ergebnisse.",
    "Shorten walking analysis to 1500 characters." to "Kürze die Ganganalyse auf 1500 Zeichen.",
    "Choose a measurement date of today or earlier." to "Das Messdatum darf nicht in der Zukunft liegen.",
    "Enter weight from 30 to 350 kg or select a seca visit." to "Gib ein Gewicht von 30 bis 350 kg ein oder wähle eine seca-Messung.",
    "Enter waist from 30 to 300 cm or leave it blank." to "Gib einen Taillenumfang von 30 bis 300 cm ein oder lasse das Feld leer.",
    "Skeletal muscle must be positive and below body weight in kg." to "Die Skelettmuskelmasse muss positiv und kleiner als das Körpergewicht sein.",
    "Fat mass must be positive and below body weight in kg." to "Die Fettmasse muss positiv und kleiner als das Körpergewicht sein.",
    "Combined muscle and fat mass cannot exceed weight. Check the units in kg." to "Muskel- und Fettmasse zusammen dürfen das Körpergewicht nicht überschreiten. Prüfe die Werte in kg.",
    "Enter visceral fat from 0 to 100 litres." to "Gib das viszerale Fett in Litern ein (0 bis 100).",
    "Use each EGYM machine only once in maximum strength readings." to "Erfasse jedes EGYM-Gerät bei der Maximalkraft nur einmal.",
    "Use 1 to 8 phases." to "Erfasse 1 bis 8 Phasen.",
    "Phase end weeks must increase from 1 to 52 without duplicates." to "Die Endwochen der Phasen müssen zwischen 1 und 52 liegen und strikt aufsteigen.",
    "Select each service once and check it matches the customer's preferences." to "Wähle jede Leistung nur einmal und prüfe, ob sie zum Kundenwunsch passt.",
    "Choose only one running school format." to "Wähle nur eine Variante der Laufschule.",
    "Choose only one membership." to "Wähle nur ein Abo.",
    "Check protein (20–400 g), carbohydrate (1–1200 g) and fat (20–300 g) against the maintenance estimate." to "Prüfe Protein (20–400 g), Kohlenhydrate (1–1200 g) und Fett (20–300 g) anhand des Erhaltungsbedarfs.",
    "Review the AI preview and confirm the customer's explicit agreement." to "Prüfe die KI-Vorschau und bestätige die ausdrückliche Einwilligung.",
    "Open a fresh AI preview and confirm permission again." to "Öffne die KI-Vorschau neu und bestätige die Einwilligung erneut.",
    "Confirm the trainer review before saving." to "Bestätige die Prüfung vor dem Speichern.",
    "Confirm the trainer review before export." to "Bestätige die Prüfung vor dem Export.",
    "Select a customer aged 18 to 100." to "Wähle eine Person im Alter von 18 bis 100 Jahren.",
    "Check the daily protein target." to "Prüfe das tägliche Proteinziel.",
    "Check estimated daily protein from food (0–400 g)." to "Prüfe die geschätzte Proteinzufuhr aus Lebensmitteln (0–400 g).",
    "Review supplement suitability, protein intake and active products before approval." to "Prüfe vor der Freigabe die Eignung, die Proteinzufuhr und die verfügbaren Präparate."
)
private val fields = mapOf(
    "Training goals" to "Trainingsziele", "Conditions, injuries and surgery" to "Erkrankungen, Verletzungen und Operationen",
    "Meals and nutrition habits" to "Mahlzeiten und Essgewohnheiten", "Sleep, stress and recovery" to "Schlaf, Stress und Erholung",
    "Training experience" to "Trainingserfahrung", "Meals & habits" to "Mahlzeiten und Gewohnheiten",
    "Sleep & recovery" to "Schlaf und Regeneration", "Walking & running practice" to "Geh- und Lauftraining",
    "Tracking progress" to "Fortschritt dokumentieren", "Reason for recommendation" to "Begründung der Empfehlung"
)

fun Language.validationMessage(message: String): String {
    if (this == Language.ENGLISH) return message
    validation[message]?.let { return it }
    val numbers = Regex("[0-9]+").findAll(message).map { it.value }.toList()
    val row = numbers.firstOrNull()
    val phase = "Phase $row"
    val exercise = "$phase, Übung ${numbers.getOrNull(1)}"
    val field = fields.entries.firstOrNull { message.contains(it.key) }?.value ?: "$phase · Steigerung"
    return when {
        message.endsWith(" is required.") -> "Bitte ausfüllen: $field."
        message.startsWith("Shorten ") -> "Auf 1500 Zeichen kürzen: $field."
        "flexibility row" in message -> "Beweglichkeit, Zeile ${numbers.last()}: Prüfe Testname (max. 80 Zeichen) und Ergebnis (max. 160 Zeichen)."
        message.startsWith("Strength row") -> "Maximalkraft, Zeile $row: Wähle ein aktives Gerät und gib 0,1 bis 1500 kg ein."
        "review week" in message -> "Wähle mindestens einen Check-in in Woche 1 bis ${numbers.last()}. Verwende aufsteigende Wochen ohne Wiederholungen."
        "1 to 24 exercises" in message -> "$phase braucht 1 bis 24 Übungen."
        "repeats a machine" in message -> "$phase enthält ein Gerät zweimal in derselben Einheit."
        "active machine" in message -> "$exercise benötigt ein aktives Gerät."
        "1–5 sets" in message -> "$exercise benötigt 1–5 Sätze und 1–30 Wiederholungen."
        "session A" in message -> "$exercise gehört in Einheit A oder bei mehreren Trainingstagen in A oder B."
        message.startsWith("Macros total") -> "Nährstoffziele: $row kcal pro Tag. Prüfe Erhaltungsbedarf und Ziel. Zulässig sind ${numbers[1]} bis ${numbers[2]} kcal."
        else -> "Prüfe die Eingaben für den Plan."
    }
}
