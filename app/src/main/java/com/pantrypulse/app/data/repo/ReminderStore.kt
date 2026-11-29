package com.pantrypulse.app.data.repo

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pantrypulse.app.notifications.MedicineReminders
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.reminderStore: DataStore<Preferences> by preferencesDataStore(name = "pantrypulse_reminders")

/** A medicine to take at one or more times every day. [minutes] are minutes after midnight. */
data class MedicineReminder(val id: String, val name: String, val minutes: List<Int>)

/** Stores medicine reminders on the phone and keeps the matching alarms in step with them. */
class ReminderStore(private val context: Context) {
    private val key = stringPreferencesKey("reminders")

    val all: Flow<List<MedicineReminder>> = context.reminderStore.data.map { decode(it[key]) }

    suspend fun current(): List<MedicineReminder> = all.first()

    /** Adds a daily time for [name], creating the reminder if this medicine has none yet. */
    suspend fun addTime(name: String, minuteOfDay: Int) = mutate { list ->
        val clean = name.trim()
        val existing = list.firstOrNull { it.name.equals(clean, ignoreCase = true) }
        if (existing == null) list + MedicineReminder(UUID.randomUUID().toString(), clean, listOf(minuteOfDay))
        else list.map { if (it.id == existing.id) it.copy(minutes = (it.minutes + minuteOfDay).distinct().sorted()) else it }
    }

    suspend fun removeTime(id: String, minuteOfDay: Int) = mutate { list ->
        list.mapNotNull { r ->
            if (r.id != id) r else r.copy(minutes = r.minutes - minuteOfDay).takeIf { it.minutes.isNotEmpty() }
        }
    }

    suspend fun remove(id: String) = mutate { list -> list.filterNot { it.id == id } }

    /** Re-arms every alarm, for example after a reboot. */
    suspend fun rescheduleAll() = MedicineReminders.rescheduleAll(context, emptyList(), current())

    private suspend fun mutate(change: (List<MedicineReminder>) -> List<MedicineReminder>) {
        val before = current()
        val after = change(before)
        context.reminderStore.edit { it[key] = encode(after) }
        MedicineReminders.rescheduleAll(context, before, after)
    }

    companion object {
        fun encode(list: List<MedicineReminder>): String = JSONArray().apply {
            list.forEach { r ->
                put(JSONObject().put("id", r.id).put("name", r.name).put("minutes", JSONArray(r.minutes)))
            }
        }.toString()

        fun decode(json: String?): List<MedicineReminder> {
            if (json.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(json)
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    val m = o.getJSONArray("minutes")
                    MedicineReminder(o.getString("id"), o.getString("name"), (0 until m.length()).map { m.getInt(it) })
                }
            }.getOrDefault(emptyList())
        }
    }
}
