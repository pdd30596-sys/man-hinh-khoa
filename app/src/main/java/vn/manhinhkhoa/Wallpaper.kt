package vn.manhinhkhoa

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.WallpaperManager
import android.content.BroadcastReceiver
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
            val which = WallpaperManager.FLAG_LOCK or (if (store.flag("alsoHome", false)) WallpaperManager.FLAG_SYSTEM else 0)
            WallpaperManager.getInstance(ctx).setBitmap(bitmap, null, true, which)
            store.applied = true
            schedule(ctx)
            true
        } catch (e: Exception) {
            false
        }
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
                val today = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
                if (store.flag("rotate", false) && store.number("rotatedOn", -1) != today) {
                    val i = TEMPLATES.indexOfFirst { it.id == store.template }
                    store.template = TEMPLATES[(i + 1) % TEMPLATES.size].id
                    store.setNumber("rotatedOn", today)
                }
                Wallpaper.apply(app)
            } finally {
                result.finish()
            }
        }.start()
    }
}
