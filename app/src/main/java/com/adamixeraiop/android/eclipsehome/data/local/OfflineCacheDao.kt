package com.adamixeraiop.android.eclipsehome.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface OfflineCacheDao {

    @Query("SELECT * FROM cache_meta WHERE userId = :userId LIMIT 1")
    fun observeCacheMeta(userId: String): Flow<CacheMetaEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCacheMeta(meta: CacheMetaEntity)

    @Query("SELECT COUNT(*) FROM cached_devices WHERE userId = :userId")
    suspend fun countDevices(userId: String): Int

    @Query("SELECT * FROM cached_devices WHERE userId = :userId ORDER BY room ASC, name ASC")
    fun observeDevices(userId: String): Flow<List<CachedDeviceEntity>>

    @Query("SELECT * FROM cached_devices WHERE id = :deviceId AND userId = :userId LIMIT 1")
    suspend fun getDeviceById(deviceId: String, userId: String): CachedDeviceEntity?

    @Query("DELETE FROM cached_devices WHERE userId = :userId")
    suspend fun clearDevices(userId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDevices(items: List<CachedDeviceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDevice(item: CachedDeviceEntity)

    @Query("DELETE FROM cached_devices WHERE id = :deviceId AND userId = :userId")
    suspend fun deleteDeviceById(deviceId: String, userId: String)

    @Transaction
    suspend fun replaceDevices(userId: String, items: List<CachedDeviceEntity>) {
        clearDevices(userId)
        if (items.isNotEmpty()) insertDevices(items)
    }

    @Query("SELECT * FROM cached_sensors WHERE userId = :userId ORDER BY room ASC, name ASC")
    fun observeSensors(userId: String): Flow<List<CachedSensorEntity>>

    @Query("SELECT * FROM cached_sensors WHERE id = :sensorId AND userId = :userId LIMIT 1")
    suspend fun getSensorById(sensorId: String, userId: String): CachedSensorEntity?

    @Query("DELETE FROM cached_sensors WHERE userId = :userId")
    suspend fun clearSensors(userId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSensors(items: List<CachedSensorEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSensor(item: CachedSensorEntity)

    @Transaction
    suspend fun replaceSensors(userId: String, items: List<CachedSensorEntity>) {
        clearSensors(userId)
        if (items.isNotEmpty()) insertSensors(items)
    }

    @Query("SELECT * FROM cached_routines WHERE userId = :userId ORDER BY pinned DESC, name ASC")
    fun observeRoutines(userId: String): Flow<List<CachedRoutineEntity>>

    @Query("DELETE FROM cached_routines WHERE userId = :userId")
    suspend fun clearRoutines(userId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutines(items: List<CachedRoutineEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRoutine(item: CachedRoutineEntity)

    @Query("DELETE FROM cached_routines WHERE id = :routineId AND userId = :userId")
    suspend fun deleteRoutineById(routineId: String, userId: String)

    @Transaction
    suspend fun replaceRoutines(userId: String, items: List<CachedRoutineEntity>) {
        clearRoutines(userId)
        if (items.isNotEmpty()) insertRoutines(items)
    }

    @Query("SELECT * FROM cached_rules WHERE userId = :userId ORDER BY name ASC")
    fun observeRules(userId: String): Flow<List<CachedRuleEntity>>

    @Query("SELECT * FROM cached_rules WHERE id = :ruleId AND userId = :userId LIMIT 1")
    suspend fun getRuleById(ruleId: String, userId: String): CachedRuleEntity?

    @Query("DELETE FROM cached_rules WHERE userId = :userId")
    suspend fun clearRules(userId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRules(items: List<CachedRuleEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(item: CachedRuleEntity)

    @Transaction
    suspend fun replaceRules(userId: String, items: List<CachedRuleEntity>) {
        clearRules(userId)
        if (items.isNotEmpty()) insertRules(items)
    }

    @Query("SELECT * FROM cached_admins WHERE userId = :userId ORDER BY displayName ASC")
    fun observeAdmins(userId: String): Flow<List<CachedAdminEntity>>

    @Query("SELECT * FROM cached_admins WHERE userId = :userId")
    suspend fun getAdminsOnce(userId: String): List<CachedAdminEntity>

    @Query("DELETE FROM cached_admins WHERE userId = :userId")
    suspend fun clearAdmins(userId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAdmins(items: List<CachedAdminEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAdmin(item: CachedAdminEntity)

    @Query("DELETE FROM cached_admins WHERE id = :adminId AND userId = :userId")
    suspend fun deleteAdminById(adminId: String, userId: String)

    @Transaction
    suspend fun replaceAdmins(userId: String, items: List<CachedAdminEntity>) {
        clearAdmins(userId)
        if (items.isNotEmpty()) insertAdmins(items)
    }

    @Query("SELECT * FROM cached_alerts WHERE userId = :userId ORDER BY cachedAtMillis DESC")
    fun observeAlerts(userId: String): Flow<List<CachedAlertEntity>>

    @Query("SELECT * FROM cached_alerts WHERE id = :alertId AND userId = :userId LIMIT 1")
    suspend fun getAlertById(alertId: String, userId: String): CachedAlertEntity?

    @Query("DELETE FROM cached_alerts WHERE userId = :userId")
    suspend fun clearAlerts(userId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlerts(items: List<CachedAlertEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlert(item: CachedAlertEntity)

    @Transaction
    suspend fun replaceAlerts(userId: String, items: List<CachedAlertEntity>) {
        clearAlerts(userId)
        if (items.isNotEmpty()) insertAlerts(items)
    }

    @Query("SELECT * FROM cached_ai_threads WHERE userId = :userId ORDER BY updatedAtMillis DESC")
    fun observeAiThreads(userId: String): Flow<List<CachedAiThreadEntity>>

    @Query("SELECT * FROM cached_ai_threads WHERE userId = :userId ORDER BY updatedAtMillis DESC")
    suspend fun getAiThreadsOnce(userId: String): List<CachedAiThreadEntity>

    @Query("SELECT * FROM cached_ai_threads WHERE id = :threadId AND userId = :userId LIMIT 1")
    suspend fun getAiThreadById(threadId: String, userId: String): CachedAiThreadEntity?

    @Query("SELECT * FROM cached_ai_threads WHERE userId = :userId ORDER BY updatedAtMillis DESC LIMIT 1")
    suspend fun getLatestAiThread(userId: String): CachedAiThreadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAiThread(item: CachedAiThreadEntity)

    @Query("UPDATE cached_ai_threads SET title = :title, updatedAtMillis = :updatedAtMillis WHERE id = :threadId AND userId = :userId")
    suspend fun renameAiThread(threadId: String, userId: String, title: String, updatedAtMillis: Long)

    @Query("DELETE FROM cached_ai_threads WHERE id = :threadId AND userId = :userId")
    suspend fun deleteAiThread(threadId: String, userId: String)

    @Query("DELETE FROM cached_ai_threads WHERE userId = :userId AND id NOT IN (SELECT id FROM cached_ai_threads WHERE userId = :userId ORDER BY updatedAtMillis DESC LIMIT :keepCount)")
    suspend fun trimAiThreads(userId: String, keepCount: Int)

    @Query("SELECT * FROM cached_activity_logs WHERE userId = :userId ORDER BY createdAtMillis DESC LIMIT 100")
    fun observeActivityLogs(userId: String): Flow<List<CachedActivityLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertActivityLog(item: CachedActivityLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivityLogs(items: List<CachedActivityLogEntity>)

    @Query("DELETE FROM cached_activity_logs WHERE userId = :userId AND id NOT IN (SELECT id FROM cached_activity_logs WHERE userId = :userId ORDER BY createdAtMillis DESC LIMIT :keepCount)")
    suspend fun trimActivityLogs(userId: String, keepCount: Int)
}
