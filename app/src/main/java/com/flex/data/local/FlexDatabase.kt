package com.flex.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.flex.data.local.dao.CalendarEventDao
import com.flex.data.local.dao.HolidayCacheDao
import com.flex.data.local.dao.QuotaRuleDao
import com.flex.data.local.dao.SettingsDao
import com.flex.data.local.dao.TimeBlockDao
import com.flex.data.local.dao.WorkDayDao
import com.flex.data.local.dao.WorkTimeRuleDao
import com.flex.data.local.dao.YearClosingDao
import com.flex.data.local.entity.CalendarEventEntity
import com.flex.data.local.entity.HolidayCacheEntity
import com.flex.data.local.entity.QuotaRuleEntity
import com.flex.data.local.entity.SettingsEntity
import com.flex.data.local.entity.TimeBlockEntity
import com.flex.data.local.entity.WorkDayEntity
import com.flex.data.local.entity.WorkTimeRuleEntity
import com.flex.data.local.entity.YearClosingEntity

@Database(
    entities = [
        WorkDayEntity::class,
        TimeBlockEntity::class,
        SettingsEntity::class,
        QuotaRuleEntity::class,
        CalendarEventEntity::class,
        HolidayCacheEntity::class,
        WorkTimeRuleEntity::class,
        YearClosingEntity::class
    ],
    version = 21,
    exportSchema = false
)
abstract class FlexDatabase : RoomDatabase() {
    abstract fun workDayDao(): WorkDayDao
    abstract fun timeBlockDao(): TimeBlockDao
    abstract fun settingsDao(): SettingsDao
    abstract fun quotaRuleDao(): QuotaRuleDao
    abstract fun calendarEventDao(): CalendarEventDao
    abstract fun holidayCacheDao(): HolidayCacheDao
    abstract fun workTimeRuleDao(): WorkTimeRuleDao
    abstract fun yearClosingDao(): YearClosingDao
}
