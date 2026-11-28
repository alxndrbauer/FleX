package com.flex.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.flex.data.local.entity.WorkDayEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkDayDao {

    @Query("SELECT * FROM work_days WHERE date BETWEEN :startDate AND :endDate ORDER BY date")
    fun getWorkDaysBetween(startDate: String, endDate: String): Flow<List<WorkDayEntity>>

    @Query("SELECT * FROM work_days WHERE date BETWEEN :startDate AND :endDate ORDER BY date")
    suspend fun getWorkDaysBetweenSync(startDate: String, endDate: String): List<WorkDayEntity>

    @Query("SELECT * FROM work_days WHERE date = :date LIMIT 1")
    fun getWorkDayByDate(date: String): Flow<WorkDayEntity?>

    @Query("SELECT * FROM work_days WHERE id = :id LIMIT 1")
    suspend fun getWorkDayById(id: Long): WorkDayEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(workDay: WorkDayEntity): Long

    @Update
    suspend fun update(workDay: WorkDayEntity)

    @Delete
    suspend fun delete(workDay: WorkDayEntity)

    @Query("UPDATE work_days SET isPlanned = 0 WHERE date >= :startDate AND date <= :endDate AND isPlanned = 1")
    suspend fun confirmPlannedDays(startDate: String, endDate: String)

    @Query("UPDATE work_days SET isPlanned = 0 WHERE date <= :date AND isPlanned = 1")
    suspend fun confirmPlannedDaysUpTo(date: String): Int

    @Query("SELECT * FROM work_days WHERE date <= :date AND isPlanned = 1 ORDER BY date")
    suspend fun getPlannedWorkDaysUpTo(date: String): List<WorkDayEntity>

    @Query("UPDATE work_days SET isPlanned = 0 WHERE id IN (:ids) AND isPlanned = 1")
    suspend fun confirmPlannedDaysByIds(ids: List<Long>): Int

    @Query("SELECT * FROM work_days WHERE dayType = :dayType ORDER BY date")
    suspend fun getWorkDaysByType(dayType: String): List<WorkDayEntity>

    @Query("SELECT * FROM work_days ORDER BY date")
    suspend fun getAllWorkDays(): List<WorkDayEntity>

    @Query("DELETE FROM work_days")
    suspend fun deleteAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(workDays: List<WorkDayEntity>)
}
