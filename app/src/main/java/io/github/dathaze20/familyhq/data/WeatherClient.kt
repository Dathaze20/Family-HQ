package io.github.dathaze20.familyhq.data

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Today's weather, reduced to what getting dressed needs. Temperatures in Fahrenheit. */
data class Weather(
    val nowF: Double,
    val highF: Double,
    val lowF: Double,
    val code: Int,
    val isDay: Boolean,
    val rainChance: Int,
    val fetchedAt: Long,
) {
    val sky get() = WeatherRules.sky(code)
    val emoji get() = WeatherRules.emoji(sky, isDay)
    /** How it feels right now (46° is Cold, not Freezing); the clothes still plan for the day's low. */
    val feel get() = WeatherRules.feel(nowF)
    val laterFeel get() = WeatherRules.feel(lowF).takeIf { lowF < nowF - 5 && it != feel }
    val outfit get() = WeatherRules.outfit(lowF, sky, rainChance)

    /** The sentence the app reads out loud. */
    fun spoken(): String {
        val clothes = outfit.joinToString(", ") { it.second.lowercase() }
        val skyWords = when (sky) {
            WeatherRules.Sky.SUN -> "sunny"
            WeatherRules.Sky.PARTLY -> "a little cloudy"
            WeatherRules.Sky.CLOUD -> "cloudy"
            WeatherRules.Sky.FOG -> "foggy"
            WeatherRules.Sky.RAIN -> "rainy"
            WeatherRules.Sky.SNOW -> "snowy"
            WeatherRules.Sky.STORM -> "stormy"
        }
        val later = laterFeel?.let { " Later it gets ${it.lowercase()}." } ?: ""
        return "Right now it's ${feel.lowercase()} and $skyWords, ${nowF.toInt()} degrees.$later Wear: $clothes."
    }
}

data class Place(val name: String, val latitude: Double, val longitude: Double)

/**
 * Open-Meteo: free, no account and no key, so there is nothing to set up or pay for.
 * Blocking calls; run them on Dispatchers.IO.
 */
object WeatherClient {

    fun findPlace(query: String): Place? {
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        val json = get("https://geocoding-api.open-meteo.com/v1/search?name=$q&count=1&language=en&format=json")
        val first = JSONObject(json).optJSONArray("results")?.optJSONObject(0) ?: return null
        val label = listOf(first.optString("name"), first.optString("admin1"))
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(", ")
        return Place(label, first.getDouble("latitude"), first.getDouble("longitude"))
    }

    fun today(lat: Double, lon: Double): Weather {
        val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,weather_code,is_day" +
            "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
            "&temperature_unit=fahrenheit&timezone=auto&forecast_days=1"
        val o = JSONObject(get(url))
        val cur = o.getJSONObject("current")
        val daily = o.getJSONObject("daily")
        return Weather(
            nowF = cur.getDouble("temperature_2m"),
            highF = daily.getJSONArray("temperature_2m_max").getDouble(0),
            lowF = daily.getJSONArray("temperature_2m_min").getDouble(0),
            code = cur.getInt("weather_code"),
            isDay = cur.optInt("is_day", 1) == 1,
            rainChance = daily.optJSONArray("precipitation_probability_max")?.optInt(0, 0) ?: 0,
            fetchedAt = System.currentTimeMillis(),
        )
    }

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 10_000
        c.setRequestProperty("User-Agent", "FamilyHQ")
        try {
            if (c.responseCode !in 200..299) error("Weather service said ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }
}
