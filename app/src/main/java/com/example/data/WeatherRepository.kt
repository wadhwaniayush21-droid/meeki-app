package com.example.data

import com.example.core.BleProtocol
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

data class LiveWeatherResult(
    val city: String,
    val tempC: Int,
    val condition: String,
    val latitude: Double,
    val longitude: Double
)

class WeatherRepository {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    suspend fun fetchByCity(cityQuery: String): Result<LiveWeatherResult> = withContext(Dispatchers.IO) {
        val cleanQuery = BleProtocol.sanitizeAscii(cityQuery).ifBlank {
            return@withContext Result.failure(IllegalArgumentException("Enter a city name"))
        }
        try {
            val encoded = URLEncoder.encode(cleanQuery, "UTF-8")
            val geoUrl = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=en&format=json"
            val geoBody = executeGet(geoUrl)
            val geoJson = JSONObject(geoBody)
            val results = geoJson.optJSONArray("results")
            if (results == null || results.length() == 0) {
                return@withContext Result.failure(IllegalStateException("City not found: $cleanQuery"))
            }
            val first = results.getJSONObject(0)
            val resolvedName = BleProtocol.sanitizeAscii(first.optString("name", cleanQuery))
                .ifBlank { cleanQuery }
            val lat = first.getDouble("latitude")
            val lon = first.getDouble("longitude")
            fetchByCoordinates(lat, lon, resolvedName)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchByCoordinates(
        latitude: Double,
        longitude: Double,
        labelOverride: String = "Local"
    ): Result<LiveWeatherResult> = withContext(Dispatchers.IO) {
        try {
            val forecastUrl =
                "https://api.open-meteo.com/v1/forecast?latitude=$latitude&longitude=$longitude&current=temperature_2m,weather_code&timezone=auto"
            val body = executeGet(forecastUrl)
            val json = JSONObject(body)
            val current = json.getJSONObject("current")
            val tempC = current.getDouble("temperature_2m").roundToInt()
            val code = current.optInt("weather_code", 0)
            val cond = BleProtocol.wmoCodeToCondition(code)
            Result.success(
                LiveWeatherResult(
                    city = BleProtocol.sanitizeAscii(labelOverride).ifBlank { "Local" },
                    tempC = tempC,
                    condition = cond,
                    latitude = latitude,
                    longitude = longitude
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun executeGet(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Weather request failed (${response.code})")
            }
            return response.body?.string() ?: throw IllegalStateException("Empty weather response")
        }
    }
}
