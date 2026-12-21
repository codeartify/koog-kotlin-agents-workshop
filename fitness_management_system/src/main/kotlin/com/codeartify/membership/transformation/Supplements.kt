package com.codeartify.membership.transformation

import com.codeartify.membership.Language
data class SupplementReview(
    val interested: Boolean = false,
    val suitabilityChecked: Boolean = false,
    val repeatedEfforts: Boolean = false,
    val foodProtein: Int? = null,
    val dairySuitable: Boolean = false,
    val selected: List<String> = emptyList(),
    val includeInPdf: Boolean = false
) {
    fun suggestions(catalog: Catalog, proteinTarget: Int, language: Language = Language.ENGLISH): List<SupplementOption> {
        if (!interested || !suitabilityChecked) return emptyList()
        if (foodProtein != null && foodProtein !in 0..400)
            throw PlanValidation(listOf("Check estimated daily protein from food (0–400 g)."))

        return catalog.items.filter { it.kind == "SUPPLEMENT" }.mapNotNull { product ->
            when (product.id) {
                "prozis-creatine" -> if (repeatedEfforts) SupplementOption(
                    product, language.text("Creatine monohydrate may support repeated short, high-intensity efforts during strength training.",
                        "Kreatinmonohydrat kann die Leistung bei wiederholten kurzen, intensiven Belastungen im Krafttraining unterstützen.")
                ) else null
                "prozis-whey" -> if (dairySuitable && foodProtein != null && foodProtein < proteinTarget) SupplementOption(
                    product, language.text("Meals are about ${proteinTarget - foodProtein} g below the daily protein target. " +
                        "Try protein-rich foods first. Whey is an optional convenience and contains milk.",
                        "Mit deinen Mahlzeiten fehlen dir rund ${proteinTarget - foodProtein} g Protein pro Tag. Bevorzuge proteinreiche Lebensmittel. Molkenprotein ist eine freiwillige Ergänzung und enthält Milch.")
                ) else null
                else -> null
            }
        }
    }

    fun approved(catalog: Catalog, proteinTarget: Int, language: Language = Language.ENGLISH): List<SupplementOption> {
        val choices = suggestions(catalog, proteinTarget, language).filter { it.product.id in selected }
        if (choices.size != selected.size || (includeInPdf && choices.isEmpty()))
            throw PlanValidation(listOf("Review supplement suitability, protein intake and active products before approval."))
        return choices
    }
}

data class SupplementOption(val product: Item, val reason: String)
data class SupplementRequest(val review: SupplementReview, val proteinTarget: Int)
