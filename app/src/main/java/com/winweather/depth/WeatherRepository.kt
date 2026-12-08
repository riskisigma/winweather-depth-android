package com.winweather.depth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

data class City(
    val name: String,
    val lat: Double,
    val lon: Double
)

data class HourlySlot(
    val time: String,
    val emoji: String,
    val temp: Int
)

data class DailySlot(
    val day: String,
    val emoji: String,
    val min: Int,
    val max: Int
)

data class WeatherState(
    val scene: String,
    val temp: Int,
    val feelsLike: Int,
    val tempMin: Int,
    val tempMax: Int,
    val humidity: Int,
    val wind: Int,
    val condition: String,
    val hourly: List<HourlySlot>,
    val daily: List<DailySlot>
)

object WeatherRepository {
    val DEFAULT_CITIES = listOf(
        City("Tangerang Selatan", -6.2886, 106.7179),
        City("Jakarta", -6.2088, 106.8456),
        City("Bandung", -6.9175, 107.6191),
        City("Yogyakarta", -7.7956, 110.3695),
        City("Denpasar", -8.6705, 115.2126)
    )

    private fun decodeWmo(code: Int, isDay: Boolean): Triple<String, String, String> {
        return when (code) {
            0 -> Triple(if (isDay) "clear_day" else "clear_night", if (isDay) "Cerah" else "Cerah Malam", if (isDay) "☀️" else "🌙")
            1, 2 -> Triple(if (isDay) "cloudy_day" else "cloudy_night", "Cerah Berawan", if (isDay) "⛅" else "☁️")
            3, 45, 48 -> Triple(if (isDay) "cloudy_day" else "cloudy_night", "Berawan", "☁️")
            in 51..67, in 80..82 -> Triple("rain", "Hujan Ringan", "🌧️")
            in 95..99 -> Triple("storm", "Badai Petir", "⛈️")
            else -> Triple(if (isDay) "cloudy_day" else "cloudy_night", "Berawan", "⛅")
        }
    }

    suspend fun fetchWeather(city: City): WeatherState = withContext(Dispatchers.IO) {
        try {
            val urlStr = "https://api.open-meteo.com/v1/forecast?latitude=${city.lat}&longitude=${city.lon}" +
                "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code,wind_speed_10m" +
                "&hourly=temperature_2m,weather_code,is_day&daily=weather_code,temperature_2m_max,temperature_2m_min" +
                "&timezone=auto&forecast_days=5"
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 7000
                readTimeout = 7000
            }
            val raw = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(raw)

            val cur = json.getJSONObject("current")
            val temp = cur.getDouble("temperature_2m").roundToInt()
            val feels = cur.getDouble("apparent_temperature").roundToInt()
            val humidity = cur.getInt("relative_humidity_2m")
            val wind = cur.getDouble("wind_speed_10m").roundToInt()
            val isDay = cur.getInt("is_day") == 1
            val code = cur.getInt("weather_code")
            val (scene, cond, _) = decodeWmo(code, isDay)

            val hourlyObj = json.getJSONObject("hourly")
            val hTimes = hourlyObj.getJSONArray("time")
            val hTemps = hourlyObj.getJSONArray("temperature_2m")
            val hCodes = hourlyObj.getJSONArray("weather_code")
            val hDays = hourlyObj.getJSONArray("is_day")

            val hourlyList = mutableListOf<HourlySlot>()
            val step = 3
            var idx = 1
            while (hourlyList.size < 6 && idx < hTimes.length()) {
                val tStr = hTimes.getString(idx).substringAfter("T")
                val (_, _, em) = decodeWmo(hCodes.getInt(idx), hDays.getInt(idx) == 1)
                hourlyList.add(HourlySlot(tStr, em, hTemps.getDouble(idx).roundToInt()))
                idx += step
            }

            val dailyObj = json.getJSONObject("daily")
            val dDates = dailyObj.getJSONArray("time")
            val dMax = dailyObj.getJSONArray("temperature_2m_max")
            val dMin = dailyObj.getJSONArray("temperature_2m_min")
            val dCodes = dailyObj.getJSONArray("weather_code")

            val dailyList = mutableListOf<DailySlot>()
            for (i in 0 until minOf(5, dDates.length())) {
                val label = if (i == 0) {
                    "Hari Ini"
                } else {
                    LocalDate.parse(dDates.getString(i))
                        .dayOfWeek
                        .getDisplayName(TextStyle.SHORT, Locale("id", "ID"))
                }
                val (_, _, em) = decodeWmo(dCodes.getInt(i), true)
                dailyList.add(
                    DailySlot(
                        day = label,
                        emoji = em,
                        min = dMin.getDouble(i).roundToInt(),
                        max = dMax.getDouble(i).roundToInt()
                    )
                )
            }

            WeatherState(
                scene = scene,
                temp = temp,
                feelsLike = feels,
                tempMin = dailyList.firstOrNull()?.min ?: (temp - 4),
                tempMax = dailyList.firstOrNull()?.max ?: (temp + 3),
                humidity = humidity,
                wind = wind,
                condition = cond,
                hourly = hourlyList,
                daily = dailyList
            )
        } catch (_: Exception) {
            fallbackWeather()
        }
    }

    fun fallbackWeather(): WeatherState {
        return WeatherState(
            scene = "cloudy_day",
            temp = 29,
            feelsLike = 32,
            tempMin = 24,
            tempMax = 32,
            humidity = 68,
            wind = 12,
            condition = "Cerah Berawan",
            hourly = listOf(
                HourlySlot("15:00", "⛅", 30),
                HourlySlot("18:00", "☁️", 28),
                HourlySlot("21:00", "🌙", 26),
                HourlySlot("00:00", "🌙", 25),
                HourlySlot("03:00", "☁️", 24),
                HourlySlot("06:00", "☀️", 26)
            ),
            daily = listOf(
                DailySlot("Hari Ini", "⛅", 24, 32),
                DailySlot("Besok", "🌧️", 23, 30),
                DailySlot("Kam", "⛅", 24, 31),
                DailySlot("Jum", "☀️", 24, 33),
                DailySlot("Sab", "⛈️", 23, 29)
            )
        )
    }
}
