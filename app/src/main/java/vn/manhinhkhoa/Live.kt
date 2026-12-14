package vn.manhinhkhoa

import android.app.Presentation
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import android.view.View
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONObject
import java.io.File
import java.util.Calendar

/** Hình nền động vẽ bằng Canvas, khoảng 30 khung hình mỗi giây khi đang hiện. */
class CanvasWallpaper : WallpaperService() {
    override fun onCreateEngine(): Engine = CanvasEngine()

    private inner class CanvasEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private val store by lazy { Store(applicationContext) }
        private var options = Options()
        private var template = "d_bongbong"
        private var shown = false
        private val frame = Runnable { drawFrame() }

        private fun reload() {
            options = store.options(live = true)
            template = store.template
        }

        /** Tải thời tiết ở luồng nền rồi vẽ lại. */
        private fun updateWeather() {
            val app = applicationContext
            Thread {
                WeatherService.refresh(app)
                handler.post { if (shown) { reload(); drawFrame() } }
            }.start()
        }

        override fun onVisibilityChanged(visible: Boolean) {
            shown = visible
            handler.removeCallbacks(frame)
            if (visible) { reload(); drawFrame(); updateWeather() }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            reload()
            drawFrame()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            shown = false
            handler.removeCallbacks(frame)
            super.onSurfaceDestroyed(holder)
        }

        private fun drawFrame() {
            handler.removeCallbacks(frame)
            val holder = surfaceHolder
            var canvas: Canvas? = null
            try {
                canvas = holder.lockHardwareCanvas()
                if (canvas != null) {
                    val scale = canvas.width / 390f
                    canvas.scale(scale, scale)
                    val seconds = (SystemClock.uptimeMillis() % 3_600_000L) / 1000f
                    Renderer(canvas, canvas.height / scale, options, Calendar.getInstance(), seconds).draw(template)
                }
            } catch (e: Exception) {
                // Bề mặt vừa bị hủy, chờ lần vẽ sau.
            } finally {
                if (canvas != null) try { holder.unlockCanvasAndPost(canvas) } catch (e: Exception) {}
            }
            // Mẫu tĩnh chỉ cần vẽ lại thưa; có đồng hồ thì vẽ mỗi giây.
            val delay = when {
                template.startsWith("d_") -> 33L
                options.custom && options.widgets.any { it.on && it.id == "clock" } -> 1000L
                else -> 60_000L
            }
            if (shown) handler.postDelayed(frame, delay)
        }
    }
}

object Html {
    fun file(ctx: Context) = File(ctx.filesDir, "wallpaper.html")

    fun read(ctx: Context): String {
        val own = file(ctx)
        return if (own.exists()) own.readText() else ctx.assets.open("mau.html").bufferedReader().readText()
    }

    /** Dữ liệu lịch và ghi chú mà trang HTML đọc được qua window.lich. */
    fun data(ctx: Context): String {
        val now = Calendar.getInstance()
        val d = now.get(Calendar.DAY_OF_MONTH)
        val m = now.get(Calendar.MONTH) + 1
        val y = now.get(Calendar.YEAR)
        val l = Lunar.of(d, m, y)
        val o = Store(ctx).options()
        return JSONObject()
            .put("ngay", d).put("thang", m).put("nam", y)
            .put("ngayAm", l.day).put("thangAm", l.month).put("namAm", Lunar.canChiYear(l.year))
            .put("canChiNgay", Lunar.canChiDay(d, m, y))
            .put("thoiTiet", o.weather?.let {
                JSONObject().put("thanhPho", it.city).put("nhietDo", it.temp).put("moTa", it.text).put("thap", it.low).put("cao", it.high).put("mua", it.rain)
            } ?: JSONObject.NULL)
            .put("ghiChu", org.json.JSONArray(o.notes.filter { !it.startsWith("x ") } + o.events))
            .toString()
    }
}

/** Hình nền HTML: WebView vẽ lên một màn hình ảo gắn vào bề mặt hình nền. */
class HtmlWallpaper : WallpaperService() {
    override fun onCreateEngine(): Engine = HtmlEngine()

    private inner class HtmlEngine : Engine() {
        private var display: VirtualDisplay? = null
        private var presentation: Presentation? = null
        private var web: WebView? = null
        private var loaded = ""

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            release()
            try {
                val manager = getSystemService(DisplayManager::class.java)
                val virtual = manager.createVirtualDisplay("html", width, height, resources.displayMetrics.densityDpi,
                    holder.surface, DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY) ?: return
                display = virtual
                val screen = object : Presentation(this@HtmlWallpaper, virtual.display) {
                    override fun onCreate(savedInstanceState: Bundle?) {
                        super.onCreate(savedInstanceState)
                        val view = WebView(context)
                        view.settings.javaScriptEnabled = true
                        view.settings.allowFileAccess = false
                        view.settings.allowContentAccess = false
                        view.settings.blockNetworkLoads = true
                        view.setBackgroundColor(Color.BLACK)
                        view.webViewClient = object : WebViewClient() {
                            override fun onPageFinished(v: WebView, url: String) = push()
                            override fun shouldOverrideUrlLoading(v: WebView, url: String) = true
                        }
                        web = view
                        setContentView(view)
                        load()
                    }
                }
                presentation = screen
                screen.show()
            } catch (e: Exception) {
                release()
                val canvas = holder.lockCanvas() ?: return
                canvas.drawColor(Color.BLACK)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 40f; textAlign = Paint.Align.CENTER }
                canvas.drawText("Máy này không chạy được HTML động", width / 2f, height / 2f, paint)
                holder.unlockCanvasAndPost(canvas)
            }
        }

        private fun load() {
            loaded = Html.read(applicationContext)
            web?.loadDataWithBaseURL("https://manhinhkhoa.local/", loaded, "text/html", "utf-8", null)
        }

        private fun push() {
            web?.evaluateJavascript("window.lich=${Html.data(applicationContext)};window.dispatchEvent(new Event('lich'));", null)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            val view = web ?: return
            if (visible) {
                view.visibility = View.VISIBLE
                view.onResume()
                if (Html.read(applicationContext) != loaded) load() else push()
                val app = applicationContext
                Thread {
                    WeatherService.refresh(app)
                    Handler(Looper.getMainLooper()).post { push() }
                }.start()
            } else {
                view.onPause()
                view.visibility = View.INVISIBLE
            }
        }

        private fun release() {
            web?.destroy()
            web = null
            try { presentation?.dismiss() } catch (e: Exception) {}
            presentation = null
            display?.release()
            display = null
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            release()
            super.onSurfaceDestroyed(holder)
        }
    }
}
