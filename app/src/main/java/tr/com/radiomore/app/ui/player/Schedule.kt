package tr.com.radiomore.app.ui.player

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

private const val SCHEDULE_URL = "https://radio.radiomore.com.tr/api/station/radio_more/schedule"
private const val SCHEDULE_POLL_MS = 600_000L
private const val SCHEDULE_RETRY_MS = 30_000L
private const val PREFS = "schedule"
private const val PREFS_KEY = "weekly"

internal data class NocturnalHours(val label: String, val time: String)

/** days: Pazartesiden başlayan yedi gün. */
internal data class Schedule(val days: List<ScheduleDay>, val nocturnal: List<NocturnalHours>) {
    /** isNocturnalTime karşılığı; time "HH:mm" biçimindedir. */
    fun isNocturnalAt(time: String): Boolean = nocturnal.any {
        val start = it.time.substringBefore(" — ")
        val end = it.time.substringAfter(" — ")
        if (start < end) time >= start && time < end else time >= start || time < end
    }
}

private val DefaultSchedule =
    Schedule(DefaultWeeklySchedule, listOf(NocturnalHours("Nocturnal", "00:00 — 07:00")))

private class ScheduleItem(val name: String, val start: String, val end: String, val startTs: Long, val endTs: Long) {
    val date: String get() = start.take(10)
}

/** Haftalık akış web player'daki gibi AzuraCast'ten okunur; ulaşılamazsa son bilinen akış kalır. */
@Composable
internal fun rememberSchedule(): Schedule {
    val context = LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    var schedule by remember { mutableStateOf(prefs.readSchedule() ?: DefaultSchedule) }
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val fresh = withContext(Dispatchers.IO) { fetchSchedule() }
                if (fresh != null) {
                    if (fresh != schedule) schedule = fresh
                    prefs.edit().putString(PREFS_KEY, fresh.toJson()).apply()
                }
                delay(if (fresh != null) SCHEDULE_POLL_MS else SCHEDULE_RETRY_MS)
            }
        }
    }
    return schedule
}

private suspend fun fetchSchedule(): Schedule? = coroutineScope {
    val today = LocalDate.now(ZoneId.of("Europe/Istanbul"))
    val dates = (0L..6L).map { today.plusDays(it) }
    // Her AzuraCast yanıtı istenen günü ve ertesi günü kapsar.
    val answers = listOf(0, 2, 4, 6).map { i ->
        async(Dispatchers.IO) {
            httpGet("$SCHEDULE_URL?rows=200&now=${dates[i]}T00:00:00") { parseItems(it.bufferedReader().readText()) }
        }
    }.awaitAll()
    if (answers.any { it == null }) return@coroutineScope null
    val items = answers.filterNotNull().flatten().sortedBy { it.startTs }
    if (items.isEmpty()) null else Schedule(buildDays(items, dates), buildNocturnal(items, dates))
}

private fun parseItems(json: String): List<ScheduleItem> {
    val array = JSONArray(json)
    return (0 until array.length()).map { array.getJSONObject(it) }.map {
        ScheduleItem(
            it.getString("name"), it.getString("start"), it.getString("end"),
            it.getLong("start_timestamp"), it.getLong("end_timestamp")
        )
    }
}

private val TemaWord = Regex("\\btema\\b", RegexOption.IGNORE_CASE)
private val JingleWords = listOf("spice", "teaser", "intro", "outro")

/** getShowTitle karşılığı: "ROCK Tema" -> "Rock Session"; genel yayın ve Nocturnal listelenmez. */
private fun showTitle(playlist: String): String? {
    val p = playlist.lowercase(Locale.ROOT)
    return when {
        JingleWords.any { it in p } -> null
        "blues" in p -> "Blues Session"
        "rock" in p -> "Rock Session"
        "jazz" in p -> "Jazz Session"
        TemaWord.containsMatchIn(playlist) -> TemaWord.replaceFirst(playlist, "Session")
        else -> null
    }
}

private fun timeRange(start: String, end: String) = "${start.substring(11, 16)} — ${end.substring(11, 16)}"

private fun buildDays(items: List<ScheduleItem>, dates: List<LocalDate>): List<ScheduleDay> =
    dates.sortedBy { it.dayOfWeek }.map { date ->
        val shows = items.filter { it.date == date.toString() }
            .mapNotNull { item -> showTitle(item.name)?.let { Show(it, timeRange(item.start, item.end)) } }
            .distinct()
        ScheduleDay(
            date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH),
            date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH),
            shows.ifEmpty { listOf(Show("Open Rotation", "All Day")) }
        )
    }

/** Saatler her gün aynıysa tek satır, değilse her farklı saat için geçerli günleriyle ayrı satır. */
private fun buildNocturnal(items: List<ScheduleItem>, dates: List<LocalDate>): List<NocturnalHours> {
    val blocks = mutableListOf<ScheduleItem>()
    items.filter { item ->
        val p = item.name.lowercase(Locale.ROOT)
        "nocturnal" in p && "tema" !in p && JingleWords.none { it in p }
    }.forEach { item ->
        val last = blocks.lastOrNull()
        when {
            last == null || item.startTs > last.endTs -> blocks += item
            item.endTs > last.endTs ->
                blocks[blocks.lastIndex] = ScheduleItem(last.name, last.start, item.end, last.startTs, item.endTs)
        }
    }
    val byDate = dates.associateBy { it.toString() }
    return blocks.mapNotNull { block -> byDate[block.date]?.let { timeRange(block.start, block.end) to it.dayOfWeek } }
        .groupBy({ it.first }, { it.second })
        .map { (time, found) ->
            val days = found.distinct().sorted()
            val names = days.joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.ENGLISH) }
            NocturnalHours(if (days.size == 7) "Nocturnal" else "Nocturnal · $names", time)
        }
}

private fun Schedule.toJson(): String = JSONObject()
    .put("days", JSONArray(days.map { day ->
        JSONObject().put("key", day.key).put("name", day.name)
            .put("shows", JSONArray(day.shows.map { JSONObject().put("title", it.title).put("time", it.time) }))
    }))
    .put("nocturnal", JSONArray(nocturnal.map { JSONObject().put("label", it.label).put("time", it.time) }))
    .toString()

private fun SharedPreferences.readSchedule(): Schedule? = runCatching {
    fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
    val json = JSONObject(getString(PREFS_KEY, null) ?: return null)
    val days = json.getJSONArray("days").objects().map { day ->
        ScheduleDay(
            day.getString("key"), day.getString("name"),
            day.getJSONArray("shows").objects().map { Show(it.getString("title"), it.getString("time")) }
        )
    }
    val nocturnal = json.getJSONArray("nocturnal").objects().map { NocturnalHours(it.getString("label"), it.getString("time")) }
    Schedule(days, nocturnal).takeIf { days.size == 7 && days.all { it.shows.isNotEmpty() } }
}.getOrNull()
