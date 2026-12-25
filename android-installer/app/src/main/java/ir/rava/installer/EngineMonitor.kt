package ir.rava.installer

import android.content.Context
import androidx.compose.runtime.*
import org.json.JSONArray
import org.json.JSONObject

/** Same-process view of bound clients. Never store message bodies or credentials. */
internal data class Event(val model: String, val status: String, val time: Long)

internal object EngineMonitor {
    var running by mutableStateOf<Event?>(null)
        private set

    var bound by mutableStateOf(false)
    var events by mutableStateOf(emptyList<Event>())
        private set

    var defaultModel by mutableStateOf("")
        private set

    var defaultEffort by mutableStateOf("high")
        private set

    fun setDefault(ctx: Context, id: String, effort: String) {
        defaultModel = id
        defaultEffort = effort
        prefs(ctx).edit().putString("model", id).putString("effort", effort).apply()
    }

    private var loaded = false

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("service_activity", 0)

    @Synchronized
    fun load(ctx: Context) {
        if (loaded) return
        val storage = prefs(ctx)
        defaultModel = storage.getString("model", "").orEmpty()
        defaultEffort = storage.getString("effort", "high")!!
        events =
            runCatching {
                    val data = JSONArray(storage.getString("recent", "[]"))
                    List(data.length()) { i ->
                        val o = data.getJSONObject(i)
                        Event(o.getString("model"), o.getString("status"), o.getLong("time"))
                    }
                }
                .getOrDefault(emptyList())
        // Rewrite older entries using only the fields in Event.
        if (storage.contains("blocked") || storage.contains("recent")) persist(ctx)
        loaded = true
    }

    fun begin(model: String) {
        running = Event(model.take(128), "Running", System.currentTimeMillis())
    }

    fun finish(ctx: Context, status: String) {
        val current = running ?: return
        running = null
        events = listOf(current.copy(status = status)) + events.take(49)
        persist(ctx)
    }

    private fun persist(ctx: Context) {
        prefs(ctx)
            .edit()
            .remove("blocked")
            .putString(
                "recent",
                JSONArray(
                        events.map {
                            JSONObject()
                                .put("model", it.model)
                                .put("time", it.time)
                                .put("status", it.status)
                        }
                    )
                    .toString(),
            )
            .apply()
    }

    fun clear(ctx: Context) {
        events = emptyList()
        prefs(ctx).edit().remove("recent").apply()
    }
}
