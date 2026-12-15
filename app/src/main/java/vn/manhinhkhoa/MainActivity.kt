package vn.manhinhkhoa

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.SystemClock
import android.graphics.Canvas
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import java.util.Calendar

private const val BLUE = 0xFF2946C4.toInt()
private const val INK = 0xFF161B2C.toInt()
private const val GREY = 0xFF4B5268.toInt()
private const val PAGE = 0xFFF6F7FB.toInt()
private const val PICK_PHOTO = 1
private const val ASK_CALENDAR = 2
private const val PICK_HTML = 3

class MainActivity : Activity() {
    private lateinit var store: Store
    private var screen = "home"
    private var preview = ""
    private var category = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        screen = savedInstanceState?.getString("screen") ?: "home"
        preview = savedInstanceState?.getString("preview") ?: store.template
        if (savedInstanceState == null) receiveShared(intent)
        Wallpaper.schedule(this)
        show(screen)
        loadWeather()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receiveShared(intent)
        show(screen)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("screen", screen)
        outState.putString("preview", preview)
    }

    /** Nhận ghi chú được Chia sẻ từ Keep, Samsung Notes hoặc ứng dụng khác. */
    private fun receiveShared(intent: Intent) {
        if (intent.action != Intent.ACTION_SEND) return
        val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
        store.addNote(text)
        screen = "notes"
        toast("Đã thêm ghi chú")
        refresh()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when (screen) {
            "home" -> super.onBackPressed()
            "detail" -> show("templates")
            else -> show("home")
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    /** Cập nhật hình nền đang dùng sau khi đổi ghi chú hoặc cài đặt. */
    private fun refresh() {
        if (store.applied) Wallpaper.apply(this)
    }

    private fun loadWeather() {
        Thread {
            WeatherService.refresh(applicationContext)
            runOnUiThread { if (!isDestroyed && screen == "layout") show(screen) }
        }.start()
    }

    private fun round(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }

    private fun LinearLayout.add(v: View, width: Int = MATCH_PARENT, height: Int = WRAP_CONTENT, top: Int = 12): View {
        addView(v, LinearLayout.LayoutParams(width, height).apply { topMargin = dp(top); gravity = Gravity.CENTER_HORIZONTAL })
        return v
    }

    private fun label(s: String, size: Float = 15f, color: Int = INK, bold: Boolean = false) = TextView(this).apply {
        text = s; textSize = size; setTextColor(color)
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
    }

    private fun button(s: String, primary: Boolean = false, action: () -> Unit) = Button(this).apply {
        text = s; isAllCaps = false; textSize = 15f; stateListAnimator = null
        setTextColor(if (primary) Color.WHITE else BLUE)
        background = round(if (primary) BLUE else Color.WHITE, 16)
        minimumHeight = dp(52)
        setOnClickListener { action() }
    }

    private var cached: Options? = null

    private fun thumbnail(id: String, widthDp: Int, clock: Boolean = true, photo: Boolean = true): ImageView {
        val base = cached ?: store.options().also { cached = it }
        var options = if (clock) base.copy(previewClock = now(), liveClock = true) else base
        if (!photo) options = options.copy(photo = null)
        val (sw, sh) = Wallpaper.screenSize(this)
        val w = dp(widthDp)
        val h = w * sh / sw
        return ImageView(this).apply {
            setImageBitmap(Wallpaper.render(id, w, h, options))
            background = round(Color.BLACK, widthDp / 10)
            clipToOutline = true
            layoutParams = LinearLayout.LayoutParams(w, h)
        }
    }

    private fun now() = Calendar.getInstance().let { "%02d:%02d".format(it.get(Calendar.HOUR_OF_DAY), it.get(Calendar.MINUTE)) }

    private fun check(body: LinearLayout, title: String, key: String, default: Boolean, onChange: (Boolean) -> Unit = {}) {
        body.add(CheckBox(this).apply {
            text = title; textSize = 15f; setTextColor(INK); minHeight = dp(48)
            isChecked = store.flag(key, default)
            setOnCheckedChangeListener { _, v -> store.setFlag(key, v); onChange(v); refresh() }
        }, top = 2)
    }

    private fun slider(body: LinearLayout, title: String, key: String, default: Int, min: Int, max: Int) {
        body.add(label(title, 14f, INK, true))
        body.add(SeekBar(this).apply {
            this.max = max - min
            progress = store.number(key, default) - min
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {}
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar) { store.setNumber(key, s.progress + min); refresh(); show(screen) }
            })
        }, top = 4)
    }

    private fun chooseTarget(title: String, choices: List<Pair<String, Int>>, onPick: (Int) -> Unit) {
        AlertDialog.Builder(this).setTitle(title)
            .setItems(choices.map { it.first }.toTypedArray()) { _, i -> onPick(choices[i].second) }
            .setNegativeButton("Hủy", null).show()
    }

    private fun apply() {
        if (store.needsLive(preview)) {
            store.template = preview
            startLive(CanvasWallpaper::class.java)
            return
        }
        chooseTarget("Đặt hình nền cho", listOf("Màn hình khóa" to LOCK, "Màn hình chính" to HOME, "Cả hai màn hình" to BOTH)) { target ->
            store.template = preview
            store.target = target
            toast(if (Wallpaper.apply(this)) "Đã đặt hình nền" else "Không đặt được hình nền")
            show(screen)
        }
    }

    private fun startLive(service: Class<*>) {
        // Android không cho đặt hình nền động chỉ riêng màn hình khóa.
        chooseTarget("Đặt hình nền động cho", listOf("Chỉ màn hình chính" to HOME, "Màn hình chính và khóa" to BOTH)) { target ->
            try {
                Wallpaper.startLive(this, service, target == BOTH)
                toast(if (target == BOTH) "Ở màn hình tiếp theo, chọn cả hai màn hình" else "Ở màn hình tiếp theo, chọn màn hình chính")
            } catch (e: Exception) {
                toast("Máy không mở được màn hình hình nền động")
            }
        }
    }

    /** Ảnh xem trước chuyển động cho mẫu động. */
    private fun animated(id: String): View {
        val options = store.options(now())
        return object : View(this) {
            override fun onDraw(canvas: Canvas) {
                val scale = width / 390f
                canvas.scale(scale, scale)
                val seconds = (SystemClock.uptimeMillis() % 3_600_000L) / 1000f
                Renderer(canvas, height / scale, options, Calendar.getInstance(), seconds).draw(id)
                postInvalidateDelayed(33)
            }
        }
    }

    private var scroller: ScrollView? = null

    private fun show(name: String) {
        val keep = if (name == screen) scroller?.scrollY ?: 0 else 0
        screen = name
        cached = null
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(16), dp(20), dp(24)) }
        when (name) {
            "home" -> home(body)
            "templates" -> templates(body)
            "detail" -> detail(body)
            "edit" -> edit(body)
            "notes" -> notes(body)
            "settings" -> settings(body)
            "html" -> html(body)
            "layout" -> layout(body)
        }
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(PAGE) }
        val scroll = ScrollView(this).apply { addView(body) }
        scroller = scroll
        scroll.post { scroll.scrollTo(0, keep) }
        root.addView(scroll, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        val nav = LinearLayout(this).apply { setBackgroundColor(Color.WHITE); setPadding(dp(8), dp(6), dp(8), dp(6)) }
        listOf("home" to "Trang chủ", "templates" to "Mẫu", "notes" to "Ghi chú", "settings" to "Cài đặt").forEach { (key, title) ->
            val selected = key == name
            nav.addView(button(title) { show(key) }.apply {
                textSize = 13f
                setTextColor(if (selected) BLUE else GREY)
                background = round(if (selected) 0xFFE2E7FB.toInt() else Color.WHITE, 16)
            }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        }
        root.addView(nav)
        setContentView(root)
    }

    private fun home(body: LinearLayout) {
        val c = Calendar.getInstance()
        val d = c.get(Calendar.DAY_OF_MONTH)
        val m = c.get(Calendar.MONTH) + 1
        val l = Lunar.of(d, m, c.get(Calendar.YEAR))
        body.add(label("Màn Hình Khóa", 26f, INK, true), top = 0)
        body.add(label("Ngày $d/$m · Âm lịch ${l.day}/${l.month}", 13f, GREY), top = 2)

        // Thẻ lớn: mẫu đang chọn và nút áp dụng.
        val current = TEMPLATES.firstOrNull { it.id == store.template } ?: TEMPLATES.first()
        val hero = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(18))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFF1B2350.toInt(), 0xFF5B3A8E.toInt()))
                .apply { cornerRadius = dp(28).toFloat() }
        }
        val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        info.addView(label(if (store.applied) "ĐANG DÙNG" else "ĐANG CHỌN", 12f, 0xFFC3CBF5.toInt()))
        info.addView(label(current.name, 22f, Color.WHITE, true))
        info.addView(button("Áp dụng") { preview = current.id; apply() },
            LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = dp(12) })
        hero.addView(info, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        hero.addView(thumbnail(current.id, 104).apply {
            rotation = 4f
            setOnClickListener { preview = current.id; show("detail") }
            contentDescription = current.name
        })
        body.add(hero, top = 14)

        val quick = LinearLayout(this)
        listOf(
            listOf("✎", "Tùy biến", "edit"), listOf("▦", "Sắp xếp", "layout"),
            listOf("</>", "HTML động", "html"), listOf("☑", "Ghi chú", "notes")
        ).forEachIndexed { i, (icon, title, target) ->
            val tints = intArrayOf(0xFFE4E9FF.toInt(), 0xFFFFE9D6.toInt(), 0xFFDFF5EA.toInt(), 0xFFFFF3C4.toInt())
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setOnClickListener { show(target) }
                contentDescription = title
            }
            item.addView(label(icon, 20f).apply { gravity = Gravity.CENTER; background = round(tints[i], 20) },
                LinearLayout.LayoutParams(dp(56), dp(56)))
            item.addView(label(title, 12f).apply { gravity = Gravity.CENTER })
            quick.addView(item, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        }
        body.add(quick, top = 18)

        for (name in listOf("Động", "Thiên nhiên", "Vũ trụ", "Bong bóng 3D", "Hiện đại", "Lịch", "Tết")) {
            val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            head.addView(label(name, 17f, INK, true), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            head.addView(label("Xem tất cả", 13f, BLUE).apply {
                setPadding(dp(8), dp(12), 0, dp(12))
                setOnClickListener { category = CATEGORIES.indexOf(name); show("templates") }
            })
            body.add(head, top = 10)
            val row = LinearLayout(this)
            TEMPLATES.filter { it.cat == name }.forEach { t ->
                val item = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setOnClickListener { preview = t.id; show("detail") }
                    contentDescription = t.name
                }
                item.addView(thumbnail(t.id, 108, photo = false))
                item.addView(label(t.name, 12f).apply { maxLines = 1 }, LinearLayout.LayoutParams(dp(108), WRAP_CONTENT))
                row.addView(item, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginEnd = dp(10) })
            }
            body.add(HorizontalScrollView(this).apply { addView(row); isHorizontalScrollBarEnabled = false }, top = 0)
        }
    }

    private fun templates(body: LinearLayout) {
        body.add(label("Chọn mẫu", 24f, INK, true))
        body.add(button("Hình nền HTML động") { show("html") })
        val chips = LinearLayout(this)
        CATEGORIES.forEachIndexed { i, title ->
            chips.addView(button(title, i == category) { category = i; show("templates") }, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginEnd = dp(8) })
        }
        body.add(HorizontalScrollView(this).apply { addView(chips); isHorizontalScrollBarEnabled = false })
        val widthDp = (resources.displayMetrics.widthPixels / resources.displayMetrics.density).toInt()
        val cell = (widthDp - 40) / 3
        val grid = GridLayout(this).apply { columnCount = 3 }
        TEMPLATES.filter { category == 0 || it.cat == CATEGORIES[category] }.forEach { t ->
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                val image = thumbnail(t.id, cell - 10, photo = false)
                addView(image)
                addView(label(t.name, 12f).apply { gravity = Gravity.CENTER; maxLines = 1 }, LinearLayout.LayoutParams(dp(cell - 8), WRAP_CONTENT))
                setOnClickListener { preview = t.id; show("detail") }
                contentDescription = t.name
            }
            grid.addView(item, GridLayout.LayoutParams().apply { width = dp(cell); bottomMargin = dp(14) })
        }
        body.add(grid)
    }

    private fun detail(body: LinearLayout) {
        val i = TEMPLATES.indexOfFirst { it.id == preview }.coerceAtLeast(0)
        val row = LinearLayout(this)
        listOf("Quay lại" to { show("templates") },
            "Trước" to { preview = TEMPLATES[(i + TEMPLATES.size - 1) % TEMPLATES.size].id; show("detail") },
            "Sau" to { preview = TEMPLATES[(i + 1) % TEMPLATES.size].id; show("detail") }).forEach { (title, action) ->
            row.addView(button(title, false, action), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginEnd = dp(6) })
        }
        body.add(row, top = 0)
        body.add(label(TEMPLATES[i].name, 18f, INK, true).apply { gravity = Gravity.CENTER })
        val moving = store.needsLive(preview)
        val image = thumbnail(preview, 250)
        val size = image.layoutParams
        body.add(if (moving) animated(preview) else image, size.width, size.height)
        body.add(button(if (moving) "Đặt làm hình nền động" else "Đặt làm hình nền", true) { apply() })
        body.add(button("Tùy biến") { store.template = preview; show("edit") })
    }

    private fun edit(body: LinearLayout) {
        body.add(label("Tùy biến", 24f, INK, true))
        body.add(button("Sắp xếp lịch, đồng hồ, thời tiết") { show("layout") })
        val image = thumbnail(store.template, 160)
        body.add(image, image.layoutParams.width, image.layoutParams.height)
        body.add(button("Chọn ảnh nền từ máy") {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), PICK_PHOTO)
        })
        if (store.hasPhoto) body.add(button("Bỏ ảnh, dùng tranh của mẫu") { store.removePhoto(); refresh(); show("edit") })
        check(body, "Lịch dương", "solar", true) { show("edit") }
        check(body, "Lịch âm và can chi", "lunar", true) { show("edit") }
        check(body, "Ghi chú", "note", true) { show("edit") }
        check(body, "Chừa chỗ cho đồng hồ Samsung", "reserveClock", true) { show("edit") }
        body.add(label("Màu chữ ngày âm", 14f, INK, true))
        val colors = LinearLayout(this)
        listOf(0, 0xFFF4D9A0.toInt(), 0xFF7FE0C0.toInt(), 0xFFFF8A80.toInt(), 0xFF82B1FF.toInt()).forEach { color ->
            val selected = store.number("accent", 0) == color
            colors.addView(button(if (color == 0) "Gốc" else if (selected) "✓" else "") { store.setNumber("accent", color); refresh(); show("edit") }.apply {
                if (color != 0) { background = round(color, 16); setTextColor(INK) } else if (selected) text = "Gốc ✓"
                contentDescription = "Màu chữ"
            }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginEnd = dp(6) })
        }
        body.add(colors)
        slider(body, "Cỡ chữ", "textScale", 100, 80, 130)
        slider(body, "Độ tối ảnh nền", "dim", 30, 0, 80)
    }

    private fun html(body: LinearLayout) {
        body.add(label("HTML động", 24f, INK, true))
        val own = Html.file(this).exists()
        body.add(label(if (own) "Đang dùng file HTML của bạn." else "Đang dùng trang mẫu có sẵn.", 15f, INK, true))
        body.add(label("Chọn một file .html chứa sẵn cả CSS và JavaScript, dưới 2 MB. Trang không được tải gì từ mạng. " +
            "Muốn hiện lịch, hãy nghe sự kiện 'lich' rồi đọc window.lich (ngay, thang, ngayAm, thangAm, canChiNgay, ghiChu).", 13f, GREY))
        body.add(button("Chọn file HTML") {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/html"), PICK_HTML)
        })
        if (own) body.add(button("Dùng lại trang mẫu") { Html.file(this).delete(); show("html") })
        body.add(button("Đặt làm hình nền động", true) { startLive(HtmlWallpaper::class.java) })
    }

    /** Màn hình xem trước cho phép chạm và kéo từng khối. */
    private inner class Editor(private val onPick: (String) -> Unit) : View(this@MainActivity) {
        private var options = store.options(now(), true)
        private var renderer: Renderer? = null
        private var designHeight = 844f
        private var dragging: Widget? = null
        private var dx = 0f
        private var dy = 0f

        override fun onDraw(canvas: Canvas) {
            val scale = width / 390f
            canvas.scale(scale, scale)
            designHeight = height / scale
            renderer = Renderer(canvas, designHeight, options, Calendar.getInstance()).also { it.draw(store.template) }
        }

        override fun onTouchEvent(e: MotionEvent): Boolean {
            val scale = width / 390f
            val x = e.x / scale
            val y = e.y / scale
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    // Khối vẽ sau nằm trên nên được chọn trước.
                    val hit = renderer?.bounds?.entries?.toList()?.lastOrNull { it.value.contains(x, y) } ?: return false
                    val widget = options.widgets.first { it.id == hit.key }
                    dragging = widget
                    dx = x - widget.x
                    dy = y - widget.y * designHeight
                    parent.requestDisallowInterceptTouchEvent(true)
                }
                MotionEvent.ACTION_MOVE -> {
                    val old = dragging ?: return false
                    var nx = (x - dx).coerceIn(40f, 350f)
                    if (kotlin.math.abs(nx - 195f) < 8f) nx = 195f // hút vào giữa
                    val moved = old.copy(x = nx, y = ((y - dy) / designHeight).coerceIn(0.02f, 0.9f))
                    dragging = moved
                    options = options.copy(widgets = options.widgets.map { if (it.id == moved.id) moved else it })
                    invalidate()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    dragging?.let { store.save(it); onPick(it.id) }
                    dragging = null
                }
            }
            return true
        }
    }

    private var selected = "clock"

    private fun layout(body: LinearLayout) {
        body.add(label("Sắp xếp màn hình", 24f, INK, true), top = 0)
        body.add(CheckBox(this).apply {
            text = "Bố cục tự do"; textSize = 15f; setTextColor(INK); minHeight = dp(48)
            isChecked = store.custom
            setOnCheckedChangeListener { _, v -> store.custom = v; refresh(); show("layout") }
        })
        if (!store.custom) {
            body.add(label("Bật để tự đặt đồng hồ, lịch, thời tiết và ghi chú vào vị trí bất kỳ. Tranh nền của mẫu vẫn giữ nguyên.", 14f, GREY))
            return
        }
        body.add(label("Chạm giữ một khối rồi kéo. Số giờ mờ phía trên là đồng hồ Samsung, app không tắt được nó.", 13f, GREY), top = 4)
        val (sw, sh) = Wallpaper.screenSize(this)
        val width = dp(280)
        body.add(Editor { if (selected != it) { selected = it; show("layout") } else refresh() }, width, width * sh / sw)

        val chips = LinearLayout(this)
        WIDGET_NAMES.forEach { (id, name) ->
            chips.addView(button(name, id == selected) { selected = id; show("layout") },
                LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginEnd = dp(8) })
        }
        body.add(HorizontalScrollView(this).apply { addView(chips); isHorizontalScrollBarEnabled = false })

        val widget = store.widgets().first { it.id == selected }
        body.add(CheckBox(this).apply {
            text = "Hiện ${WIDGET_NAMES[selected]}"; textSize = 15f; setTextColor(INK); minHeight = dp(48)
            isChecked = widget.on
            setOnCheckedChangeListener { _, v -> store.save(widget.copy(on = v)); refresh(); show("layout") }
        })
        body.add(label("Kích thước", 14f, INK, true))
        body.add(SeekBar(this).apply {
            max = 90
            progress = widget.size - 60
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {}
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar) {
                    store.save(store.widgets().first { it.id == selected }.copy(size = s.progress + 60)); refresh(); show("layout")
                }
            })
        }, top = 4)

        if (selected == "clock") {
            val styles = LinearLayout(this)
            CLOCK_STYLES.forEachIndexed { i, name ->
                styles.addView(button(name, i == store.number("clockStyle", 0)) { store.setNumber("clockStyle", i); show("layout") }
                    .apply { textSize = 13f }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginEnd = dp(6) })
            }
            body.add(styles)
        }
        if (selected == "weather") {
            val input = EditText(this).apply { hint = "Tên thành phố"; setText(WeatherService.city(this@MainActivity)); setSingleLine() }
            body.add(input)
            body.add(button("Đổi thành phố và tải lại") {
                val name = input.text.toString()
                if (name.isNotBlank()) Thread {
                    val ok = WeatherService.setCity(applicationContext, name)
                    runOnUiThread { if (!isDestroyed) { toast(if (ok) "Đã cập nhật thời tiết" else "Không tải được, kiểm tra tên và mạng"); show(screen) } }
                }.start()
            })
            body.add(label("Dữ liệu thời tiết: Open-Meteo.com", 12f, GREY), top = 4)
        }
        body.add(button("Về vị trí mặc định") { store.resetWidgets(); refresh(); show("layout") })
        val live = store.needsLive(store.template)
        body.add(button(if (live) "Đặt làm hình nền động" else "Đặt làm hình nền", true) { preview = store.template; apply() })
    }

    private fun notes(body: LinearLayout) {
        body.add(label("Ghi chú", 24f, INK, true))
        body.add(label("Việc chưa xong sẽ hiện trên màn hình khóa. Từ Keep hoặc Samsung Notes, bấm Chia sẻ rồi chọn Màn Hình Khóa.", 13f, GREY), top = 4)
        val input = EditText(this).apply { hint = "Nhập việc mới" }
        body.add(input)
        body.add(button("Thêm ghi chú", true) {
            if (input.text.isNotBlank()) { store.addNote(input.text.toString()); refresh(); show("notes") }
        })
        store.notes.forEachIndexed { i, line ->
            val done = line.startsWith("x ")
            val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; background = round(Color.WHITE, 14); setPadding(dp(8), dp(4), dp(4), dp(4)) }
            val box = CheckBox(this).apply {
                text = line.removePrefix("x "); textSize = 15f; setTextColor(if (done) GREY else INK); isChecked = done
                if (done) paintFlags = paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                setOnCheckedChangeListener { _, v ->
                    store.notes = store.notes.toMutableList().also { it[i] = if (v) "x " + line.removePrefix("x ") else line.removePrefix("x ") }
                    refresh(); show("notes")
                }
            }
            row.addView(box, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            row.addView(button("Xóa") { store.notes = store.notes.toMutableList().also { it.removeAt(i) }; refresh(); show("notes") })
            body.add(row, top = 8)
        }
    }

    private fun settings(body: LinearLayout) {
        body.add(label("Cài đặt", 24f, INK, true))
        body.add(label("Hình nền", 14f, INK, true))
        check(body, "Tự cập nhật mỗi ngày", "auto", true) { Wallpaper.schedule(this) }
        check(body, "Đổi mẫu mỗi ngày", "rotate", false)
        check(body, "Màn hình chính chỉ dùng tranh nền (không chữ)", "homeClean", true)
        body.add(label("Lịch và nhắc việc", 14f, INK, true))
        check(body, "Hiện ngày lễ, rằm, mùng 1", "holidays", true)
        check(body, "Hiện sự kiện hôm nay từ lịch điện thoại", "calendar", false) { on ->
            if (on && checkSelfPermission(Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED)
                requestPermissions(arrayOf(Manifest.permission.READ_CALENDAR), ASK_CALENDAR)
        }
        body.add(label("Phiên bản 1.0", 13f, GREY))
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != ASK_CALENDAR) return
        if (grantResults.firstOrNull() != PackageManager.PERMISSION_GRANTED) store.setFlag("calendar", false)
        refresh()
        show(screen)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data ?: return
        if (resultCode != RESULT_OK) return
        if (requestCode == PICK_HTML) {
            try {
                val bytes = contentResolver.openInputStream(uri)!!.use { it.readNBytesCompat(2_000_001) }
                if (bytes.size > 2_000_000) toast("File lớn hơn 2 MB") else Html.file(this).writeBytes(bytes)
            } catch (e: Exception) {
                toast("Không đọc được file")
            }
            show("html")
            return
        }
        if (requestCode != PICK_PHOTO) return
        try { store.savePhoto(uri) } catch (e: Exception) { toast("Không đọc được ảnh") }
        refresh()
        show("edit")
    }
}

/** InputStream.readNBytes chỉ có từ Android 13, nên tự đọc có giới hạn. */
private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (out.size() < limit) {
        val n = read(buffer, 0, minOf(buffer.size, limit - out.size()))
        if (n < 0) break
        out.write(buffer, 0, n)
    }
    return out.toByteArray()
}
