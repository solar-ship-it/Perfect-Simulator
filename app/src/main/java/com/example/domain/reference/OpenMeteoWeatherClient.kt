package com.example.domain.reference

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object OpenMeteoWeatherClient {

    data class HourlySolarPoint(
        val hourLabel: String,
        val shortwaveWm2: Double,
        val dniWm2: Double,
        val diffuseWm2: Double,
        val tempC: Double,
        val cloudPct: Double
    )

    data class DailySolarForecast(
        val dateIso: String,
        val pshKwhM2Day: Double,
        val tempMaxC: Double,
        val tempMinC: Double,
        val rainProbPct: Int,
        val uvMax: Double,
        val sunrise: String,
        val sunset: String,
        val weatherLabel: String
    )

    data class LiveSolarWeather(
        val cityName: String,
        val fetchedAtIso: String,
        val currentTempC: Double,
        val currentHumidityPct: Int,
        val currentCloudPct: Int,
        val currentWindKmh: Double,
        val currentGhiWm2: Double,
        val weatherLabel: String,
        val todayHourly: List<HourlySolarPoint>,
        val dailyForecast: List<DailySolarForecast>
    )

    sealed class FetchState {
        data object Idle : FetchState()
        data object Loading : FetchState()
        data class Loaded(val data: LiveSolarWeather) : FetchState()
        data class Error(val message: String) : FetchState()
    }

    suspend fun fetchBangladeshWeather(
        cityName: String,
        lat: Double,
        lon: Double
    ): Result<LiveSolarWeather> = withContext(Dispatchers.IO) {
        runCatching {
            val urlStr = buildString {
                append("https://api.open-meteo.com/v1/forecast")
                append("?latitude=").append(lat)
                append("&longitude=").append(lon)
                append("&timezone=Asia%2FDhaka")
                append("&current=temperature_2m,relative_humidity_2m,cloud_cover,wind_speed_10m,shortwave_radiation,weather_code")
                append("&hourly=temperature_2m,shortwave_radiation,direct_normal_irradiance,diffuse_radiation,cloud_cover")
                append("&daily=sunrise,sunset,shortwave_radiation_sum,temperature_2m_max,temperature_2m_min,precipitation_probability_max,uv_index_max,weather_code")
                append("&forecast_days=7")
            }
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 9000
                readTimeout = 9000
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    throw IllegalStateException("Weather server returned HTTP $code")
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                parseOpenMeteoJson(cityName, body)
            } finally {
                conn.disconnect()
            }
        }
    }

    internal fun parseOpenMeteoJson(cityName: String, rawJson: String): LiveSolarWeather {
        val root = JSONObject(rawJson)
        val cur = root.getJSONObject("current")
        val curTemp = cur.optDouble("temperature_2m", 28.0)
        val curHum = cur.optInt("relative_humidity_2m", 70)
        val curCloud = cur.optInt("cloud_cover", 25)
        val curWind = cur.optDouble("wind_speed_10m", 8.0)
        val curGhi = cur.optDouble("shortwave_radiation", 0.0)
        val curWmo = cur.optInt("weather_code", 0)
        val curTime = cur.optString("time", "")

        val hourlyObj = root.optJSONObject("hourly")
        val todayHourly = mutableListOf<HourlySolarPoint>()
        if (hourlyObj != null) {
            val times = hourlyObj.optJSONArray("time")
            val sw = hourlyObj.optJSONArray("shortwave_radiation")
            val dni = hourlyObj.optJSONArray("direct_normal_irradiance")
            val dif = hourlyObj.optJSONArray("diffuse_radiation")
            val tmp = hourlyObj.optJSONArray("temperature_2m")
            val cld = hourlyObj.optJSONArray("cloud_cover")
            val count = minOf(24, times?.length() ?: 0)
            for (i in 0 until count) {
                val tRaw = times?.optString(i).orEmpty()
                val hh = tRaw.substringAfter('T', tRaw).take(5)
                todayHourly += HourlySolarPoint(
                    hourLabel = hh,
                    shortwaveWm2 = sw?.optDouble(i, 0.0) ?: 0.0,
                    dniWm2 = dni?.optDouble(i, 0.0) ?: 0.0,
                    diffuseWm2 = dif?.optDouble(i, 0.0) ?: 0.0,
                    tempC = tmp?.optDouble(i, curTemp) ?: curTemp,
                    cloudPct = cld?.optDouble(i, curCloud.toDouble()) ?: curCloud.toDouble()
                )
            }
        }

        val dailyObj = root.optJSONObject("daily")
        val dailyList = mutableListOf<DailySolarForecast>()
        if (dailyObj != null) {
            val dates = dailyObj.optJSONArray("time")
            val swSum = dailyObj.optJSONArray("shortwave_radiation_sum") // MJ/m²
            val tMax = dailyObj.optJSONArray("temperature_2m_max")
            val tMin = dailyObj.optJSONArray("temperature_2m_min")
            val rainP = dailyObj.optJSONArray("precipitation_probability_max")
            val uvs = dailyObj.optJSONArray("uv_index_max")
            val sr = dailyObj.optJSONArray("sunrise")
            val ss = dailyObj.optJSONArray("sunset")
            val codes = dailyObj.optJSONArray("weather_code")
            val count = dates?.length() ?: 0
            for (i in 0 until count) {
                val mj = swSum?.optDouble(i, 0.0) ?: 0.0
                dailyList += DailySolarForecast(
                    dateIso = dates?.optString(i).orEmpty(),
                    pshKwhM2Day = (mj / 3.6).coerceAtLeast(0.0),
                    tempMaxC = tMax?.optDouble(i, curTemp) ?: curTemp,
                    tempMinC = tMin?.optDouble(i, curTemp - 6.0) ?: (curTemp - 6.0),
                    rainProbPct = rainP?.optInt(i, 0) ?: 0,
                    uvMax = uvs?.optDouble(i, 0.0) ?: 0.0,
                    sunrise = sr?.optString(i).orEmpty().substringAfter('T').take(5),
                    sunset = ss?.optString(i).orEmpty().substringAfter('T').take(5),
                    weatherLabel = wmoToLabel(codes?.optInt(i, 0) ?: 0)
                )
            }
        }

        return LiveSolarWeather(
            cityName = cityName,
            fetchedAtIso = curTime,
            currentTempC = curTemp,
            currentHumidityPct = curHum,
            currentCloudPct = curCloud,
            currentWindKmh = curWind,
            currentGhiWm2 = curGhi,
            weatherLabel = wmoToLabel(curWmo),
            todayHourly = todayHourly,
            dailyForecast = dailyList
        )
    }

    fun wmoToLabel(code: Int): String = when (code) {
        0 -> "Clear Sky"
        1 -> "Mainly Clear"
        2 -> "Partly Cloudy"
        3 -> "Overcast"
        45, 48 -> "Fog / Mist"
        51, 53, 55 -> "Drizzle"
        61, 63, 65 -> "Rain"
        80, 81, 82 -> "Rain Showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Mixed Sky"
    }
}
