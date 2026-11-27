package com.flex.di

import android.content.Context
import androidx.room.Room
import com.flex.calendar.CalendarSyncService
import com.flex.data.holidays.HolidayApiService
import com.flex.data.local.ALL_MIGRATIONS
import com.flex.data.local.FlexDatabase
import com.flex.data.local.GeofencePreferences
import com.flex.data.local.PausePreferences
import com.flex.data.local.dao.CalendarEventDao
import com.flex.data.local.dao.HolidayCacheDao
import com.flex.data.local.dao.QuotaRuleDao
import com.flex.data.local.dao.SettingsDao
import com.flex.data.local.dao.TimeBlockDao
import com.flex.data.local.dao.WorkDayDao
import com.flex.data.local.dao.WorkTimeRuleDao
import com.flex.data.local.dao.YearClosingDao
import com.flex.data.repository.HolidayRepositoryImpl
import com.flex.data.repository.SettingsRepositoryImpl
import com.flex.data.repository.WorkDayCalendarSyncCoordinator
import com.flex.data.repository.WorkDayRepositoryImpl
import com.flex.data.repository.YearClosingCascadeHelper
import com.flex.domain.events.DataChangeEventBus
import com.flex.domain.repository.AutoClockStateRepository
import com.flex.domain.repository.HolidayRepository
import com.flex.domain.repository.PauseStateRepository
import com.flex.domain.repository.SettingsRepository
import com.flex.domain.repository.WorkDayRepository
import com.flex.domain.usecase.CalculateFlextimeUseCase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.time.Clock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    /**
     * Single source of "now" for the whole app. Tests substitute a fixed clock so they do not
     * depend on the calendar day the suite runs on.
     */
    @Provides
    @Singleton
    fun provideClock(): Clock = Clock.systemDefaultZone()

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): FlexDatabase {
        return Room.databaseBuilder(
            context,
            FlexDatabase::class.java,
            "flex_database"
        ).addMigrations(*ALL_MIGRATIONS).build()
    }

    @Provides
    fun provideWorkDayDao(database: FlexDatabase): WorkDayDao = database.workDayDao()

    @Provides
    fun provideTimeBlockDao(database: FlexDatabase): TimeBlockDao = database.timeBlockDao()

    @Provides
    fun provideSettingsDao(database: FlexDatabase): SettingsDao = database.settingsDao()

    @Provides
    fun provideQuotaRuleDao(database: FlexDatabase): QuotaRuleDao = database.quotaRuleDao()

    @Provides
    fun provideWorkTimeRuleDao(database: FlexDatabase): WorkTimeRuleDao = database.workTimeRuleDao()

    @Provides
    fun provideCalendarEventDao(database: FlexDatabase): CalendarEventDao = database.calendarEventDao()

    @Provides
    fun provideHolidayCacheDao(database: FlexDatabase): HolidayCacheDao = database.holidayCacheDao()

    @Provides
    fun provideYearClosingDao(database: FlexDatabase): YearClosingDao = database.yearClosingDao()

    @Provides
    @Singleton
    fun provideWorkDayRepository(
        workDayDao: WorkDayDao,
        timeBlockDao: TimeBlockDao,
        calendarSyncService: CalendarSyncService,
        settingsRepository: SettingsRepository,
        calculateFlextime: CalculateFlextimeUseCase,
        database: FlexDatabase,
        calendarSyncCoordinator: WorkDayCalendarSyncCoordinator,
        yearClosingCascadeHelper: YearClosingCascadeHelper
    ): WorkDayRepository = WorkDayRepositoryImpl(
        workDayDao = workDayDao,
        timeBlockDao = timeBlockDao,
        calendarSyncService = calendarSyncService,
        settingsRepository = settingsRepository,
        calculateFlextime = calculateFlextime,
        database = database,
        calendarSyncCoordinator = calendarSyncCoordinator,
        yearClosingCascadeHelper = yearClosingCascadeHelper
    )

    @Provides
    @Singleton
    fun provideSettingsRepository(
        settingsDao: SettingsDao,
        quotaRuleDao: QuotaRuleDao,
        workTimeRuleDao: WorkTimeRuleDao,
        yearClosingDao: YearClosingDao,
        database: FlexDatabase,
        clock: Clock
    ): SettingsRepository = SettingsRepositoryImpl(settingsDao, quotaRuleDao, workTimeRuleDao, yearClosingDao, database, clock)

    @Provides
    @Singleton
    fun providePauseStateRepository(pausePreferences: PausePreferences): PauseStateRepository = pausePreferences

    @Provides
    @Singleton
    fun provideAutoClockStateRepository(geofencePreferences: GeofencePreferences): AutoClockStateRepository = geofencePreferences

    @Provides
    @Singleton
    fun provideDataChangeEventBus(): DataChangeEventBus = DataChangeEventBus()

    @Provides
    @Singleton
    fun provideHolidayApiService(): HolidayApiService = HolidayApiService()

    @Provides
    @Singleton
    @IoDispatcher
    fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO

    @Provides
    @Singleton
    fun provideHolidayRepository(
        apiService: HolidayApiService,
        holidayCacheDao: HolidayCacheDao
    ): HolidayRepository = HolidayRepositoryImpl(apiService, holidayCacheDao)
}
