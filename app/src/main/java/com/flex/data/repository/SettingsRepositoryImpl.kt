package com.flex.data.repository

import androidx.room.withTransaction
import com.flex.data.local.FlexDatabase
import com.flex.data.local.dao.QuotaRuleDao
import com.flex.data.local.dao.SettingsDao
import com.flex.data.local.dao.WorkTimeRuleDao
import com.flex.data.local.dao.YearClosingDao
import com.flex.data.local.entity.QuotaRuleEntity
import com.flex.data.local.entity.SettingsEntity
import com.flex.data.local.entity.WorkTimeRuleEntity
import com.flex.data.local.entity.YearClosingEntity
import com.flex.domain.model.FederalState
import com.flex.domain.model.DEFAULT_WORK_DAYS
import com.flex.domain.model.QuotaRule
import com.flex.domain.model.Settings
import com.flex.domain.model.WorkTimeRule
import com.flex.domain.model.YearClosing
import com.flex.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import java.time.Year
import java.time.YearMonth
import javax.inject.Singleton

@Singleton
class SettingsRepositoryImpl(
    private val settingsDao: SettingsDao,
    private val quotaRuleDao: QuotaRuleDao,
    private val workTimeRuleDao: WorkTimeRuleDao,
    private val yearClosingDao: YearClosingDao? = null,
    private val database: FlexDatabase? = null,
    private val clock: Clock
) : SettingsRepository {

    override fun getSettings(): Flow<Settings> {
        return settingsDao.getSettings().map { entity ->
            entity?.toDomain() ?: Settings(settingsYear = Year.now(clock).value)
        }
    }

    override suspend fun getSettingsSync(): Settings? {
        return settingsDao.getSettingsSync()?.toDomain()
    }

    override suspend fun saveSettings(settings: Settings) {
        settingsDao.insert(settings.toEntity())
    }

    override fun getQuotaRules(): Flow<List<QuotaRule>> {
        return quotaRuleDao.getAllRules().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override suspend fun saveQuotaRule(rule: QuotaRule): Long {
        return quotaRuleDao.insert(rule.toEntity())
    }

    override suspend fun deleteQuotaRule(rule: QuotaRule) {
        quotaRuleDao.delete(rule.toEntity())
    }

    override fun getQuotaRuleForMonth(yearMonth: YearMonth, rules: List<QuotaRule>): QuotaRule? {
        return rules
            .filter { it.validFrom <= yearMonth }
            .maxByOrNull { it.validFrom }
    }

    override fun getWorkTimeRules(): Flow<List<WorkTimeRule>> {
        return workTimeRuleDao.getAllRules().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override suspend fun getWorkTimeRulesSync(): List<WorkTimeRule> {
        return workTimeRuleDao.getAllRulesSync().map { it.toDomain() }
    }

    override suspend fun saveWorkTimeRule(rule: WorkTimeRule): Long {
        return workTimeRuleDao.insert(rule.toEntity())
    }

    override suspend fun deleteWorkTimeRule(rule: WorkTimeRule) {
        workTimeRuleDao.delete(rule.toEntity())
    }

    override fun getWorkTimeRuleForDate(date: LocalDate, rules: List<WorkTimeRule>): WorkTimeRule? {
        val ym = java.time.YearMonth.from(date)
        return rules
            .filter { !it.validFrom.isAfter(ym) }
            .maxByOrNull { it.validFrom }
    }

    override fun getYearClosings(): Flow<List<YearClosing>> {
        val dao = yearClosingDao ?: return flowOf(emptyList())
        return dao.getAllClosings().map { entities -> entities.map { it.toDomain() } }
    }

    override suspend fun getYearClosingsSync(): List<YearClosing> {
        val dao = yearClosingDao ?: return emptyList()
        return dao.getAllClosingsSync().map { it.toDomain() }
    }

    override fun getYearClosing(year: Int): Flow<YearClosing?> {
        val dao = yearClosingDao ?: return flowOf(null)
        return dao.getClosingForYear(year).map { it?.toDomain() }
    }

    override suspend fun saveYearClosing(closing: YearClosing) {
        yearClosingDao?.insert(closing.toEntity())
    }

    override suspend fun applyYearClosing(closing: YearClosing, newSettings: Settings) {
        if (database != null) {
            database.withTransaction {
                yearClosingDao?.insert(closing.toEntity())
                settingsDao.insert(newSettings.toEntity())
            }
        } else {
            yearClosingDao?.insert(closing.toEntity())
            settingsDao.insert(newSettings.toEntity())
        }
    }

    private fun SettingsEntity.toDomain() = Settings(
        id = id,
        dailyWorkMinutes = dailyWorkMinutes,
        monthlyWorkMinutes = monthlyWorkMinutes,
        officeQuotaPercent = officeQuotaPercent,
        officeQuotaMinDays = officeQuotaMinDays,
        initialFlextimeMinutes = initialFlextimeMinutes,
        initialOvertimeMinutes = initialOvertimeMinutes,
        annualVacationDays = annualVacationDays,
        carryOverVacationDays = carryOverVacationDays,
        specialVacationDays = specialVacationDays,
        specialVacationPaidOut = specialVacationPaidOut,
        settingsYear = settingsYear,
        geofenceEnabled = geofenceEnabled,
        geofenceLat = geofenceLat,
        geofenceLon = geofenceLon,
        geofenceRadiusMeters = geofenceRadiusMeters,
        geofenceAddress = geofenceAddress,
        wifiAutoStampEnabled = wifiAutoStampEnabled,
        wifiSsid = wifiSsid,
        breakWarningEnabled = breakWarningEnabled,
        workTimerNotificationEnabled = workTimerNotificationEnabled,
        calendarSyncEnabled = calendarSyncEnabled,
        calendarId = calendarId,
        calendarSyncTypes = calendarSyncTypes,
        calendarSyncOffice = calendarSyncOffice,
        calendarSyncHomeOffice = calendarSyncHomeOffice,
        calendarEventPrefix = calendarEventPrefix,
        calendarEventNoAlarm = calendarEventNoAlarm,
        federalState = FederalState.entries.find { it.code == federalState } ?: FederalState.HAMBURG,
        defaultStartTime = runCatching { LocalTime.parse(defaultStartTime) }.getOrDefault(LocalTime.of(8, 0))
    )

    private fun Settings.toEntity() = SettingsEntity(
        id = id,
        dailyWorkMinutes = dailyWorkMinutes,
        monthlyWorkMinutes = monthlyWorkMinutes,
        officeQuotaPercent = officeQuotaPercent,
        officeQuotaMinDays = officeQuotaMinDays,
        initialFlextimeMinutes = initialFlextimeMinutes,
        initialOvertimeMinutes = initialOvertimeMinutes,
        annualVacationDays = annualVacationDays,
        carryOverVacationDays = carryOverVacationDays,
        specialVacationDays = specialVacationDays,
        specialVacationPaidOut = specialVacationPaidOut,
        settingsYear = settingsYear,
        geofenceEnabled = geofenceEnabled,
        geofenceLat = geofenceLat,
        geofenceLon = geofenceLon,
        geofenceRadiusMeters = geofenceRadiusMeters,
        geofenceAddress = geofenceAddress,
        wifiAutoStampEnabled = wifiAutoStampEnabled,
        wifiSsid = wifiSsid,
        breakWarningEnabled = breakWarningEnabled,
        workTimerNotificationEnabled = workTimerNotificationEnabled,
        calendarSyncEnabled = calendarSyncEnabled,
        calendarId = calendarId,
        calendarSyncTypes = calendarSyncTypes,
        calendarSyncOffice = calendarSyncOffice,
        calendarSyncHomeOffice = calendarSyncHomeOffice,
        calendarEventPrefix = calendarEventPrefix,
        calendarEventNoAlarm = calendarEventNoAlarm,
        federalState = federalState.code,
        defaultStartTime = defaultStartTime.toString()
    )

    private fun QuotaRuleEntity.toDomain() = QuotaRule(
        id = id,
        validFrom = YearMonth.parse(validFrom),
        officeQuotaPercent = officeQuotaPercent,
        officeQuotaMinDays = officeQuotaMinDays
    )

    private fun QuotaRule.toEntity() = QuotaRuleEntity(
        id = id,
        validFrom = validFrom.toString(),
        officeQuotaPercent = officeQuotaPercent,
        officeQuotaMinDays = officeQuotaMinDays
    )

    private fun WorkTimeRuleEntity.toDomain(): WorkTimeRule {
        val ym = try {
            java.time.YearMonth.parse(validFrom)
        } catch (_: Exception) {
            java.time.YearMonth.from(java.time.LocalDate.parse(validFrom))
        }
        val parsedDays = workDays
            .split(",")
            .mapNotNull { runCatching { java.time.DayOfWeek.valueOf(it.trim()) }.getOrNull() }
            .toSet()
            .ifEmpty { DEFAULT_WORK_DAYS }
        return WorkTimeRule(
            id = id,
            validFrom = ym,
            dailyWorkMinutes = dailyWorkMinutes,
            monthlyWorkMinutes = monthlyWorkMinutes,
            workDays = parsedDays
        )
    }

    private fun WorkTimeRule.toEntity() = WorkTimeRuleEntity(
        id = id,
        validFrom = validFrom.toString(),
        dailyWorkMinutes = dailyWorkMinutes,
        monthlyWorkMinutes = monthlyWorkMinutes,
        workDays = workDays.joinToString(",") { it.name }
    )

    private fun YearClosingEntity.toDomain() = YearClosing(
        year = year,
        annualVacationDays = annualVacationDays,
        carryOverVacationDays = carryOverVacationDays,
        specialVacationDays = specialVacationDays,
        specialVacationPaidOut = specialVacationPaidOut,
        startFlextimeMinutes = startFlextimeMinutes,
        startOvertimeMinutes = startOvertimeMinutes,
        endFlextimeMinutes = endFlextimeMinutes,
        endOvertimeMinutes = endOvertimeMinutes,
        usedVacationDays = usedVacationDays,
        carryOverToNextYearManual = carryOverToNextYearManual,
        closedAt = closedAt
    )

    private fun YearClosing.toEntity() = YearClosingEntity(
        year = year,
        annualVacationDays = annualVacationDays,
        carryOverVacationDays = carryOverVacationDays,
        specialVacationDays = specialVacationDays,
        specialVacationPaidOut = specialVacationPaidOut,
        startFlextimeMinutes = startFlextimeMinutes,
        startOvertimeMinutes = startOvertimeMinutes,
        endFlextimeMinutes = endFlextimeMinutes,
        endOvertimeMinutes = endOvertimeMinutes,
        usedVacationDays = usedVacationDays,
        carryOverToNextYearManual = carryOverToNextYearManual,
        closedAt = closedAt
    )
}
