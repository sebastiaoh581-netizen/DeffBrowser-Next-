package com.deff.browsera

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Durable status index for external transfer engines; it does not own or control their tasks. */
object ExternalTransferRegistry {
    data class Task(
        val id: String, val engine: String, val title: String, val state: String,
        val detail: String, val percent: Int, val destination: String, val updatedAt: Long
    )

    private const val PREFS = "deff_external_transfer_index"
    private const val KEY = "tasks"
    private const val MAX_TASKS = 100

    @Synchronized fun all(context: Context): List<Task> {
        val raw = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "[]") ?: "[]"
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { i ->
                val o = array.optJSONObject(i) ?: return@mapNotNull null
                Task(o.optString("id"), o.optString("engine"), o.optString("title"),
                    o.optString("state"), o.optString("detail"), o.optInt("percent", -1),
                    o.optString("destination"), o.optLong("updatedAt"))
            }.filter { it.id.isNotBlank() }.sortedByDescending { it.updatedAt }
        } catch (_: Exception) { emptyList() }
    }

    @Synchronized fun update(context: Context, task: Task) {
        val items = all(context).filterNot { it.id == task.id }.toMutableList()
        items.add(task)
        val array = JSONArray()
        items.sortedByDescending { it.updatedAt }.take(MAX_TASKS).forEach { t ->
            array.put(JSONObject().put("id", t.id).put("engine", t.engine).put("title", t.title)
                .put("state", t.state).put("detail", t.detail).put("percent", t.percent)
                .put("destination", t.destination).put("updatedAt", t.updatedAt))
        }
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, array.toString()).apply()
    }

    @Synchronized fun removeFinished(context: Context) {
        val array = JSONArray()
        all(context).filter { it.state in setOf("QUEUED", "RUNNING", "PAUSED") }.forEach { t ->
            array.put(JSONObject().put("id", t.id).put("engine", t.engine).put("title", t.title)
                .put("state", t.state).put("detail", t.detail).put("percent", t.percent)
                .put("destination", t.destination).put("updatedAt", t.updatedAt))
        }
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, array.toString()).apply()
    }

    fun activeCount(context: Context): Int =
        all(context).count { it.state == "QUEUED" || it.state == "RUNNING" }
}
