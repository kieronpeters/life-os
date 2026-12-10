package com.lifeos.hub.data.model

/** Theme choice, persisted in settings and applied by [com.lifeos.hub.core.design.LifeOsTheme]. */
enum class AppearanceMode(val key: String, val label: String) {
    DARK("dark", "Dark"),
    LIGHT("light", "Light"),
    SYSTEM("system", "System"),
    ;

    companion object {
        fun fromKey(key: String?): AppearanceMode = entries.firstOrNull { it.key == key } ?: DARK
    }
}

/** Accent palette keys; the palettes themselves live in the design layer. */
enum class AccentPalette(val key: String, val label: String) {
    VIOLET("violet", "Violet"),
    AURORA("aurora", "Aurora"),
    SUNSET("sunset", "Sunset"),
    EMERALD("emerald", "Emerald"),
    ;

    companion object {
        fun fromKey(key: String?): AccentPalette = entries.firstOrNull { it.key == key } ?: VIOLET
    }
}

/** Direction of an expense entry. */
enum class TransactionKind(val key: String) {
    EXPENSE("expense"),
    INCOME("income"),
    ;

    companion object {
        fun fromKey(key: String?): TransactionKind = entries.firstOrNull { it.key == key } ?: EXPENSE
    }
}

/** Shopping-list item lifecycle, ported from the shopping list PWA. */
enum class ShoppingStatus(val key: String, val label: String) {
    TO_BUY("to-buy", "To buy"),
    BOUGHT("bought", "Bought"),
    SUBSTITUTED("substituted", "Substituted"),
    SKIPPED("skipped", "Skipped"),
    ;

    val isResolved: Boolean get() = this != TO_BUY

    companion object {
        fun fromKey(key: String?): ShoppingStatus {
            val normalized = key?.lowercase()?.replace("_", "-")
            return entries.firstOrNull { it.key == normalized } ?: TO_BUY
        }
    }
}

/** How a service is integrated with LifeOS. */
enum class ServiceKind(val key: String) {
    COMPANION_APP("companion"),
    GOOGLE("google"),
    BROKER("broker"),
    STORAGE("storage"),
    AI("ai"),
    ;

    companion object {
        fun fromKey(key: String?): ServiceKind = entries.firstOrNull { it.key == key } ?: COMPANION_APP
    }
}

/** Connection state of a service in the discovery/registry surface. */
enum class ServiceStatus(val key: String, val label: String) {
    CONNECTED("connected", "Connected"),
    DISCOVERED("discovered", "Detected"),
    DISCONNECTED("disconnected", "Not linked"),
    UNAVAILABLE("unavailable", "Unavailable"),
    ;

    companion object {
        fun fromKey(key: String?): ServiceStatus =
            entries.firstOrNull { it.key == key } ?: DISCONNECTED
    }
}

/** Outcome of a sync pass, per service and in aggregate. */
enum class SyncOutcome(val key: String, val label: String) {
    SUCCESS("success", "Synced"),
    SKIPPED_OFFLINE("skipped-offline", "Waiting for network"),
    NOT_CONNECTED("not-connected", "Not connected"),
    NEEDS_ATTENTION("needs-attention", "Needs attention"),
    FAILED("failed", "Failed"),
    ;

    companion object {
        fun fromKey(key: String?): SyncOutcome = entries.firstOrNull { it.key == key } ?: SUCCESS
    }
}

/** Lifecycle of a proposed cross-app update awaiting explicit approval. */
enum class ProposalStatus(val key: String, val label: String) {
    PENDING("pending", "Awaiting approval"),
    APPROVED("approved", "Approved"),
    REJECTED("rejected", "Rejected"),
    APPLIED("applied", "Applied"),
    FAILED("failed", "Could not apply"),
    ;

    val isOpen: Boolean get() = this == PENDING

    companion object {
        fun fromKey(key: String?): ProposalStatus = entries.firstOrNull { it.key == key } ?: PENDING
    }
}

/** What kind of entity a proposal concerns. */
enum class ProposalKind(val key: String, val label: String) {
    TASK("task", "Reminder"),
    EXPENSE("expense", "Expense"),
    SHOPPING("shopping", "Shopping item"),
    CALENDAR_EVENT("calendar-event", "Calendar event"),
    NOTE("note", "Note"),
    ;

    companion object {
        fun fromKey(key: String?): ProposalKind = entries.firstOrNull { it.key == key } ?: TASK
    }
}

/** Where a row came from, which drives the sync badge in the UI. */
enum class RecordOrigin(val key: String) {
    LOCAL("local"),
    IMPORTED("imported"),
    COMPANION("companion"),
    SEED("seed"),
    ;

    companion object {
        fun fromKey(key: String?): RecordOrigin = entries.firstOrNull { it.key == key } ?: LOCAL
    }
}

/** Priority of a task; used for ordering and the coloured priority dot. */
enum class TaskPriority(val key: String, val label: String, val weight: Int) {
    LOW("low", "Low", 0),
    NORMAL("normal", "Normal", 1),
    HIGH("high", "High", 2),
    ;

    companion object {
        fun fromKey(key: String?): TaskPriority = entries.firstOrNull { it.key == key } ?: NORMAL
    }
}
