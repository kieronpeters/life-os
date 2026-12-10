package com.lifeos.hub.data.repository

import com.lifeos.hub.data.local.ConflictEntity
import com.lifeos.hub.data.local.SyncDao
import com.lifeos.hub.data.local.SyncEventEntity
import com.lifeos.hub.data.local.SyncRunEntity
import kotlinx.coroutines.flow.Flow

/** Read model over sync history, kept apart from the engine itself. */
class SyncHistoryRepository(private val dao: SyncDao) {
    val runs: Flow<List<SyncRunEntity>> = dao.observeRuns(20)
    val latestRun: Flow<SyncRunEntity?> = dao.observeLatestRun()
    val events: Flow<List<SyncEventEntity>> = dao.observeEvents(40)
    val conflicts: Flow<List<ConflictEntity>> = dao.observeConflicts()

    suspend fun latest(): SyncRunEntity? = dao.latestRun()
    suspend fun recentEvents(limit: Int = 12): List<SyncEventEntity> = dao.recentEvents(limit)
    suspend fun eventCount(): Int = dao.eventCount()
}
