package com.codeartify.membership.transformation

import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.PDType1Font
import org.apache.pdfbox.pdmodel.font.Standard14Fonts
import java.io.ByteArrayOutputStream

private class Pages(val doc: PDDocument) {
    private val regular = PDType1Font(Standard14Fonts.FontName.HELVETICA)
    private val bold = PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD)
    private var y = 0f
    private lateinit var out: PDPageContentStream

    fun page() {
        if (::out.isInitialized) out.close()
        val page = PDPage(PDRectangle.A4)
        doc.addPage(page)
        out = PDPageContentStream(doc, page)
        out.setNonStrokingColor(java.awt.Color(21, 61, 45))
        out.addRect(0f, 774f, 596f, 68f)
        out.fill()
        y = 800f
        line("FITNESSLAB     /     TRANSFORMATION                                           ${doc.numberOfPages}", 13f, true)
        y = 739f
    }

    fun line(text: String, size: Float = 11f, heading: Boolean = false) {
        if (heading) y -= 7
        val font = if (heading) bold else regular
        val clean = text.replace(Regex("\\s+"), " ").map {
            if (it.code in 32..126 || it.code in 161..255) it else '-'
        }.joinToString("")
        var rest = clean.trim()
        while (rest.isNotEmpty()) {
            if (y < 48) page()
            var count = minOf(rest.length, 125)
            while (font.getStringWidth(rest.take(count)) * size > 490000) count--
            if (count < rest.length) rest.take(count).lastIndexOf(' ').takeIf { it > 0 }?.let { count = it }
            out.beginText()
            if (y > 774) out.setNonStrokingColor(java.awt.Color(206, 248, 112))
            else if (heading) out.setNonStrokingColor(java.awt.Color(23, 85, 60))
            else out.setNonStrokingColor(java.awt.Color(40, 53, 48))
            out.setFont(font, size)
            out.newLineAtOffset(50f, y)
            out.showText(rest.take(count))
            out.endText()
            y -= size + 5
            rest = rest.drop(count).trimStart()
        }
    }

    fun finish() = out.close()
}

fun customerPdf(name: String, review: Review, catalog: Catalog): ByteArray = PDDocument().use { doc ->
    val p = Pages(doc)
    val i = review.intake
    val plan = review.plan
    val names = catalog.items.associate { it.id to it.label }
    p.page()
    p.line(name, 23f, true)
    p.line("Baseline ${i.reading.date}    /    ${i.days} training days per week    /    ${i.reading.weight} kg")
    p.line(i.goals)
    var start = 1
    for (phase in plan.phases) {
        p.line("Weeks $start - ${phase.throughWeek}", 15f, true)
        p.line(phase.focus)
        for (ex in phase.exercises.sortedBy { it.session }) {
            p.line("${ex.session}   /   ${names.getValue(ex.machine)}     ${ex.sets} sets x ${ex.reps} reps")
        }
        start = phase.throughWeek + 1
    }
    p.page()
    p.line("Movement practice", 16f, true)
    p.line(plan.movement)
    p.line("Daily nutrition targets", 16f, true)
    with(plan.macros) { p.line("$calories kcal    /    $protein g protein    /    $carbs g carbohydrate    /    $fat g fat") }
    p.line(plan.nutrition)
    p.line("Sleep and recovery", 16f, true)
    p.line(plan.sleep)
    p.line("Track and review", 16f, true)
    p.line(plan.tracking)
    p.line("Suggested review weeks: " + plan.checkIns.joinToString())
    p.line("Repeat gait observation, seca and maximum strength with your trainer. Agree on timing and any extra fees first.")
    p.line("Further reading", 15f, true)
    catalog.guides.forEach { p.line(it.title, 10f, true); p.line(it.source, 9f) }
    p.line("Individual programming and targets are coaching estimates. Stop if you experience pain and seek professional advice.", 9f)
    p.finish()
    ByteArrayOutputStream().also { doc.save(it) }.toByteArray()
}
