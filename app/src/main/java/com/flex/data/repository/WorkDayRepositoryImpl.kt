package com.flex.data.repository

import androidx.room.withTransaction
import com.flex.calendar.CalendarSyncService
import com.flex.data.local.FlexDatabase
import com.flex.data.local.dao.TimeBlockDao
import com.flex.data.local.dao.WorkDayDao
import com.flex.data.local.entity.TimeBlockEntity
import com.flex.data.local.entity.WorkDayEntity
import com.flex.domain.model.DayType
import com.flex.domain.model.PublicHolidays
import com.flex.domain.model.TimeBlock
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkLocation
import com.flex.domain.repository.SettingsRepository
import com.flex.domain.repository.WorkDayRepository
import com.flex.domain.usecase.CalculateDayWorkTimeUseCase
import com.flex.domain.usecase.CalculateFlextimeUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WorkDayRepositoryImpl @Inject constructor(
    private val workDayDao: WorkDayDao,
    private val timeBlockDao: TimeBlockDao,
    private val calendarSyncService: CalendarSyncService,
    private val settingsRepository: SettingsRepository,
    private val calculateFlextime: CalculateFlextimeUseCase = CalculateFlextimeUseCase(CalculateDayWorkTimeUseCase()),
    private val database: FlexDatabase? = null,
    private val calendarSyncCoordinator: WorkDayCalendarSyncCoordinator = WorkDayCalendarSyncCoordinator(
        workDayDao = workDayDao,
        timeBlockDao = timeBlockDao,
        calendarSyncService = calendarSyncService,
        settingsRepository = settingsRepository
    ),
    private val yearClosingCascadeHelper: YearClosingCascadeHelper = YearClosingCascadeHelper(
        workDayDao = workDayDao,
        timeBlockDao = timeBlockDao,
        settingsRepository = settingsRepository,
        calculateFlextime = calculateFlextime
    )
) : WorkDayRepository {

    private suspend inline fun <T> runInTransaction(crossinline block: suspend () -> T): T {
        val db = database
        return if (db != null) db.withTransaction { block() } else block()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeWorkDaysWithBlocks(
        entitiesFlow: Flow<List<WorkDayEntity>>
    ): Flow<List<WorkDay>> {
        return entitiesFlow.flatMapLatest { entities ->
            if (entities.isEmpty()) return@flatMapLatest flowOf(emptyList())
            val idList = entities.map { it.id }
            val blocksFlow: Flow<List<TimeBlockEntity>> = if (idList.size <= 500) {
                timeBlockDao.getTimeBlocksForDaysFlow(idList)
            } else {
                val chunkFlows = idList.chunked(500).map { chunk ->
                    timeBlockDao.getTimeBlocksForDaysFlow(chunk)
                }
                combine(chunkFlows) { arrays ->
                    arrays.flatMap { it }
                }
            }
            blocksFlow.map { blocks ->
                val blocksByDayId = blocks.groupBy { it.workDayId }
                entities.map { entity ->
                    entity.toDomain().copy(
                        timeBlocks = blocksByDayId[entity.id]?.map { it.toDomain() } ?: emptyList()
                    )
                }
            }
        }
    }

    override fun getWorkDaysForMonth(yearMonth: YearMonth): Flow<List<WorkDay>> {
        val start = yearMonth.atDay(1).toString()
        val end = yearMonth.atEndOfMonth().toString()
        return observeWorkDaysWithBlocks(workDayDao.getWorkDaysBetween(start, end))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun getWorkDay(date: LocalDate): Flow<WorkDay?> {
        return workDayDao.getWorkDayByDate(date.toString()).flatMapLatest { entity ->
            if (entity == null) return@flatMapLatest flowOf(null)
            timeBlockDao.getTimeBlocksForDay(entity.id).map { blocks ->
                entity.toDomain().copy(timeBlocks = blocks.map { it.toDomain() })
            }
        }
    }

    override suspend fun saveWorkDay(workDay: WorkDay): Long {
        if (PublicHolidays.isHoliday(workDay.date)) return -1L
        val entity = workDay.toEntity()
        val savedId = runInTransaction {
            val id = if (entity.id == 0L) {
                workDayDao.insert(entity)
            } else {
                workDayDao.update(entity)
                entity.id
            }
            yearClosingCascadeHelper.cascadeIfNeeded(workDay.date.year)
            id
        }
        calendarSyncCoordinator.syncAfterSaveWorkDay(workDay.copy(id = savedId))
        return savedId
    }

    override suspend fun deleteWorkDay(workDay: WorkDay) {
        calendarSyncCoordinator.deleteAndSyncWorkDay(workDay) {
            runInTransaction {
                workDayDao.delete(workDay.toEntity())
                yearClosingCascadeHelper.cascadeIfNeeded(workDay.date.year)
            }
        }
    }

    override suspend fun saveTimeBlock(timeBlock: TimeBlock): Long {
        if (timeBlock.workDayId <= 0L) return -1L
        val (savedId, workDayEntity) = runInTransaction {
            val parent = workDayDao.getWorkDayById(timeBlock.workDayId)
            if (parent != null && PublicHolidays.isHoliday(LocalDate.parse(parent.date))) {
                return@runInTransaction -1L to null
            }
            val id = timeBlockDao.insert(timeBlock.toEntity())
            parent?.let { yearClosingCascadeHelper.cascadeIfNeeded(LocalDate.parse(it.date).year) }
            id to parent
        }
        if (savedId != -1L && workDayEntity != null) {
            calendarSyncCoordinator.syncAfterTimeBlockChange(timeBlock.workDayId)
        }
        return savedId
    }

    override suspend fun deleteTimeBlock(timeBlock: TimeBlock) {
        val workDayEntity = runInTransaction {
            val parent = workDayDao.getWorkDayById(timeBlock.workDayId)
            timeBlockDao.delete(timeBlock.toEntity())
            parent?.let { yearClosingCascadeHelper.cascadeIfNeeded(LocalDate.parse(it.date).year) }
            parent
        }
        if (workDayEntity != null) {
            calendarSyncCoordinator.syncAfterTimeBlockChange(timeBlock.workDayId)
        }
    }

    override fun getTimeBlocksForDay(workDayId: Long): Flow<List<TimeBlock>> {
        return timeBlockDao.getTimeBlocksForDay(workDayId).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override fun getWorkDaysForYear(year: Int): Flow<List<WorkDay>> {
        val start = LocalDate.of(year, 1, 1).toString()
        val end = LocalDate.of(year, 12, 31).toString()
        return observeWorkDaysWithBlocks(workDayDao.getWorkDaysBetween(start, end))
    }

    override fun getWorkDaysInRange(start: LocalDate, end: LocalDate): Flow<List<WorkDay>> {
        return observeWorkDaysWithBlocks(workDayDao.getWorkDaysBetween(start.toString(), end.toString()))
    }

    override suspend fun getTimeBlockById(id: Long): TimeBlock? {
        return timeBlockDao.getTimeBlockById(id)?.toDomain()
    }

    override suspend fun confirmPlannedDays(yearMonth: YearMonth) {
        runInTransaction {
            val start = yearMonth.atDay(1).toString()
            val end = yearMonth.atEndOfMonth().toString()
            val idsToConfirm = workDayDao.getWorkDaysBetweenSync(start, end)
                .filter { it.isPlanned && !PublicHolidays.isHoliday(LocalDate.parse(it.date)) }
                .map { it.id }
            if (idsToConfirm.isNotEmpty()) {
                idsToConfirm.chunked(SQLITE_IN_CLAUSE_CHUNK_SIZE).forEach { chunk ->
                    workDayDao.confirmPlannedDaysByIds(chunk)
                }
                yearClosingCascadeHelper.cascadeIfNeeded(yearMonth.year)
            }
        }
    }

    override suspend fun confirmPlannedDaysUpTo(date: LocalDate): Int {
        return runInTransaction {
            val confirmable = workDayDao.getPlannedWorkDaysUpTo(date.toString())
                .filter { !PublicHolidays.isHoliday(LocalDate.parse(it.date)) }
            if (confirmable.isEmpty()) return@runInTransaction 0
            val count = confirmable.map { it.id }
                .chunked(SQLITE_IN_CLAUSE_CHUNK_SIZE)
                .sumOf { chunk -> workDayDao.confirmPlannedDaysByIds(chunk) }
            if (count > 0) {
                val earliestYear = confirmable.minOf { LocalDate.parse(it.date) }.year
                yearClosingCascadeHelper.cascadeIfNeeded(earliestYear)
            }
            count
        }
    }

    private fun WorkDayEntity.toDomain() = WorkDay(
        id = id,
        date = LocalDate.parse(date),
        location = WorkLocation.valueOf(location),
        dayType = DayType.valueOf(dayType),
        isPlanned = isPlanned,
        note = note
    )

    private fun WorkDay.toEntity() = WorkDayEntity(
        id = id,
        date = date.toString(),
        location = location.name,
        dayType = dayType.name,
        isPlanned = isPlanned,
        note = note
    )

    private fun TimeBlockEntity.toDomain() = TimeBlock(
        id = id,
        workDayId = workDayId,
        startTime = LocalTime.parse(startTime),
        endTime = endTime?.let { LocalTime.parse(it) },
        isDuration = isDuration,
        location = WorkLocation.valueOf(location)
    )

    private fun TimeBlock.toEntity() = TimeBlockEntity(
        id = id,
        workDayId = workDayId,
        startTime = startTime.toString(),
        endTime = endTime?.toString(),
        isDuration = isDuration,
        location = location.name
    )

    companion object {
        private const val SQLITE_IN_CLAUSE_CHUNK_SIZE = 500
    }
}
