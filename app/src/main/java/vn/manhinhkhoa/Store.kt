package vn.manhinhkhoa

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.provider.CalendarContract
import java.io.File
import java.util.Calendar

const val LOCK = 1
const val HOME = 2
const val BOTH = 3

class Store(private val ctx: Context) {
    val prefs = ctx.getSharedPreferences("app", Context.MODE_PRIVATE)
    private val photoFile = File(ctx.filesDir, "photo")

    var template: String
        get() = prefs.getString("template", "toigian")!!
        set(v) = prefs.edit().putString("template", v).apply()

    /** Người dùng đã bấm đặt hình nền ít nhất một lần. */
    var applied: Boolean
        get() = prefs.getBoolean("applied", false)
        set(v) = prefs.edit().putBoolean("applied", v).apply()

    /** Mỗi dòng là một việc; dòng bắt đầu bằng "x " là đã xong. */
    var notes: List<String>
        get() = prefs.getString("notes", "")!!.split("\n").filter { it.isNotBlank() }
        set(v) = prefs.edit().putString("notes", v.joinToString("\n")).apply()

    fun addNote(text: String) {
        val clean = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        notes = notes + clean.joinToString(" ").take(120)
    }

    fun flag(key: String, default: Boolean) = prefs.getBoolean(key, default)
    fun setFlag(key: String, v: Boolean) = prefs.edit().putBoolean(key, v).apply()
    fun number(key: String, default: Int) = prefs.getInt(key, default)
    fun setNumber(key: String, v: Int) = prefs.edit().putInt(key, v).apply()

    /** Nơi đặt hình nền tĩnh: LOCK, HOME hoặc BOTH. */
    var target: Int
        get() = number("target", LOCK)
        set(v) = setNumber("target", v)

    var custom: Boolean
        get() = flag("custom", false)
        set(v) = setFlag("custom", v)

    fun widgets(): List<Widget> = DEFAULT_WIDGETS.map {
        Widget(it.id, flag("w_${it.id}_on", it.on), prefs.getFloat("w_${it.id}_x", it.x),
            prefs.getFloat("w_${it.id}_y", it.y), number("w_${it.id}_size", it.size))
    }

    fun save(w: Widget) = prefs.edit().putBoolean("w_${w.id}_on", w.on).putFloat("w_${w.id}_x", w.x)
        .putFloat("w_${w.id}_y", w.y).putInt("w_${w.id}_size", w.size).apply()

    fun resetWidgets() = DEFAULT_WIDGETS.forEach { save(it) }

    /** Đồng hồ và thời tiết phải vẽ lại liên tục nên cần hình nền động. */
    fun needsLive(id: String) = id.startsWith("d_") ||
        (custom && widgets().any { it.on && (it.id == "clock" || it.id == "weather") })

    val hasPhoto get() = photoFile.exists()
    fun removePhoto() { photoFile.delete() }
    fun savePhoto(uri: Uri) {
        ctx.contentResolver.openInputStream(uri)?.use { input -> photoFile.outputStream().use { input.copyTo(it) } }
    }

    private fun loadPhoto(): Bitmap? {
        if (!photoFile.exists()) return null
        return try {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(photoFile)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val long = maxOf(info.size.width, info.size.height)
                if (long > 3200) decoder.setTargetSampleSize(long / 3200 + 1)
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun todayEvents(): List<String> {
        if (!flag("calendar", false) ||
            ctx.checkSelfPermission(Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) return emptyList()
        val start = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0) }.timeInMillis
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, start)
            ContentUris.appendId(it, start + 24L * 3600 * 1000 - 1000)
        }.build()
        val out = ArrayList<String>()
        try {
            ctx.contentResolver.query(uri, arrayOf(CalendarContract.Instances.TITLE), null, null, CalendarContract.Instances.BEGIN)?.use {
                while (it.moveToNext() && out.size < 4) it.getString(0)?.let { t -> out.add(t) }
            }
        } catch (e: Exception) {
            return emptyList()
        }
        return out
    }

    fun options(previewClock: String? = null, live: Boolean = false) = Options(
        solar = flag("solar", true),
        lunar = flag("lunar", true),
        note = flag("note", true),
        reserveClock = flag("reserveClock", true),
        holidays = flag("holidays", true),
        accent = number("accent", 0),
        textScale = number("textScale", 100) / 100f,
        dim = number("dim", 30),
        notes = notes,
        events = todayEvents(),
        photo = loadPhoto(),
        previewClock = previewClock,
        custom = custom,
        widgets = widgets(),
        clockStyle = number("clockStyle", 0),
        liveClock = live || previewClock != null,
        weather = WeatherService.cached(ctx)
    )
}
