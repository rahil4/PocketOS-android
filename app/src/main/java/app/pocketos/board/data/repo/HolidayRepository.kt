package app.pocketos.board.data.repo

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

data class OfficialHoliday(val titles: List<String>, val estimated: Boolean)
data class HolidayYear(val holidays: Map<LocalDate, OfficialHoliday> = emptyMap(), val available: Boolean = false)

/** دادهٔ عمومی تعطیلات برای هر سال، جدا از اطلاعات شخصی و با نسخهٔ آفلاین. */
@Singleton
class HolidayRepository @Inject constructor(@ApplicationContext context: Context) {
    private val cache = context.getSharedPreferences("official_holidays", Context.MODE_PRIVATE)

    fun observe(year: Int): Flow<HolidayYear> = flow {
        if (year < 1347) { emit(HolidayYear()); return@flow }
        val saved = cache.getString("year_$year", null)
        val parsed = saved?.let { runCatching { parse(it, year) }.getOrNull() }
        if (parsed != null) emit(HolidayYear(parsed, true))
        val expires = cache.getLong("expires_$year", 0L)
        if (parsed != null && expires > System.currentTimeMillis()) return@flow
        try {
            val connection = URL("https://www.persian-calendar.com/api/holidays?year=$year").openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 10000
                connection.readTimeout = 15000
                connection.setRequestProperty("Accept", "application/json")
                connection.setRequestProperty("User-Agent", "PocketOS-Android (https://github.com/rahil4/PocketOS-android)")
                check(connection.responseCode == 200)
                val text = connection.inputStream.bufferedReader().use { reader ->
                    val buffer = CharArray(4096)
                    val result = StringBuilder()
                    while (true) {
                        val n = reader.read(buffer)
                        if (n < 0) break
                        result.append(buffer, 0, n)
                        check(result.length <= 1_000_000)
                    }
                    result.toString()
                }
                val holidays = parse(text, year)
                val maxAge = Regex("(?:^|,)\\s*max-age=(\\d+)", RegexOption.IGNORE_CASE)
                    .find(connection.getHeaderField("Cache-Control").orEmpty())?.groupValues?.get(1)?.toLongOrNull() ?: 3600L
                val ttl = maxAge.coerceIn(0, 7 * 24 * 3600L)
                cache.edit().putString("year_$year", text).putLong("expires_$year", System.currentTimeMillis() + ttl * 1000).apply()
                emit(HolidayYear(holidays, true))
            } finally { connection.disconnect() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: java.io.IOException) {
            if (parsed == null) emit(HolidayYear())
        } catch (_: Exception) {
            if (parsed == null) emit(HolidayYear())
        }
    }.flowOn(Dispatchers.IO)

    companion object {
        internal fun parse(json: String, year: Int): Map<LocalDate, OfficialHoliday> {
            val root = JSONObject(json)
            require(root.getInt("year") == year)
            val list = root.getJSONArray("data")
            val result = mutableMapOf<LocalDate, OfficialHoliday>()
            for (i in 0 until list.length()) {
                val day = list.getJSONObject(i)
                require(day.getInt("year_sh") == year)
                val date = LocalDate.parse(day.getString("date_gregorian"))
                val jalali = app.pocketos.board.domain.Jalali.toJalali(date)
                require(jalali.year == year && jalali.month == day.getInt("month_sh") && jalali.day == day.getInt("day_sh"))
                val events = day.getJSONArray("events")
                val titles = (0 until events.length()).map { events.getJSONObject(it) }
                    .filter { it.optBoolean("is_holiday") }.map { it.getString("title_fa").trim() }.filter { it.isNotEmpty() }
                require(titles.isNotEmpty())
                val old = result[date]
                result[date] = OfficialHoliday((old?.titles.orEmpty() + titles).distinct(), (old?.estimated == true) || day.optBoolean("estimate"))
            }
            return result
        }
    }
}
