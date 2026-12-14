package vn.manhinhkhoa

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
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

    private fun thumbnail(id: String, widthDp: Int, clock: Boolean = true): ImageView {
        val (sw, sh) = Wallpaper.screenSize(this)
        val w = dp(widthDp)
        val h = w * sh / sw
        return ImageView(this).apply {
            setImageBitmap(Wallpaper.render(id, w, h, store.options(if (clock) now() else null)))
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

    private fun apply() {
        store.template = preview
        toast(if (Wallpaper.apply(this)) "Đã đặt làm hình nền khóa" else "Không đặt được hình nền")
        show(screen)
    }

    private fun show(name: String) {
        screen = name
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(16), dp(20), dp(24)) }
        when (name) {
            "home" -> home(body)
            "templates" -> templates(body)
            "detail" -> detail(body)
            "edit" -> edit(body)
            "notes" -> notes(body)
            "settings" -> settings(body)
        }
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(PAGE) }
        root.addView(ScrollView(this).apply { addView(body) }, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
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
        val y = c.get(Calendar.YEAR)
        val l = Lunar.of(d, m, y)
        body.add(label("Màn Hình Khóa", 24f, INK, true))
        body.add(label("Ngày $d/$m · Âm lịch ${l.day}/${l.month} · Ngày ${Lunar.canChiDay(d, m, y)}", 14f, GREY), top = 4)
        val current = thumbnail(store.template, 200)
        body.add(current, current.layoutParams.width, current.layoutParams.height)
        val name = TEMPLATES.firstOrNull { it.id == store.template }?.name ?: ""
        body.add(label((if (store.applied) "Đang dùng: " else "Đang chọn: ") + name, 14f, INK, true).apply { gravity = Gravity.CENTER })
        body.add(button("Đặt làm hình nền khóa", true) { preview = store.template; apply() })
        body.add(button("Tùy biến") { show("edit") })
        body.add(button("Đổi mẫu khác") { show("templates") })
    }

    private fun templates(body: LinearLayout) {
        body.add(label("Chọn mẫu", 24f, INK, true))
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
                val image = thumbnail(t.id, cell - 10)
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
        val image = thumbnail(preview, 250)
        body.add(image, image.layoutParams.width, image.layoutParams.height)
        body.add(button("Đặt làm hình nền khóa", true) { apply() })
        body.add(button("Tùy biến") { store.template = preview; show("edit") })
    }

    private fun edit(body: LinearLayout) {
        body.add(label("Tùy biến", 24f, INK, true))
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
        check(body, "Đặt cả cho màn hình chính", "alsoHome", false)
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
        if (requestCode != PICK_PHOTO || resultCode != RESULT_OK) return
        try { store.savePhoto(uri) } catch (e: Exception) { toast("Không đọc được ảnh") }
        refresh()
        show("edit")
    }
}
