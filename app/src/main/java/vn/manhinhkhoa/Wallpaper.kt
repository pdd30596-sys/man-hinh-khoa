package vn.manhinhkhoa

import android.app.Activity
import android.app.AlarmManager
import android.app.PendingIntent
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.hardware.display.DisplayManager
import android.view.Display
import java.util.Calendar
import kotlin.math.roundToInt

object Wallpaper {
    fun render(id: String, width: Int, height: Int, options: Options): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val scale = width / 390f
        canvas.scale(scale, scale)
        Renderer(canvas, height / scale, options, Calendar.getInstance()).draw(id)
        return bitmap
    }

    /** Kích thước thật của màn hình theo chiều dọc. */
    fun screenSize(ctx: Context): Pair<Int, Int> {
        val mode = ctx.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY).mode
        return minOf(mode.physicalWidth, mode.physicalHeight) to maxOf(mode.physicalWidth, mode.physicalHeight)
    }

    fun apply(ctx: Context): Boolean {
        val store = Store(ctx)
        return try {
            val (w, h) = screenSize(ctx)
            val bitmap = render(store.template, w.coerceAtMost(1440), (h * w.coerceAtMost(1440).toFloat() / w).roundToInt(), store.options())
            val manager = WallpaperManager.getInstance(ctx)
            val target = store.target
            // Đặt màn hình chính trước để màn hình khóa đang có không bị ghi đè.
            if (target and HOME != 0) {
                // Màn hình chính có nhiều biểu tượng, nên mặc định chỉ dùng tranh nền.
                val home = if (!store.flag("homeClean", true)) bitmap else render(store.template, bitmap.width, bitmap.height,
                    store.options().copy(custom = true, widgets = emptyList()))
                manager.setBitmap(home, null, true, WallpaperManager.FLAG_SYSTEM)
            }
            if (target and LOCK != 0) manager.setBitmap(bitmap, null, true, WallpaperManager.FLAG_LOCK)
            store.applied = true
            schedule(ctx)
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Mở màn hình hệ thống để người dùng xác nhận hình nền động. */
    fun startLive(activity: Activity, service: Class<*>, clearLock: Boolean) {
        // Gỡ ảnh khóa riêng để hình nền động hiện được ở màn hình khóa.
        if (clearLock) try { WallpaperManager.getInstance(activity).clear(WallpaperManager.FLAG_LOCK) } catch (e: Exception) {}
        Store(activity).applied = false
        activity.startActivity(Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
            .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, ComponentName(activity, service)))
    }

    /** Hẹn làm mới sau 0 giờ. Android có thể trễ vài phút để tiết kiệm pin. */
    fun schedule(ctx: Context) {
        val intent = PendingIntent.getBroadcast(ctx, 1, Intent(ctx, RefreshReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val alarms = ctx.getSystemService(AlarmManager::class.java)
        alarms.cancel(intent)
        if (!Store(ctx).flag("auto", true)) return
        val next = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 1); set(Calendar.SECOND, 0)
        }
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.timeInMillis, intent)
    }
}

class RefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val store = Store(app)
        if (!store.applied || !store.flag("auto", true)) return
        val result = goAsync()
        Thread {
            try {
                WeatherService.refresh(app)
                val today = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
                if (store.flag("rotate", false) && store.number("rotatedOn", -1) != today) {
                    val still = TEMPLATES.filter { !it.id.startsWith("d_") }
                    val i = still.indexOfFirst { it.id == store.template }
                    store.template = still[(i + 1) % still.size].id
                    store.setNumber("rotatedOn", today)
                }
                Wallpaper.apply(app)
            } finally {
                result.finish()
            }
        }.start()
    }
}
