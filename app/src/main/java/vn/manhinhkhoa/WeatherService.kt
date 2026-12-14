package vn.manhinhkhoa

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/** Thời tiết từ Open-Meteo (không cần khóa API). Người dùng chọn thành phố, app không lấy vị trí máy. */
object WeatherService {
    private const val MAX_AGE = 30 * 60 * 1000L

    private fun get(url: String): JSONObject {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 8000
        c.readTimeout = 8000
        try {
            return JSONObject(c.inputStream.bufferedReader().use { it.readText() })
        } finally {
            c.disconnect()
        }
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("weather", Context.MODE_PRIVATE)

    fun city(ctx: Context) = prefs(ctx).getString("city", "Hà Nội")!!

    /** Gọi trên luồng nền. Trả về false nếu không tìm thấy thành phố. */
    fun setCity(ctx: Context, name: String): Boolean = try {
        val q = URLEncoder.encode(name.trim(), "utf-8")
        val r = get("https://geocoding-api.open-meteo.com/v1/search?name=$q&count=1&language=vi")
            .getJSONArray("results").getJSONObject(0)
        prefs(ctx).edit().clear().putString("city", r.getString("name"))
            .putString("lat", r.getDouble("latitude").toString())
            .putString("lon", r.getDouble("longitude").toString()).apply()
        refresh(ctx, true)
        true
    } catch (e: Exception) {
        false
    }

    /** Gọi trên luồng nền. Bỏ qua nếu dữ liệu còn mới. */
    fun refresh(ctx: Context, force: Boolean = false) {
        val p = prefs(ctx)
        if (!force && System.currentTimeMillis() - p.getLong("at", 0) < MAX_AGE) return
        try {
            val lat = p.getString("lat", "21.0285")
            val lon = p.getString("lon", "105.8542")
            val j = get("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code" +
                "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=auto&forecast_days=1")
            val now = j.getJSONObject("current")
            val day = j.getJSONObject("daily")
            p.edit().putInt("temp", now.getDouble("temperature_2m").roundToInt())
                .putInt("code", now.getInt("weather_code"))
                .putInt("low", day.getJSONArray("temperature_2m_min").getDouble(0).roundToInt())
                .putInt("high", day.getJSONArray("temperature_2m_max").getDouble(0).roundToInt())
                .putInt("rain", day.getJSONArray("precipitation_probability_max").optInt(0))
                .putLong("at", System.currentTimeMillis()).apply()
        } catch (e: Exception) {
            // Mất mạng thì giữ số cũ, kèm giờ cập nhật.
        }
    }

    /** Dữ liệu đã lưu; quá 12 giờ thì coi như không có. */
    fun cached(ctx: Context): Weather? {
        val p = prefs(ctx)
        val at = p.getLong("at", 0)
        if (System.currentTimeMillis() - at > 12 * 3600 * 1000L) return null
        return Weather(city(ctx), p.getInt("temp", 0), p.getInt("code", 0), p.getInt("low", 0), p.getInt("high", 0),
            p.getInt("rain", 0), SimpleDateFormat("HH:mm", Locale.US).format(Date(at)))
    }
}
