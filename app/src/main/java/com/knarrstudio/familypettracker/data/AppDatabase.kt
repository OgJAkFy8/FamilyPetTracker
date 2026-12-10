package com.knarrstudio.familypettracker.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        Pet::class, Member::class, Food::class, Meal::class, HealthEvent::class, Reminder::class,
        PresenceEvent::class, Station::class, StationFeeding::class, StationVisit::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): PetTrackerDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        /** Version 2: dry/wet food, health counts, outdoor pets and arrivals/departures. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `pets` ADD COLUMN `outdoor` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `meals` ADD COLUMN `foodType` TEXT NOT NULL DEFAULT 'DRY'")
                db.execSQL("ALTER TABLE `meals` ADD COLUMN `feedingId` TEXT")
                db.execSQL("ALTER TABLE `health_events` ADD COLUMN `count` INTEGER NOT NULL DEFAULT 1")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `presence_events` (`id` TEXT NOT NULL, `petId` TEXT NOT NULL, " +
                        "`arrived` INTEGER NOT NULL, `notes` TEXT NOT NULL, `memberId` TEXT, " +
                        "`timestamp` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_presence_events_petId` ON `presence_events` (`petId`)")
            }
        }

        /** Version 3: shared feeding stations and who ate from them. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `stations` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                        "`petIds` TEXT NOT NULL, `notes` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `station_feedings` (`id` TEXT NOT NULL, `stationId` TEXT NOT NULL, " +
                        "`feedingId` TEXT NOT NULL, `foodId` TEXT, `foodType` TEXT NOT NULL, `quartersEaten` INTEGER NOT NULL, " +
                        "`photoPath` TEXT, `memberId` TEXT, `notes` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_station_feedings_stationId` ON `station_feedings` (`stationId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_station_feedings_feedingId` ON `station_feedings` (`feedingId`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `station_visits` (`id` TEXT NOT NULL, `stationId` TEXT NOT NULL, " +
                        "`feedingId` TEXT, `visitor` TEXT NOT NULL, `petId` TEXT, `liked` INTEGER NOT NULL, " +
                        "`memberId` TEXT, `notes` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_station_visits_stationId` ON `station_visits` (`stationId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_station_visits_petId` ON `station_visits` (`petId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_station_visits_feedingId` ON `station_visits` (`feedingId`)")
            }
        }

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "pettracker.db",
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { instance = it }
            }
    }
}
