package com.codeartify.membership.transformation

import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.PDType0Font
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject
import java.awt.Color
import java.io.ByteArrayOutputStream

private class Pages(val doc: PDDocument, val title: String) {
    private fun asset(name: String) = requireNotNull(javaClass.getResourceAsStream("/brand/$name"))
    private fun roboto(weight: Int) = asset("roboto-$weight.ttf").use { PDType0Font.load(doc, it) }
    private val regular = roboto(400)
    private val bold = roboto(700)
    private val lime = Color(0xB8E600)
    private val logo = asset("fitnesslab.png").use {
        PDImageXObject.createFromByteArray(doc, it.readBytes(), "FitnessLab")
    }
    private var y = 0f
    private lateinit var out: PDPageContentStream

    fun page() {
        if (::out.isInitialized) out.close()
        val page = PDPage(PDRectangle.A4)
        doc.addPage(page)
        out = PDPageContentStream(doc, page)
        out.setNonStrokingColor(Color.BLACK)
        out.addRect(0f, 774f, page.mediaBox.width, 68f)
        out.fill()
        out.drawImage(logo, 46f, 798f, 153f, 20f)
        out.setNonStrokingColor(lime)
        out.addRect(0f, 771f, page.mediaBox.width, 3f)
        out.fill()
        out.beginText()
        out.setFont(bold, 10f)
        out.newLineAtOffset(397f, 804f)
        out.showText("$title    /    ${doc.numberOfPages}")
        out.endText()
        y = 739f
    }

    fun line(text: String, size: Float = 11f, heading: Boolean = false) {
        if (heading) y -= 5
        val font = if (heading) bold else regular
        val clean = text.replace(Regex("\\s+"), " ").map {
            if (it.code in 32..126 || runCatching { font.encode(it.toString()) }.isSuccess) it else '-'
        }.joinToString("")
        var rest = clean.trim()
        while (rest.isNotEmpty()) {
            if (y < 48) page()
            var count = minOf(rest.length, 125)
            while (font.getStringWidth(rest.take(count)) * size > 490000) count--
            if (count < rest.length) rest.take(count).lastIndexOf(' ').takeIf { it > 0 }?.let { count = it }
            if (heading && size >= 15f) {
                out.setNonStrokingColor(lime)
                out.addRect(39f, y - 1, 4f, size)
                out.fill()
            }
            out.beginText()
            out.setNonStrokingColor(if (heading) Color.BLACK else Color(0x303030))
            out.setFont(font, size)
            out.newLineAtOffset(50f, y)
            out.showText(rest.take(count))
            out.endText()
            y -= size + 4
            rest = rest.drop(count).trimStart()
        }
    }

    fun reference(title: String, source: String) {
        if (y < 82) page()
        line(title, 10f, true)
        line(source, 9f)
    }

    fun finish() = out.close()
}

fun customerPdf(name: String, review: Review, catalog: Catalog): ByteArray = PDDocument().use { doc ->
    val lang = review.language
    val p = Pages(doc, lang.text("TRANSFORMATION PLAN", "TRANSFORMATIONSPLAN"))
    val i = review.intake
    val plan = review.plan
    val names = catalog.items.associate { it.id to it.label }
    p.page()
    p.line(name, 23f, true)
    p.line(lang.text("Baseline ${i.reading.date}    /    ${i.days} training days per week    /    ${i.reading.weight} kg", "Ausgangslage ${i.reading.date.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy"))}    /    ${i.days} Trainingstage pro Woche    /    ${i.reading.weight} kg"))
    p.line(i.goals)
    var start = 1
    for (phase in plan.phases) {
        p.line(lang.text("Weeks $start - ${phase.throughWeek}", "Wochen $start–${phase.throughWeek}"), 15f, true)
        p.line(phase.focus)
        for (ex in phase.exercises.sortedBy { it.session }) {
            p.line(lang.text("${ex.session}   /   ${names.getValue(ex.machine)}     ${ex.sets} sets x ${ex.reps} reps", "${ex.session}   /   ${names.getValue(ex.machine)}     ${ex.sets} ${if (ex.sets == 1) "Satz" else "Sätze"} x ${ex.reps} Wdh."))
        }
        start = phase.throughWeek + 1
    }
    p.page()
    p.line(lang.text("Movement practice", "Bewegungstraining"), 16f, true)
    p.line(plan.movement)
    p.line(lang.text("Daily nutrition targets", "Tägliche Nährstoffziele"), 16f, true)
    with(plan.macros) { p.line(lang.text("$calories kcal    /    $protein g protein    /    $carbs g carbohydrate    /    $fat g fat", "$calories kcal    /    $protein g Protein    /    $carbs g Kohlenhydrate    /    $fat g Fett")) }
    p.line(plan.nutrition)
    if (review.supplements.includeInPdf) {
        val products = review.supplements.approved(catalog, plan.macros.protein, lang)
        p.line(lang.text("Optional supplements", "Optionale Nahrungsergänzung"), 16f, true)
        p.line(lang.text("The gym sells these products. No purchase is required.", "Das Studio verkauft diese Produkte. Ein Kauf ist freiwillig."))
        products.forEach {
            p.line(it.product.label, 11f, true)
            p.line(it.reason)
        }
        p.line(lang.text("Check the label and allergens. Ask a healthcare professional if suitability is uncertain.", "Prüfe das Etikett und die Allergene. Frage bei Unsicherheit eine medizinische Fachperson."))
        p.line(lang.text("NIH Office of Dietary Supplements, Exercise and Athletic Performance", "NIH Office of Dietary Supplements, Bewegung und sportliche Leistung"), 9f)
        p.line("https://ods.od.nih.gov/factsheets/ExerciseAndAthleticPerformance-HealthProfessional/", 9f)
    }
    p.line(lang.text("Sleep and recovery", "Schlaf und Regeneration"), 16f, true)
    p.line(plan.sleep)
    p.line(lang.text("Track and review", "Fortschritt und Check-ins"), 16f, true)
    p.line(plan.tracking)
    p.line(lang.text("Suggested review weeks: ", "Empfohlene Check-ins in den Wochen: ") + plan.checkIns.joinToString())
    p.line(lang.text("Repeat gait observation, seca, EGYM Hub flexibility and maximum strength with your trainer. Agree on timing and any extra fees first.", "Prüfe mit deinem Trainer erneut Gangbild, seca-Messwerte, Beweglichkeit am EGYM Hub und Maximalkraft. Vereinbare Termine und allfällige Kosten im Voraus."))
    p.line(lang.text("Further reading", "Weitere Quellen"), 15f, true)
    catalog.guides.forEach { p.reference(it.title, it.source) }
    p.line(lang.text("Individual programming and targets are coaching estimates. Stop if you experience pain and seek professional advice.", "Trainingsplan und Zielwerte sind Schätzungen. Unterbrich das Training bei Schmerzen und hole fachlichen Rat ein."), 9f)
    p.finish()
    ByteArrayOutputStream().also { doc.save(it) }.toByteArray()
}
