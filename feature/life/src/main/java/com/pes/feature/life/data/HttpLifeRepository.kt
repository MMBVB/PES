package com.pes.feature.life.data

import com.pes.feature.life.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.LocalDate

/**
 * HTTPS-only, bearer-authenticated implementation of the P5 repository contract.
 * Tokens are requested for each call and are never persisted by this class.
 */
class HttpLifeRepository(
    private val baseUrl: String,
    private val tokenProvider: suspend () -> String?,
    private val allowLocalHttp: Boolean = false,
    private val connectTimeoutMs: Int = 10_000,
    private val readTimeoutMs: Int = 20_000
) : LifeRepository {
    private fun base(): URI {
        val uri = URI(baseUrl.trim().trimEnd('/'))
        val secure = uri.scheme.equals("https", true)
        val local = allowLocalHttp && uri.scheme.equals("http", true) &&
            (uri.host.equals("localhost", true) || uri.host == "10.0.2.2")
        require((secure || local) && !uri.host.isNullOrBlank()) { "secure_backend_url_required" }
        require(uri.userInfo == null && uri.query == null && uri.fragment == null) { "invalid_backend_url" }
        return uri
    }

    private suspend fun call(path: String, method: String, body: JSONObject? = null): JSONObject? {
        val token = tokenProvider()?.takeIf(String::isNotBlank) ?: error("authentication_not_configured")
        val root = base()
        val target = root.resolve(path)
        require(target.scheme == root.scheme && target.host == root.host && target.port == root.port) {
            "unsafe_backend_target"
        }
        return withContext(Dispatchers.IO) {
            val connection = target.toURL().openConnection() as HttpURLConnection
            try {
                connection.instanceFollowRedirects = false
                connection.requestMethod = method
                connection.connectTimeout = connectTimeoutMs
                connection.readTimeout = readTimeoutMs
                connection.setRequestProperty("Authorization", "Bearer $token")
                connection.setRequestProperty("Accept", "application/json")
                if (body != null) {
                    connection.doOutput = true
                    connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    connection.outputStream.use { it.write(body.toString().toByteArray(StandardCharsets.UTF_8)) }
                }
                val status = connection.responseCode
                if (status !in 200..299) error("life_api_http_$status")
                if (status == 204) null
                else {
                    val stream = connection.inputStream
                    JSONObject(stream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() })
                }
            } finally { connection.disconnect() }
        }
    }

    private fun encoded(value: String) = URLEncoder.encode(value, StandardCharsets.UTF_8.name())
    private fun JSONObject.putNullable(key: String, value: String?): JSONObject =
        apply { put(key, value ?: JSONObject.NULL) }
    private fun JSONObject.stringOrNull(key: String): String? =
        if (isNull(key)) null else optString(key).takeIf(String::isNotBlank)

    private suspend fun list(kind: String, query: String = ""): List<JSONObject> {
        val response = call("/v1/life/$kind$query", "GET") ?: return emptyList()
        val rows = response.optJSONArray("records") ?: JSONArray()
        return (0 until rows.length()).map { rows.getJSONObject(it) }
    }

    private suspend fun save(kind: String, id: String?, data: JSONObject): JSONObject {
        val result = if (id == null) {
            call("/v1/life/$kind", "POST", JSONObject().put("data", data))
        } else {
            val path = "/v1/life/$kind/${encoded(id)}"
            val exists = try {
                call(path, "GET")
                true
            } catch (failure: Exception) {
                if (failure.message?.contains("life_api_http_404") == true) false else throw failure
            }
            if (exists) call(path, "PUT", JSONObject().put("data", data))
            else call("/v1/life/$kind", "POST", JSONObject().put("id", id).put("data", data))
        }
        return requireNotNull(result) { "life_api_empty_response" }
    }

    private suspend fun delete(kind: String, id: String) {
        call("/v1/life/$kind/${encoded(id)}", "DELETE")
    }

    private fun row(root: JSONObject): Pair<JSONObject, JSONObject> = root to root.getJSONObject("data")
    private fun baseData(id: String, root: JSONObject): JSONObject = root.getJSONObject("data")
    private fun timestamps(root: JSONObject) = Instant.parse(root.getString("created_at")) to Instant.parse(root.getString("updated_at"))

    override suspend fun listAreas() = list("area").map { r ->
        val (root, d) = row(r); val (created, updated) = timestamps(root)
        LifeArea(root.getString("id"), d.getString("title"), d.optString("description"),
            d.stringOrNull("color_key"), LifeAreaStatus.valueOf(d.optString("status", "ACTIVE")), created, updated)
    }
    override suspend fun saveArea(area: LifeArea): LifeArea {
        val d = JSONObject().put("title", area.title).put("description", area.description)
            .putNullable("color_key", area.colorKey).put("status", area.status.name)
        val r = save("area", area.id, d); val (created, updated) = timestamps(r)
        return area.copy(createdAt = created, updatedAt = updated)
    }
    override suspend fun deleteArea(id: String) = delete("area", id)

    override suspend fun listGoals(areaId: String?) = list("goal").mapNotNull { r ->
        val (root, d) = row(r); if (areaId != null && d.optString("area_id") != areaId) return@mapNotNull null
        val (created, updated) = timestamps(root)
        LifeGoal(root.getString("id"), d.getString("area_id"), d.getString("title"), d.optString("description"),
            d.stringOrNull("target_date")?.let(LocalDate::parse), GoalStatus.valueOf(d.optString("status", "ACTIVE")), created, updated)
    }
    override suspend fun saveGoal(goal: LifeGoal): LifeGoal {
        val d = JSONObject().put("area_id", goal.areaId).put("title", goal.title).put("description", goal.description)
            .putNullable("target_date", goal.targetDate?.toString()).put("status", goal.status.name)
        val r = save("goal", goal.id, d); val (created, updated) = timestamps(r)
        return goal.copy(createdAt = created, updatedAt = updated)
    }
    override suspend fun deleteGoal(id: String) = delete("goal", id)

    override suspend fun listTasks(areaId: String?, goalId: String?, status: TaskStatus?) = list("task").mapNotNull { r ->
        val (root, d) = row(r)
        if (areaId != null && d.stringOrNull("area_id") != areaId) return@mapNotNull null
        if (goalId != null && d.stringOrNull("goal_id") != goalId) return@mapNotNull null
        val state = TaskStatus.valueOf(d.optString("status", "TODO"))
        if (status != null && state != status) return@mapNotNull null
        val (created, updated) = timestamps(root)
        LifeTask(root.getString("id"), d.stringOrNull("area_id"), d.stringOrNull("goal_id"), d.getString("title"),
            d.optString("notes"), d.stringOrNull("due_date")?.let(LocalDate::parse), state,
            TaskPriority.valueOf(d.optString("priority", "NORMAL")), created, updated,
            d.stringOrNull("completed_at")?.let(Instant::parse))
    }
    override suspend fun saveTask(task: LifeTask): LifeTask {
        val d = JSONObject().putNullable("area_id", task.areaId).putNullable("goal_id", task.goalId)
            .put("title", task.title).put("notes", task.notes).putNullable("due_date", task.dueDate?.toString())
            .put("status", task.status.name).put("priority", task.priority.name)
            .putNullable("completed_at", task.completedAt?.toString())
        val r = save("task", task.id, d); val (created, updated) = timestamps(r)
        return task.copy(createdAt = created, updatedAt = updated)
    }
    override suspend fun deleteTask(id: String) = delete("task", id)

    override suspend fun listEvents(from: Instant, until: Instant) = list("event").mapNotNull { r ->
        val (root, d) = row(r); val start = Instant.parse(d.getString("start_at"))
        if (start < from || start >= until) return@mapNotNull null
        val (created, updated) = timestamps(root)
        LifeEvent(root.getString("id"), d.getString("title"), d.optString("description"), start,
            d.stringOrNull("end_at")?.let(Instant::parse), d.stringOrNull("area_id"), created, updated)
    }
    override suspend fun saveEvent(event: LifeEvent): LifeEvent {
        val d = JSONObject().put("title", event.title).put("description", event.description)
            .put("start_at", event.startAt.toString()).putNullable("end_at", event.endAt?.toString())
            .putNullable("area_id", event.areaId)
        val r = save("event", event.id, d); val (created, updated) = timestamps(r)
        return event.copy(createdAt = created, updatedAt = updated)
    }
    override suspend fun deleteEvent(id: String) = delete("event", id)

    override suspend fun listHabits(includeArchived: Boolean) = list("habit").mapNotNull { r ->
        val (root, d) = row(r); val archived = d.optBoolean("archived", false)
        if (!includeArchived && archived) return@mapNotNull null
        val weekdaysJson = d.optJSONArray("weekdays") ?: JSONArray()
        val weekdays = (0 until weekdaysJson.length()).map { weekdaysJson.getInt(it) }.toSet()
        val (created, updated) = timestamps(root)
        LifeHabit(root.getString("id"), d.stringOrNull("area_id"), d.getString("title"), d.optString("description"),
            HabitFrequency.valueOf(d.optString("frequency", "DAILY")), weekdays, LocalDate.parse(d.getString("active_from")),
            d.stringOrNull("active_until")?.let(LocalDate::parse), archived, created, updated)
    }
    override suspend fun saveHabit(habit: LifeHabit): LifeHabit {
        val d = JSONObject().putNullable("area_id", habit.areaId).put("title", habit.title)
            .put("description", habit.description).put("frequency", habit.frequency.name)
            .put("weekdays", JSONArray(habit.weekdays.sorted())).put("active_from", habit.activeFrom.toString())
            .putNullable("active_until", habit.activeUntil?.toString()).put("archived", habit.archived)
        val r = save("habit", habit.id, d); val (created, updated) = timestamps(r)
        return habit.copy(createdAt = created, updatedAt = updated)
    }
    override suspend fun deleteHabit(id: String) = delete("habit", id)

    override suspend fun listCheckIns(habitId: String, from: LocalDate, until: LocalDate) =
        list("check_in").mapNotNull { r ->
            val (root, d) = row(r); if (d.optString("habit_id") != habitId) return@mapNotNull null
            val date = LocalDate.parse(d.getString("date")); if (date < from || date > until) return@mapNotNull null
            val (created, updated) = timestamps(root)
            HabitCheckIn(root.getString("id"), habitId, date, CheckInValue.valueOf(d.getString("value")),
                d.optString("note"), created, updated)
        }
    override suspend fun saveCheckIn(checkIn: HabitCheckIn): HabitCheckIn {
        val d = JSONObject().put("habit_id", checkIn.habitId).put("date", checkIn.date.toString())
            .put("value", checkIn.value.name).put("note", checkIn.note)
        val r = save("check_in", checkIn.id, d); val (created, updated) = timestamps(r)
        return checkIn.copy(createdAt = created, updatedAt = updated)
    }
    override suspend fun deleteCheckIn(id: String) = delete("check_in", id)
}
