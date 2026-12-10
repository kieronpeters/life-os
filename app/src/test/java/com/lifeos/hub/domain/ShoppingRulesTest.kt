package com.lifeos.hub.domain

import com.google.common.truth.Truth.assertThat
import com.lifeos.hub.data.local.ShoppingItemEntity
import com.lifeos.hub.data.model.ShoppingStatus
import org.junit.Test

class ShoppingRulesTest {

    @Test
    fun normalisesTextLikeTheCompanionApp() {
        assertThat(ShoppingRules.normalizeText("  oat   milk  ")).isEqualTo("oat milk")
        assertThat(ShoppingRules.normalizeText(null)).isEmpty()
        assertThat(ShoppingRules.normalizeText("x".repeat(300))).hasLength(ShoppingRules.MAX_TEXT_LENGTH)
        assertThat(ShoppingRules.isValidText("   ")).isFalse()
        assertThat(ShoppingRules.isValidText(" milk ")).isTrue()
    }

    @Test
    fun clampsQuantityBetweenOneAndNinetyNine() {
        assertThat(ShoppingRules.clampQuantity(0)).isEqualTo(1)
        assertThat(ShoppingRules.clampQuantity(-5)).isEqualTo(1)
        assertThat(ShoppingRules.clampQuantity(50)).isEqualTo(50)
        assertThat(ShoppingRules.clampQuantity(1000)).isEqualTo(99)
        assertThat(ShoppingRules.clampQuantity(null)).isEqualTo(1)
    }

    @Test
    fun toggleFollowsTheCircleBehaviour() {
        assertThat(ShoppingRules.toggle(ShoppingStatus.TO_BUY)).isEqualTo(ShoppingStatus.BOUGHT)
        assertThat(ShoppingRules.toggle(ShoppingStatus.BOUGHT)).isEqualTo(ShoppingStatus.TO_BUY)
        assertThat(ShoppingRules.toggle(ShoppingStatus.SKIPPED)).isEqualTo(ShoppingStatus.TO_BUY)
        assertThat(ShoppingRules.toggle(ShoppingStatus.SUBSTITUTED)).isEqualTo(ShoppingStatus.TO_BUY)
    }

    @Test
    fun statusKeysRoundTripIncludingLegacySpellings() {
        assertThat(ShoppingStatus.fromKey("to-buy")).isEqualTo(ShoppingStatus.TO_BUY)
        assertThat(ShoppingStatus.fromKey("to_buy")).isEqualTo(ShoppingStatus.TO_BUY)
        assertThat(ShoppingStatus.fromKey("BOUGHT")).isEqualTo(ShoppingStatus.BOUGHT)
        assertThat(ShoppingStatus.fromKey(null)).isEqualTo(ShoppingStatus.TO_BUY)
    }

    @Test
    fun summaryCountsResolvedStates() {
        val items = listOf(
            item(1, "Milk", ShoppingStatus.TO_BUY),
            item(2, "Eggs", ShoppingStatus.TO_BUY),
            item(3, "Rice", ShoppingStatus.BOUGHT),
            item(4, "Oil", ShoppingStatus.SKIPPED),
        )
        val summary = ShoppingRules.summary(items)
        assertThat(summary.total).isEqualTo(4)
        assertThat(summary.open).isEqualTo(2)
        assertThat(summary.resolved).isEqualTo(2)
        assertThat(summary.fraction).isWithin(0.0001f).of(0.5f)
    }

    @Test
    fun pendingIsOrderedByCreationAndLimited() {
        val items = listOf(
            item(3, "Third", ShoppingStatus.TO_BUY, createdAt = 3),
            item(1, "First", ShoppingStatus.TO_BUY, createdAt = 1),
            item(2, "Second", ShoppingStatus.TO_BUY, createdAt = 2),
            item(4, "Bought", ShoppingStatus.BOUGHT, createdAt = 0),
        )
        assertThat(ShoppingRules.pending(items, limit = 2).map { it.text })
            .containsExactly("First", "Second")
            .inOrder()
    }

    private fun item(
        id: Long,
        text: String,
        status: ShoppingStatus,
        createdAt: Long = id,
    ) = ShoppingItemEntity(id = id, text = text, status = status.key, createdAt = createdAt)
}
