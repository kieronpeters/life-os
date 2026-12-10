package com.lifeos.hub.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * The single local-first database. Everything the user creates lives here first;
 * sync only ever moves copies in or out of it.
 */
@Database(
    entities = [
        TaskEntity::class,
        ExerciseEntity::class,
        ProgramDayEntity::class,
        ProgramExerciseEntity::class,
        WorkoutSessionEntity::class,
        WorkoutSetEntity::class,
        ExpenseEntity::class,
        BudgetEntity::class,
        ShoppingItemEntity::class,
        HoldingEntity::class,
        PortfolioSnapshotEntity::class,
        ServiceEntity::class,
        SyncRunEntity::class,
        SyncEventEntity::class,
        ConflictEntity::class,
        ProposalEntity::class,
        NoteEntity::class,
        MetaEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class LifeOsDatabase : RoomDatabase() {

    abstract fun taskDao(): TaskDao
    abstract fun fitnessDao(): FitnessDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun shoppingDao(): ShoppingDao
    abstract fun portfolioDao(): PortfolioDao
    abstract fun serviceDao(): ServiceDao
    abstract fun syncDao(): SyncDao
    abstract fun proposalDao(): ProposalDao
    abstract fun noteDao(): NoteDao
    abstract fun metaDao(): MetaDao

    companion object {
        const val NAME = "lifeos.db"

        @Volatile
        private var instance: LifeOsDatabase? = null

        fun getInstance(context: Context): LifeOsDatabase =
            instance ?: synchronized(this) {
                instance ?: build(context.applicationContext).also { instance = it }
            }

        private fun build(context: Context): LifeOsDatabase =
            Room.databaseBuilder(context, LifeOsDatabase::class.java, NAME)
                .fallbackToDestructiveMigration(dropAllTables = false)
                .build()
    }
}
