package tr.com.radiomore.app.ui.player

import androidx.compose.ui.graphics.Color
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

/** Web player'daki THEMES tablosu (web-reference/site/index.html). */
internal enum class SessionTheme(
    val sessionLabel: String?,
    val accent: Color,
    val accentBright: Color,
    val accentDeep: Color,
    val accentSoft: Color,
    val accentGlow: Color,
    val cardBorder: Color,
    val glow1: Color,
    val glow2: Color,
    val glow3: Color
) {
    General(
        sessionLabel = null,
        accent = Color(0xFFD49653),
        accentBright = Color(0xFFE5B073),
        accentDeep = Color(0xFFAD7237),
        accentSoft = rgba(212, 150, 83, 0.16f),
        accentGlow = rgba(212, 150, 83, 0.36f),
        cardBorder = rgba(255, 255, 255, 0.08f),
        glow1 = rgba(212, 150, 83, 0.28f),
        glow2 = rgba(110, 86, 62, 0.18f),
        glow3 = rgba(58, 66, 86, 0.22f)
    ),
    Jazz(
        sessionLabel = "Jazz Session",
        accent = Color(0xFFD8A657),
        accentBright = Color(0xFFF0C67C),
        accentDeep = Color(0xFFA67A32),
        accentSoft = rgba(216, 166, 87, 0.16f),
        accentGlow = rgba(240, 198, 124, 0.38f),
        cardBorder = rgba(240, 198, 124, 0.20f),
        glow1 = rgba(216, 166, 87, 0.28f),
        glow2 = rgba(130, 96, 40, 0.20f),
        glow3 = rgba(42, 46, 62, 0.24f)
    ),
    Blues(
        sessionLabel = "Blues Session",
        accent = Color(0xFFCF823E),
        accentBright = Color(0xFFECA25E),
        accentDeep = Color(0xFF9E5D24),
        accentSoft = rgba(207, 130, 62, 0.18f),
        accentGlow = rgba(236, 162, 94, 0.38f),
        cardBorder = rgba(236, 162, 94, 0.20f),
        glow1 = rgba(207, 122, 48, 0.30f),
        glow2 = rgba(130, 64, 24, 0.22f),
        glow3 = rgba(54, 30, 14, 0.24f)
    ),
    Rock(
        sessionLabel = "Rock Session",
        accent = Color(0xFFC25E4A),
        accentBright = Color(0xFFE07F6A),
        accentDeep = Color(0xFF8F3F2F),
        accentSoft = rgba(194, 94, 74, 0.18f),
        accentGlow = rgba(224, 127, 106, 0.36f),
        cardBorder = rgba(224, 127, 106, 0.20f),
        glow1 = rgba(176, 72, 54, 0.28f),
        glow2 = rgba(98, 38, 32, 0.22f),
        glow3 = rgba(38, 22, 22, 0.24f)
    ),
    Nocturnal(
        sessionLabel = "Nocturnal",
        accent = Color(0xFF7F93B8),
        accentBright = Color(0xFFA9BCDE),
        accentDeep = Color(0xFF556585),
        accentSoft = rgba(127, 147, 184, 0.16f),
        accentGlow = rgba(169, 188, 222, 0.30f),
        cardBorder = rgba(169, 188, 222, 0.18f),
        glow1 = rgba(66, 86, 130, 0.28f),
        glow2 = rgba(32, 42, 68, 0.24f),
        glow3 = rgba(120, 108, 92, 0.08f)
    );
}

internal fun rgba(r: Int, g: Int, b: Int, a: Float) = Color(r / 255f, g / 255f, b / 255f, a)

/** detectThemeFromPlaylist karşılığı: ara jeneriklerde mevcut tema korunur. */
internal fun detectTheme(playlist: String, active: SessionTheme, nocturnalNow: Boolean): SessionTheme {
    val p = playlist.lowercase(Locale.ROOT)
    return when {
        listOf("spice", "teaser", "intro", "outro").any { it in p } -> active
        "blues" in p -> SessionTheme.Blues
        "rock" in p -> SessionTheme.Rock
        "jazz" in p -> SessionTheme.Jazz
        "nocturnal" in p -> SessionTheme.Nocturnal
        nocturnalNow -> SessionTheme.Nocturnal
        else -> SessionTheme.General
    }
}

internal data class Show(val title: String, val time: String) {
    val start: String get() = time.substringBefore(" — ")
}

internal data class ScheduleDay(val key: String, val name: String, val shows: List<Show>)

/** AzuraCast'ten akış gelene kadar gösterilir. Pazartesiden başlar; indeks = DayOfWeek.value - 1. */
internal val DefaultWeeklySchedule = listOf(
    ScheduleDay("Mon", "Monday", listOf(Show("Blues Session", "18:00 — 20:30"), Show("Rock Session", "22:00 — 00:00"))),
    ScheduleDay("Tue", "Tuesday", listOf(Show("Rock Session", "18:00 — 20:30"), Show("Jazz Session", "22:00 — 00:00"))),
    ScheduleDay("Wed", "Wednesday", listOf(Show("Blues Session", "20:00 — 23:00"))),
    ScheduleDay("Thu", "Thursday", listOf(Show("Jazz Session", "20:00 — 23:00"))),
    ScheduleDay("Fri", "Friday", listOf(Show("Rock Session", "18:00 — 20:30"), Show("Blues Session", "22:00 — 00:00"))),
    ScheduleDay("Sat", "Saturday", listOf(Show("Open Rotation", "All Day"))),
    ScheduleDay("Sun", "Sunday", listOf(Show("Jazz Session", "08:00 — 11:00")))
)

/** time: "HH:mm" */
internal data class IstanbulTime(val dayIndex: Int, val time: String)

internal fun istanbulNow(): IstanbulTime {
    val now = ZonedDateTime.now(ZoneId.of("Europe/Istanbul"))
    return IstanbulTime(now.dayOfWeek.value - 1, "%02d:%02d".format(Locale.ROOT, now.hour, now.minute))
}
