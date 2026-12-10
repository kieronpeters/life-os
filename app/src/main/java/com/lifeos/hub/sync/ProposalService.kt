package com.lifeos.hub.sync

import com.google.gson.Gson
import com.lifeos.hub.core.util.Dates
import com.lifeos.hub.data.local.ProposalDao
import com.lifeos.hub.data.local.ProposalEntity
import com.lifeos.hub.data.local.SyncDao
import com.lifeos.hub.data.local.SyncEventEntity
import com.lifeos.hub.data.model.ProposalKind
import com.lifeos.hub.data.model.ProposalStatus
import com.lifeos.hub.integration.CompanionBridge
import java.time.Clock
import java.time.Instant
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow

/** Payload written for every proposed reminder. */
data class ReminderProposalPayload(
    val title: String,
    val notes: String,
    val dueAt: Long?,
    val allDay: Boolean,
    val priority: String,
    val listKey: String,
)

data class ShoppingProposalPayload(
    val text: String,
    val quantity: Int,
)

data class ExpenseProposalPayload(
    val amountCents: Long,
    val categoryKey: String,
    val note: String,
    val occurredAt: Long,
)

data class CalendarProposalPayload(
    val title: String,
    val description: String,
    val beginMillis: Long,
    val endMillis: Long,
)

data class ProposalDecision(
    val id: Long,
    val status: ProposalStatus,
    val message: String,
)

/**
 * The approval gate for every cross-app change.
 *
 * Nothing leaves LifeOS until the user approves it here. Approval performs the
 * handoff (share sheet, calendar composer) or records that the change is kept in
 * the local mirror because the companion app is not installed.
 */
class ProposalService(
    private val proposalDao: ProposalDao,
    private val syncDao: SyncDao,
    private val bridge: CompanionBridge,
    private val clock: Clock,
    private val gson: Gson,
) {
    val all: Flow<List<ProposalEntity>> = proposalDao.observeAll()
    val pending: Flow<List<ProposalEntity>> = proposalDao.observePending()
    val pendingCount: Flow<Int> = proposalDao.observePendingCount()

    suspend fun proposeReminder(
        title: String,
        notes: String = "",
        dueAt: Long? = null,
        allDay: Boolean = true,
        priority: String = "normal",
        listKey: String = "personal",
        targetServiceId: String = ServiceCatalog.REMINDERS,
    ): Long {
        val payload = ReminderProposalPayload(title, notes, dueAt, allDay, priority, listKey)
        val due = Dates.dueLabel(dueAt, allDay, clock.instant(), clock.zone)
        val detail = buildString {
            append("Todo Planner")
            if (due != null) append(" · $due")
            if (notes.isNotBlank()) append(" · ${notes.take(80)}")
        }
        return proposalDao.insert(
            ProposalEntity(
                kind = ProposalKind.TASK.key,
                title = title,
                detail = detail,
                payloadJson = gson.toJson(payload),
                targetServiceId = targetServiceId,
                status = ProposalStatus.PENDING.key,
                createdAt = clock.millis(),
            ),
        )
    }

    suspend fun proposeShoppingItem(
        text: String,
        quantity: Int,
        targetServiceId: String = ServiceCatalog.SHOPPING,
    ): Long = proposalDao.insert(
        ProposalEntity(
            kind = ProposalKind.SHOPPING.key,
            title = text,
            detail = "Shopping List · quantity $quantity",
            payloadJson = gson.toJson(ShoppingProposalPayload(text, quantity)),
            targetServiceId = targetServiceId,
            createdAt = clock.millis(),
        ),
    )

    suspend fun proposeExpense(
        amountCents: Long,
        categoryKey: String,
        note: String,
        occurredAt: Long,
        targetServiceId: String = ServiceCatalog.EXPENSES,
    ): Long = proposalDao.insert(
        ProposalEntity(
            kind = ProposalKind.EXPENSE.key,
            title = note.ifBlank { "Expense" },
            detail = "Personal Expenses · ${com.lifeos.hub.data.model.Money.formatEur(amountCents)}",
            payloadJson = gson.toJson(ExpenseProposalPayload(amountCents, categoryKey, note, occurredAt)),
            targetServiceId = targetServiceId,
            createdAt = clock.millis(),
        ),
    )

    suspend fun proposeCalendarEvent(
        title: String,
        description: String,
        beginMillis: Long,
        endMillis: Long,
    ): Long {
        val begin = Dates.timeLabel(Instant.ofEpochMilli(beginMillis), clock.zone)
        val end = Dates.timeLabel(Instant.ofEpochMilli(endMillis), clock.zone)
        return proposalDao.insert(
            ProposalEntity(
                kind = ProposalKind.CALENDAR_EVENT.key,
                title = title,
                detail = "Google Calendar · $begin–$end",
                payloadJson = gson.toJson(
                    CalendarProposalPayload(title, description, beginMillis, endMillis),
                ),
                targetServiceId = ServiceCatalog.GOOGLE,
                createdAt = clock.millis(),
            ),
        )
    }

    suspend fun approve(id: Long): ProposalDecision {
        val proposal = proposalDao.findById(id)
            ?: return ProposalDecision(id, ProposalStatus.FAILED, "That proposal no longer exists")
        if (proposal.status != ProposalStatus.PENDING.key) {
            return ProposalDecision(
                id,
                ProposalStatus.fromKey(proposal.status),
                "Already ${ProposalStatus.fromKey(proposal.status).label.lowercase()}",
            )
        }
        val now = clock.millis()
        val result = runCatching { apply(proposal) }
        val outcome = result.getOrElse { error ->
            ProposalStatus.FAILED to (error.message ?: "The handoff could not be completed")
        }
        val status = outcome.first
        val message = outcome.second
        proposalDao.setStatus(
            id = id,
            status = status.key,
            decidedAt = now,
            appliedAt = now,
            result = message,
        )
        syncDao.insertEvent(
            SyncEventEntity(
                runId = null,
                serviceId = proposal.targetServiceId,
                action = if (status == ProposalStatus.APPLIED) "approve" else "fail",
                summary = "${proposal.title} — $message",
                at = now,
            ),
        )
        return ProposalDecision(id, status, message)
    }

    suspend fun reject(id: Long): ProposalDecision {
        val proposal = proposalDao.findById(id)
            ?: return ProposalDecision(id, ProposalStatus.FAILED, "That proposal no longer exists")
        val now = clock.millis()
        proposalDao.setStatus(
            id = id,
            status = ProposalStatus.REJECTED.key,
            decidedAt = now,
            appliedAt = null,
            result = "Dismissed — nothing was shared",
        )
        syncDao.insertEvent(
            SyncEventEntity(
                runId = null,
                serviceId = proposal.targetServiceId,
                action = "reject",
                summary = "${proposal.title} — dismissed by you",
                at = now,
            ),
        )
        return ProposalDecision(id, ProposalStatus.REJECTED, "Dismissed")
    }

    private fun apply(proposal: ProposalEntity): Pair<ProposalStatus, String> {
        val kind = ProposalKind.fromKey(proposal.kind)
        return when (kind) {
            ProposalKind.TASK -> {
                val payload = gson.fromJson(proposal.payloadJson, ReminderProposalPayload::class.java)
                val packageName = ServiceCatalog.byId(proposal.targetServiceId)?.packageName
                    ?: "com.todoplanner"
                val body = buildString {
                    append(payload.title)
                    val due = Dates.dueLabel(payload.dueAt, payload.allDay, clock.instant(), clock.zone)
                    if (due != null) append("\nDue: ").append(due)
                    if (payload.notes.isNotBlank()) append("\n").append(payload.notes)
                }
                when {
                    !bridge.isInstalled(packageName) ->
                        ProposalStatus.APPLIED to
                            "Kept in LifeOS — Todo Planner is not installed on this device"

                    bridge.shareTo(packageName, "New reminder", body) ->
                        ProposalStatus.APPLIED to "Offered to Todo Planner"

                    // The companion app cannot receive a share, so hand the text over
                    // through the clipboard and bring the app to the front instead.
                    bridge.copyToClipboard(body) -> {
                        bridge.launchApp(packageName)
                        ProposalStatus.APPLIED to
                            "Copied to the clipboard — paste it into Todo Planner"
                    }

                    else -> ProposalStatus.FAILED to "Todo Planner could not receive the reminder"
                }
            }

            ProposalKind.CALENDAR_EVENT -> {
                val payload = gson.fromJson(proposal.payloadJson, CalendarProposalPayload::class.java)
                if (payload.beginMillis <= 0L) {
                    ProposalStatus.FAILED to "The event has no start time"
                } else if (bridge.insertCalendarEvent(
                        payload.title,
                        payload.description,
                        payload.beginMillis,
                        payload.endMillis,
                    )
                ) {
                    ProposalStatus.APPLIED to "Calendar composer opened"
                } else {
                    ProposalStatus.FAILED to "No calendar app accepted the event"
                }
            }

            ProposalKind.SHOPPING ->
                ProposalStatus.APPLIED to "Added to the shopping mirror"

            ProposalKind.EXPENSE ->
                ProposalStatus.APPLIED to "Added to the expenses mirror"

            ProposalKind.NOTE ->
                ProposalStatus.APPLIED to "Note prepared for the Drive folder"
        }
    }

    /** Builds the calendar window for a reminder (default: a one-hour slot). */
    fun calendarWindow(dueAt: Long?): Pair<Long, Long> {
        val begin = dueAt ?: run {
            val date = Dates.localDate(clock.instant(), clock.zone)
            Dates.at(date, LocalTime.of(9, 0), clock.zone).toEpochMilli()
        }
        return begin to begin + 60 * 60 * 1000L
    }
}
