package com.lifeos.hub.domain

import com.lifeos.hub.data.local.ShoppingItemEntity
import com.lifeos.hub.data.model.ShoppingStatus

/**
 * Shopping-list rules, ported from the My Shopping List PWA so imported lists
 * behave exactly like the ones in the companion app.
 */
object ShoppingRules {

    const val MAX_TEXT_LENGTH = 200
    const val MIN_QUANTITY = 1
    const val MAX_QUANTITY = 99

    /** Trim, collapse inner whitespace and clamp to [MAX_TEXT_LENGTH]. */
    fun normalizeText(value: String?): String =
        value.orEmpty().trim().replace(Regex("\\s+"), " ").take(MAX_TEXT_LENGTH)

    fun clampQuantity(value: Int?): Int {
        val number = value ?: MIN_QUANTITY
        return number.coerceIn(MIN_QUANTITY, MAX_QUANTITY)
    }

    /** Tapping the circle: anything unresolved becomes bought; bought becomes to-buy. */
    fun toggle(status: ShoppingStatus): ShoppingStatus =
        if (status == ShoppingStatus.TO_BUY) ShoppingStatus.BOUGHT else ShoppingStatus.TO_BUY

    fun isValidText(text: String): Boolean = normalizeText(text).isNotEmpty()

    data class Summary(
        val total: Int,
        val open: Int,
        val resolved: Int,
    ) {
        val fraction: Float get() = if (total == 0) 0f else resolved.toFloat() / total.toFloat()
    }

    fun summary(items: List<ShoppingItemEntity>): Summary {
        val resolved = items.count { ShoppingStatus.fromKey(it.status).isResolved }
        return Summary(total = items.size, open = items.size - resolved, resolved = resolved)
    }

    fun pending(items: List<ShoppingItemEntity>, limit: Int = 4): List<ShoppingItemEntity> =
        items.filter { ShoppingStatus.fromKey(it.status) == ShoppingStatus.TO_BUY }
            .sortedBy { it.createdAt }
            .take(limit)
}
