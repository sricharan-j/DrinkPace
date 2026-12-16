package com.drinkpace.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.drinkpace.app.domain.DrinkLog
import com.drinkpace.app.domain.HydrationConfig
import com.drinkpace.app.domain.HydrationRepository
import com.drinkpace.app.domain.HydrationState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

private val Context.drinkPaceDataStore by preferencesDataStore(name = "drinkpace")

/** Preferences DataStore keeps settings and the append-only drink log transactional. */
class DataStoreHydrationRepository(context: Context) : HydrationRepository {
    private val store = context.applicationContext.drinkPaceDataStore

    private object Keys {
        val configured = booleanPreferencesKey("configured")
        val goal = intPreferencesKey("daily_goal_ml")
        val wake = stringPreferencesKey("wake_time")
        val bedtime = stringPreferencesKey("bedtime")
        val dorm = booleanPreferencesKey("dorm_mode")
        val normalInterval = intPreferencesKey("normal_interval_minutes")
        val dormInterval = intPreferencesKey("dorm_interval_minutes")
        val logs = stringPreferencesKey("drink_logs")
        val refreshedDay = stringPreferencesKey("refreshed_local_day")
    }

    override val state: Flow<HydrationState> = store.data.map { prefs ->
        HydrationState(
            configured = prefs[Keys.configured] ?: false,
            dailyGoalMl = prefs[Keys.goal] ?: HydrationConfig.DEFAULT_GOAL_ML,
            wakeTime = prefs[Keys.wake]?.let(::parseTime) ?: LocalTime.of(7, 0),
            bedtime = prefs[Keys.bedtime]?.let(::parseTime) ?: LocalTime.of(22, 0),
            dormMode = prefs[Keys.dorm] ?: false,
            normalIntervalMinutes = prefs[Keys.normalInterval] ?: HydrationConfig.DEFAULT_NORMAL_INTERVAL_MINUTES,
            dormIntervalMinutes = prefs[Keys.dormInterval] ?: HydrationConfig.DEFAULT_DORM_INTERVAL_MINUTES,
            logs = decodeLogs(prefs[Keys.logs].orEmpty())
        )
    }

    override suspend fun saveSetup(goalMl: Int, wake: LocalTime, bedtime: LocalTime) {
        store.edit { prefs ->
            prefs[Keys.configured] = true
            prefs[Keys.goal] = goalMl.coerceIn(HydrationConfig.MIN_GOAL_ML, HydrationConfig.MAX_GOAL_ML)
            prefs[Keys.wake] = wake.toString()
            prefs[Keys.bedtime] = bedtime.toString()
        }
    }

    override suspend fun setGoal(goalMl: Int) {
        store.edit { it[Keys.goal] = goalMl.coerceIn(HydrationConfig.MIN_GOAL_ML, HydrationConfig.MAX_GOAL_ML) }
    }

    override suspend fun setWakeHours(wake: LocalTime, bedtime: LocalTime) {
        require(bedtime > wake) { "Bedtime must be later than wake-up." }
        store.edit {
            it[Keys.wake] = wake.toString()
            it[Keys.bedtime] = bedtime.toString()
        }
    }

    override suspend fun setDormMode(enabled: Boolean) {
        store.edit { it[Keys.dorm] = enabled }
    }

    override suspend fun setIntervals(normalMinutes: Int, dormMinutes: Int) {
        store.edit {
            it[Keys.normalInterval] = normalMinutes.coerceIn(
                HydrationConfig.MIN_NORMAL_INTERVAL_MINUTES,
                HydrationConfig.MAX_NORMAL_INTERVAL_MINUTES
            )
            it[Keys.dormInterval] = dormMinutes.coerceIn(
                HydrationConfig.MIN_DORM_INTERVAL_MINUTES,
                HydrationConfig.MAX_DORM_INTERVAL_MINUTES
            )
        }
    }

    override suspend fun addWater(amountMl: Int) {
        require(amountMl in 1..2_000)
        store.edit { prefs ->
            val cutoff = Instant.now().minusSeconds(HydrationConfig.RETAIN_LOG_DAYS * 86_400).toEpochMilli()
            val logs = decodeLogs(prefs[Keys.logs].orEmpty()).filter { it.loggedAtMillis >= cutoff }.toMutableList()
            logs += DrinkLog(UUID.randomUUID().toString(), amountMl, System.currentTimeMillis())
            prefs[Keys.logs] = encodeLogs(logs)
        }
    }

    override suspend fun undoWater(amountMl: Int) {
        if (amountMl <= 0) return
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        store.edit { prefs ->
            val logs = decodeLogs(prefs[Keys.logs].orEmpty()).toMutableList()
            val index = logs.indexOfLast {
                Instant.ofEpochMilli(it.loggedAtMillis).atZone(zone).toLocalDate() == today
            }
            if (index >= 0) {
                val latest = logs[index]
                val remainder = latest.amountMl - amountMl
                if (remainder > 0) logs[index] = latest.copy(amountMl = remainder) else logs.removeAt(index)
                prefs[Keys.logs] = encodeLogs(logs)
            }
        }
    }

    /** Writes a day marker so collectors recompute today's totals at midnight. */
    override suspend fun refreshDayBoundary() {
        val day = LocalDate.now().toString()
        store.edit { prefs -> if (prefs[Keys.refreshedDay] != day) prefs[Keys.refreshedDay] = day }
    }

    private fun parseTime(value: String): LocalTime = runCatching { LocalTime.parse(value) }.getOrDefault(LocalTime.of(7, 0))

    private fun decodeLogs(raw: String): List<DrinkLog> = runCatching {
        val array = JSONArray(raw)
        (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val amount = item.optInt("amount", 0)
            val timestamp = item.optLong("at", 0L)
            if (amount > 0 && timestamp > 0L) DrinkLog(item.optString("id"), amount, timestamp) else null
        }
    }.getOrDefault(emptyList())

    private fun encodeLogs(logs: List<DrinkLog>): String = JSONArray().apply {
        logs.forEach { log -> put(JSONObject().put("id", log.id).put("amount", log.amountMl).put("at", log.loggedAtMillis)) }
    }.toString()
}
