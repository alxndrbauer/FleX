package com.flex.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS quota_rules (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                validFrom TEXT NOT NULL,
                officeQuotaPercent INTEGER NOT NULL,
                officeQuotaMinDays INTEGER NOT NULL
            )
        """)
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE time_blocks ADD COLUMN isDuration INTEGER NOT NULL DEFAULT 0")
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE settings ADD COLUMN monthlyWorkMinutes INTEGER NOT NULL DEFAULT 9252")
    }
}

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE settings ADD COLUMN initialOvertimeMinutes INTEGER NOT NULL DEFAULT 0")
    }
}

val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE time_blocks ADD COLUMN location TEXT NOT NULL DEFAULT 'OFFICE'")
        db.execSQL("""
            UPDATE time_blocks SET location = (
                SELECT work_days.location FROM work_days
                WHERE work_days.id = time_blocks.workDayId
            )
        """)
    }
}

val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE settings ADD COLUMN geofenceEnabled INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE settings ADD COLUMN geofenceLat REAL NOT NULL DEFAULT 0.0")
        db.execSQL("ALTER TABLE settings ADD COLUMN geofenceLon REAL NOT NULL DEFAULT 0.0")
        db.execSQL("ALTER TABLE settings ADD COLUMN geofenceRadiusMeters REAL NOT NULL DEFAULT 150.0")
    }
}

val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE settings ADD COLUMN geofenceAddress TEXT NOT NULL DEFAULT ''")
    }
}

val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE settings ADD COLUMN wifiAutoStampEnabled INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE settings ADD COLUMN wifiSsid TEXT NOT NULL DEFAULT ''")
    }
}

val MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE settings ADD COLUMN breakWarningEnabled INTEGER NOT NULL DEFAULT 1")
    }
}

val MIGRATION_10_11 = object : Migration(10, 11) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE settings ADD COLUMN workTimerNotificationEnabled INTEGER NOT NULL DEFAULT 1")
    }
}

val MIGRATION_11_12 = object : Migration(11, 12) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE settings ADD COLUMN calendarSyncEnabled INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE settings ADD COLUMN calendarId INTEGER NOT NULL DEFAULT -1")
        db.execSQL("ALTER TABLE settings ADD COLUMN calendarSyncTypes TEXT NOT NULL DEFAULT 'WORK,VACATION,SICK_DAY,FLEX_DAY,SPECIAL_VACATION,OVERTIME_DAY,SATURDAY_BONUS'")
        db.execSQL("ALTER TABLE settings ADD COLUMN calendarSyncOffice INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE settings ADD COLUMN calendarSyncHomeOffice INTEGER NOT NULL DEFAULT 1")
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS calendar_events (
                workDayId INTEGER PRIMARY KEY NOT NULL,
                calendarEventId INTEGER NOT NULL,
                calendarId INTEGER NOT NULL
            )
        """)
    }
}

val MIGRATION_12_13 = object : Migration(12, 13) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE settings ADD COLUMN calendarEventPrefix TEXT NOT NULL DEFAULT 'FleX'")
    }
}

val MIGRATION_13_14 = object : Migration(13, 14) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE settings ADD COLUMN calendarEventNoAlarm INTEGER NOT NULL DEFAULT 1")
    }
}

val MIGRATION_14_15 = object : Migration(14, 15) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE settings ADD COLUMN federalState TEXT NOT NULL DEFAULT 'HH'")
    }
}

val MIGRATION_15_16 = object : Migration(15, 16) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS holiday_cache (
                id TEXT NOT NULL PRIMARY KEY,
                date TEXT NOT NULL,
                name TEXT NOT NULL,
                federalState TEXT NOT NULL,
                year INTEGER NOT NULL
            )
        """.trimIndent())
    }
}

val MIGRATION_16_17 = object : Migration(16, 17) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS work_time_rules (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                validFrom TEXT NOT NULL,
                dailyWorkMinutes INTEGER NOT NULL,
                monthlyWorkMinutes INTEGER NOT NULL
            )
        """.trimIndent())
    }
}

val MIGRATION_17_18 = object : Migration(17, 18) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE work_time_rules ADD COLUMN workDays TEXT NOT NULL DEFAULT 'MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY'"
        )
    }
}

val MIGRATION_18_19 = object : Migration(18, 19) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE settings ADD COLUMN defaultStartTime TEXT NOT NULL DEFAULT '08:00'")
    }
}

val MIGRATION_19_20 = object : Migration(19, 20) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE settings ADD COLUMN specialVacationPaidOut INTEGER NOT NULL DEFAULT 0")
    }
}

val MIGRATION_20_21 = object : Migration(20, 21) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS year_closings (
                year INTEGER NOT NULL PRIMARY KEY,
                annualVacationDays INTEGER NOT NULL,
                carryOverVacationDays INTEGER NOT NULL,
                specialVacationDays INTEGER NOT NULL,
                specialVacationPaidOut INTEGER NOT NULL,
                startFlextimeMinutes INTEGER NOT NULL,
                startOvertimeMinutes INTEGER NOT NULL,
                endFlextimeMinutes INTEGER NOT NULL,
                endOvertimeMinutes INTEGER NOT NULL,
                usedVacationDays INTEGER NOT NULL,
                carryOverToNextYearManual INTEGER NOT NULL DEFAULT 0,
                closedAt INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())
    }
}

val ALL_MIGRATIONS = arrayOf(
    MIGRATION_1_2,
    MIGRATION_2_3,
    MIGRATION_3_4,
    MIGRATION_4_5,
    MIGRATION_5_6,
    MIGRATION_6_7,
    MIGRATION_7_8,
    MIGRATION_8_9,
    MIGRATION_9_10,
    MIGRATION_10_11,
    MIGRATION_11_12,
    MIGRATION_12_13,
    MIGRATION_13_14,
    MIGRATION_14_15,
    MIGRATION_15_16,
    MIGRATION_16_17,
    MIGRATION_17_18,
    MIGRATION_18_19,
    MIGRATION_19_20,
    MIGRATION_20_21
)
