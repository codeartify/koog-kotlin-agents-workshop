package com.codeartify.membership.transformation

data class SupplementReview(
    val interested: Boolean = false,
    val suitabilityChecked: Boolean = false,
    val repeatedEfforts: Boolean = false,
    val foodProtein: Int? = null,
    val dairySuitable: Boolean = false,
    val selected: List<String> = emptyList(),
    val includeInPdf: Boolean = false
) {
    fun suggestions(catalog: Catalog, proteinTarget: Int): List<SupplementOption> {
        if (!interested || !suitabilityChecked) return emptyList()
        if (foodProtein != null && foodProtein !in 0..400)
            throw PlanValidation(listOf("Check estimated daily protein from food (0–400 g)."))

        return catalog.items.filter { it.kind == "SUPPLEMENT" }.mapNotNull { product ->
            when (product.id) {
                "prozis-creatine" -> if (repeatedEfforts) SupplementOption(
                    product, "Creatine monohydrate may support repeated short, high-intensity efforts during strength training."
                ) else null
                "prozis-whey" -> if (dairySuitable && foodProtein != null && foodProtein < proteinTarget) SupplementOption(
                    product, "Meals are about ${proteinTarget - foodProtein} g below the daily protein target. " +
                        "Try protein-rich foods first. Whey is an optional convenience and contains milk."
                ) else null
                else -> null
            }
        }
    }

    fun approved(catalog: Catalog, proteinTarget: Int): List<SupplementOption> {
        val choices = suggestions(catalog, proteinTarget).filter { it.product.id in selected }
        if (choices.size != selected.size || (includeInPdf && choices.isEmpty()))
            throw PlanValidation(listOf("Review supplement suitability, protein intake and active products before approval."))
        return choices
    }
}

data class SupplementOption(val product: Item, val reason: String)
data class SupplementRequest(val review: SupplementReview, val proteinTarget: Int)
