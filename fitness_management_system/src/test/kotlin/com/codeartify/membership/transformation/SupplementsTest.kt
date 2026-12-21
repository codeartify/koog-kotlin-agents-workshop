package com.codeartify.membership.transformation

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class SupplementsTest {
    private val whey = Item("prozis-whey", "SUPPLEMENT", "Whey", null)
    private val creatine = Item("prozis-creatine", "SUPPLEMENT", "Creatine", null)
    private val catalog = Catalog(listOf(whey, creatine), emptyList())
    private val screening = SupplementReview(
        interested = true, suitabilityChecked = true, repeatedEfforts = true, dairySuitable = true, foodProtein = 90
    )

    @Test fun `interest and suitability must both be confirmed`() {
        assertThat(screening.copy(interested = false).suggestions(catalog, 120)).isEmpty()
        assertThat(screening.copy(suitabilityChecked = false).suggestions(catalog, 120)).isEmpty()
    }

    @Test fun `a protein gap and dairy suitability are independent of the strength goal`() {
        val meals = screening.copy(repeatedEfforts = false)
        assertThat(meals.suggestions(catalog, 120).single().product).isEqualTo(whey)
        assertThat(meals.copy(dairySuitable = false).suggestions(catalog, 120)).isEmpty()
        assertThat(meals.copy(foodProtein = null).suggestions(catalog, 120)).isEmpty()
        assertThat(screening.suggestions(catalog, 90).single().product).isEqualTo(creatine)
    }

    @Test fun `a changed target or retired product invalidates an earlier choice`() {
        val chosen = screening.copy(selected = listOf(whey.id))
        assertThrows<PlanValidation> { chosen.approved(catalog, 90) }
        assertThrows<PlanValidation> { chosen.approved(Catalog(listOf(creatine), emptyList()), 120) }
        assertThrows<PlanValidation> { screening.copy(selected = listOf("unknown")).approved(catalog, 120) }
    }
}
