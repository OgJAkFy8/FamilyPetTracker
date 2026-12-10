package com.knarrstudio.familypettracker.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Makes sure updating the app keeps what people already logged. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = android.app.Application::class)
class MigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test
    fun migrate1To2_keepsExistingData() {
        helper.createDatabase(DB, 1).apply {
            execSQL("INSERT INTO pets (id, name, species, photoPath, notes, createdAt) VALUES ('p1', 'Frankie', 'Cat', NULL, '', 0)")
            execSQL("INSERT INTO foods (id, name, brand, barcode) VALUES ('f1', 'Chicken pate', '', '012345')")
            execSQL(
                "INSERT INTO meals (id, petId, foodId, quartersEaten, liked, photoPath, memberId, notes, timestamp) " +
                    "VALUES ('m1', 'p1', 'f1', 3, 1, NULL, NULL, '', 1000)"
            )
            execSQL(
                "INSERT INTO health_events (id, petId, type, notes, photoPath, memberId, timestamp) " +
                    "VALUES ('h1', 'p1', 'PEE', '', NULL, NULL, 2000)"
            )
            close()
        }

        // Also checks the upgraded tables exactly match what the app expects.
        val db = helper.runMigrationsAndValidate(DB, 2, true, AppDatabase.MIGRATION_1_2)

        db.query("SELECT name, outdoor FROM pets").use {
            it.moveToFirst()
            assertEquals("Frankie", it.getString(0))
            assertEquals(0, it.getInt(1))
        }
        db.query("SELECT quartersEaten, liked, foodType, feedingId FROM meals WHERE id = 'm1'").use {
            it.moveToFirst()
            assertEquals(3, it.getInt(0))
            assertEquals(1, it.getInt(1))
            assertEquals("DRY", it.getString(2))
            assertEquals(true, it.isNull(3))
        }
        db.query("SELECT type, count FROM health_events").use {
            it.moveToFirst()
            assertEquals("PEE", it.getString(0))
            assertEquals(1, it.getInt(1))
        }
        db.query("SELECT COUNT(*) FROM presence_events").use {
            it.moveToFirst()
            assertEquals(0, it.getInt(0))
        }
    }

    @Test
    fun migrate2To3_addsStationsAndKeepsData() {
        helper.createDatabase(DB, 2).apply {
            execSQL("INSERT INTO pets (id, name, species, photoPath, notes, createdAt, outdoor) VALUES ('p1', 'Felix', 'Cat', NULL, '', 0, 1)")
            execSQL(
                "INSERT INTO presence_events (id, petId, arrived, notes, memberId, timestamp) VALUES ('a1', 'p1', 1, '', NULL, 5)"
            )
            close()
        }
        val db = helper.runMigrationsAndValidate(DB, 3, true, AppDatabase.MIGRATION_2_3)
        db.query("SELECT name, outdoor FROM pets").use {
            it.moveToFirst()
            assertEquals("Felix", it.getString(0))
            assertEquals(1, it.getInt(1))
        }
        db.query("SELECT COUNT(*) FROM presence_events").use {
            it.moveToFirst()
            assertEquals(1, it.getInt(0))
        }
        db.query("SELECT COUNT(*) FROM stations").use {
            it.moveToFirst()
            assertEquals(0, it.getInt(0))
        }
    }

    @Test
    fun migrate3To4_addsMedsAndKeepsData() {
        helper.createDatabase(DB, 3).apply {
            execSQL("INSERT INTO stations (id, name, petIds, notes, createdAt) VALUES ('s1', 'Porch bowl', 'p1', '', 0)")
            close()
        }
        val db = helper.runMigrationsAndValidate(DB, 4, true, AppDatabase.MIGRATION_3_4)
        db.query("SELECT name FROM stations").use {
            it.moveToFirst()
            assertEquals("Porch bowl", it.getString(0))
        }
        db.query("SELECT COUNT(*) FROM med_doses").use {
            it.moveToFirst()
            assertEquals(0, it.getInt(0))
        }
    }

    @Test
    fun migrate4To5_keepsReminders() {
        helper.createDatabase(DB, 4).apply {
            execSQL(
                "INSERT INTO reminders (id, petId, title, kind, timeMillis, repeat, assignedMemberId, notes, active) " +
                    "VALUES ('r1', NULL, 'Vet visit', 'APPOINTMENT', 1000, 'NONE', NULL, '', 1)"
            )
            close()
        }
        val db = helper.runMigrationsAndValidate(DB, 5, true, AppDatabase.MIGRATION_4_5)
        db.query("SELECT title, doneThrough FROM reminders").use {
            it.moveToFirst()
            assertEquals("Vet visit", it.getString(0))
            assertEquals(0L, it.getLong(1))
        }
    }

    @Test
    fun migrate1To4_allSteps() {
        helper.createDatabase(DB, 1).apply {
            execSQL("INSERT INTO pets (id, name, species, photoPath, notes, createdAt) VALUES ('p1', 'Frankie', 'Cat', NULL, '', 0)")
            close()
        }
        helper.runMigrationsAndValidate(
            DB, 5, true, AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4,
            AppDatabase.MIGRATION_4_5,
        )
    }

    private companion object {
        const val DB = "migration-test.db"
    }
}
