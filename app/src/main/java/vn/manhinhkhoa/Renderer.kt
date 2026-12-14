package vn.manhinhkhoa

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import java.util.Calendar
import java.util.Random

data class Options(
    val solar: Boolean = true,
    val lunar: Boolean = true,
    val note: Boolean = true,
    val reserveClock: Boolean = true,
    val holidays: Boolean = true,
    val goodHours: Boolean = false,
    val accent: Int = 0,
    val textScale: Float = 1f,
    val dim: Int = 30,
    val notes: List<String> = emptyList(),
    val events: List<String> = emptyList(),
    val photo: Bitmap? = null,
    val previewClock: String? = null
)

/** Vẽ một mẫu lên khung thiết kế rộng 390 đơn vị. */
class Renderer(private val c: Canvas, private val h: Float, private val o: Options, private val now: Calendar) {
    private val w = 390f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val d = now.get(Calendar.DAY_OF_MONTH)
    private val m = now.get(Calendar.MONTH) + 1
    private val y = now.get(Calendar.YEAR)
    private val lunar = Lunar.of(d, m, y)
    private val weekday = arrayOf("Chủ Nhật", "Thứ Hai", "Thứ Ba", "Thứ Tư", "Thứ Năm", "Thứ Sáu", "Thứ Bảy")[now.get(Calendar.DAY_OF_WEEK) - 1]
    private var top = if (o.reserveClock) 190f else 90f

    private fun col(v: Long) = v.toInt()

    private fun fill(color: Long) = fill(col(color))
    private fun fill(color: Int): Paint {
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.FILL; p.color = color
        return p
    }

    private fun bg(color: Long) = c.drawRect(0f, 0f, w, h, fill(color))

    private fun vertical(a: Long, b: Long) {
        fill(a).shader = LinearGradient(0f, 0f, 0f, h, col(a), col(b), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, p)
    }

    private fun circle(x: Float, yy: Float, r: Float, color: Long) = c.drawCircle(x, yy, r, fill(color))

    private fun box(l: Float, t: Float, r: Float, b: Float, radius: Float, color: Long) =
        c.drawRoundRect(RectF(l, t, r, b), radius, radius, fill(color))

    private fun text(s: String, x: Float, yy: Float, size: Float, color: Int, bold: Boolean = false,
                     align: Paint.Align = Paint.Align.CENTER, maxWidth: Float = 340f, scaled: Boolean = true) {
        fill(color)
        p.textSize = size * if (scaled) o.textScale else 1f
        p.typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
        p.textAlign = align
        val wide = p.measureText(s)
        if (wide > maxWidth) p.textSize = p.textSize * maxWidth / wide
        c.drawText(s, x, yy, p)
    }

    private fun accent(default: Long) = if (o.accent != 0) o.accent else col(default)

    private fun solarLine() = "$weekday, $d tháng $m"
    private fun lunarLine() = "Âm lịch ${lunar.day}/${lunar.month}${if (lunar.leap) " nhuận" else ""} · ${Lunar.canChiDay(d, m, y)}"

    /** Ngày dương và ngày âm ở phần trên, trả về vị trí ngay dưới. */
    private fun header(color: Long, sub: Long): Float {
        var yy = top + 20
        if (o.solar) { text(solarLine(), w / 2, yy, 20f, col(color), true); yy += 30 }
        if (o.lunar) { text(lunarLine(), w / 2, yy, 16f, accent(sub)); yy += 28 }
        return yy
    }

    private fun agenda(): List<String> {
        val out = ArrayList<String>()
        if (o.note) out.addAll(o.notes.filter { !it.startsWith("x ") }.map { "• $it" })
        out.addAll(o.events.map { "◦ $it" })
        if (o.holidays) holidayToday()?.let { out.add(0, "★ $it") }
        return out
    }

    private fun holidayToday(): String? {
        val s = mapOf("1/1" to "Tết Dương lịch", "14/2" to "Valentine", "8/3" to "Quốc tế Phụ nữ", "30/4" to "Ngày Giải phóng",
            "1/5" to "Quốc tế Lao động", "1/6" to "Quốc tế Thiếu nhi", "2/9" to "Quốc khánh", "20/10" to "Phụ nữ Việt Nam",
            "20/11" to "Nhà giáo Việt Nam", "25/12" to "Giáng sinh")
        val l = mapOf("1/1" to "Tết Nguyên đán", "15/1" to "Rằm tháng Giêng", "10/3" to "Giỗ Tổ Hùng Vương",
            "15/7" to "Vu Lan", "15/8" to "Trung thu", "23/12" to "Ông Công, ông Táo")
        return s["$d/$m"] ?: (if (!lunar.leap) l["${lunar.day}/${lunar.month}"] else null)
            ?: when (lunar.day) { 1 -> "Mùng 1"; 15 -> "Ngày rằm"; else -> null }
    }

    /** Thẻ ghi chú đặt từ toạ độ yy, chừa phần cuối cho cảm biến vân tay. */
    private fun noteCard(yy: Float, back: Long, color: Long) {
        val lines = agenda()
        if (lines.isEmpty()) return
        val step = 24f * o.textScale
        val n = minOf(lines.size, 6, maxOf(0, ((h - 150 - yy - 30) / step).toInt()))
        if (n == 0) return
        box(28f, yy, w - 28, yy + n * step + 22, 20f, back)
        for (i in 0 until n) text(lines[i], 46f, yy + 16 + step * i + step * 0.55f, 15f, col(color), align = Paint.Align.LEFT, maxWidth = 298f)
    }

    private fun path(color: Long, build: Path.() -> Unit) = c.drawPath(Path().apply(build), fill(color))

    private fun stars(n: Int, seed: Long, maxY: Float) {
        val r = Random(seed)
        repeat(n) { circle(r.nextFloat() * w, r.nextFloat() * maxY, 0.5f + r.nextFloat() * 1.3f, 0xCCFFFFFF) }
    }

    /** Khối cầu có đổ bóng và điểm sáng, tạo cảm giác nổi 3D. */
    private fun ball(x: Float, yy: Float, r: Float, light: Long, dark: Long) {
        fill(0x33000000)
        c.drawOval(RectF(x - r * 0.8f, yy + r * 1.05f, x + r * 0.8f, yy + r * 1.3f), p)
        fill(light).shader = RadialGradient(x - r * 0.35f, yy - r * 0.4f, r * 1.5f, col(light), col(dark), Shader.TileMode.CLAMP)
        c.drawCircle(x, yy, r, p)
        fill(0xB3FFFFFF)
        c.drawOval(RectF(x - r * 0.58f, yy - r * 0.68f, x - r * 0.12f, yy - r * 0.38f), p)
    }

    private fun glow(x: Float, yy: Float, r: Float, color: Long) {
        fill(color).shader = RadialGradient(x, yy, r, col(color), col(color) and 0x00FFFFFF, Shader.TileMode.CLAMP)
        c.drawCircle(x, yy, r, p)
    }

    private fun photo(dst: RectF) {
        val b = o.photo ?: return
        val k = maxOf(dst.width() / b.width, dst.height() / b.height)
        c.save()
        c.clipRect(dst)
        c.translate(dst.centerX() - b.width * k / 2, dst.centerY() - b.height * k / 2)
        c.scale(k, k)
        c.drawBitmap(b, 0f, 0f, fill(0xFF000000))
        c.restore()
    }

    fun draw(id: String) {
        // Ảnh riêng của người dùng thay cho tranh nền; mẫu Khung ảnh đặt ảnh vào khung.
        if (o.photo != null && id != "khunganh") {
            photo(RectF(0f, 0f, w, h))
            fill((o.dim * 255 / 100) shl 24)
            c.drawRect(0f, 0f, w, h, p)
            noteCard(header(0xFFFFFFFF, 0xFFF4D9A0) + 16, 0x99000000, 0xFFFFFFFF)
        } else scene(id)
        o.previewClock?.let { text(it, w / 2, 150f, 80f, clockColor(id), scaled = false) }
    }

    private fun clockColor(id: String): Int {
        val light = listOf("ghichu", "khunganh", "hoamai", "songbien", "ruong", "rungthong", "hoasen", "bongkeo")
        return col(if (o.photo == null && id in light) 0xFF1D2433 else 0xFFFFFFFF)
    }

    private fun scene(id: String) {
        when (id) {
            "toigian" -> {
                bg(0xFF101A33)
                circle(300f, h - 424, 46f, 0xFFF4D9A0)
                val b = h - 844
                path(0xFF26365F) { moveTo(0f, b + 560); lineTo(90f, b + 460); lineTo(170f, b + 540); lineTo(260f, b + 440); lineTo(w, b + 570); lineTo(w, h); lineTo(0f, h); close() }
                path(0xFF18254A) { moveTo(0f, b + 640); lineTo(120f, b + 540); lineTo(230f, b + 630); lineTo(310f, b + 570); lineTo(w, b + 640); lineTo(w, h); lineTo(0f, h); close() }
                path(0xFF0A1128) { moveTo(0f, b + 720); lineTo(140f, b + 650); lineTo(270f, b + 710); lineTo(w, b + 660); lineTo(w, h); lineTo(0f, h); close() }
                noteCard(header(0xFFFFFFFF, 0xFFF4D9A0) + 16, 0xB3080E22, 0xFFFFFFFF)
            }
            "lichthang" -> {
                bg(0xFF173F35)
                var yy = header(0xFFFFFFFF, 0xFFCFE6DC)
                box(20f, yy, w - 20, yy + 300, 24f, 0xFFFFFFFF)
                text("Tháng $m, $y", w / 2, yy + 32, 17f, col(0xFF15241F), true)
                listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN").forEachIndexed { i, s -> text(s, 52f + i * 48, yy + 60, 12f, col(0xFF4A5C55), true) }
                val first = now.clone() as Calendar
                first.set(Calendar.DAY_OF_MONTH, 1)
                val skip = (first.get(Calendar.DAY_OF_WEEK) + 5) % 7
                val days = now.getActualMaximum(Calendar.DAY_OF_MONTH)
                val rows = (skip + days + 6) / 7
                val rh = 222f / rows
                for (i in 1..days) {
                    val x = 52f + ((skip + i - 1) % 7) * 48
                    val t = yy + 72 + ((skip + i - 1) / 7) * rh
                    val l = Lunar.of(i, m, y)
                    if (i == d) box(x - 20, t, x + 20, t + rh - 2, 10f, 0xFFB3261E)
                    val ink = col(if (i == d) 0xFFFFFFFF else 0xFF15241F)
                    text(i.toString(), x, t + 17, 15f, ink, true, scaled = false)
                    text(if (l.day == 1 || i == 1) "${l.day}/${l.month}" else l.day.toString(), x, t + 30, 10f, ink, scaled = false)
                }
                yy += 316
                noteCard(yy, 0xFF0E2B23, 0xFFFFFFFF)
            }
            "ghichu" -> {
                bg(0xFFF3EFE6)
                val yy = header(0xFF1D2433, 0xFFB3261E)
                noteCard(yy + 14, 0xFFFFE27A, 0xFF1D2433)
            }
            "lichbloc" -> {
                bg(0xFF7C1F1C)
                val t = top
                box(30f, t, w - 30, t + 340, 18f, 0xFFFFFAF0)
                box(30f, t, w - 30, t + 24, 10f, 0xFFE0B354)
                text("THÁNG $m · $y", w / 2, t + 56, 16f, col(0xFF2A1A12), true)
                text(d.toString(), w / 2, t + 200, 150f, col(0xFFA3211B), true)
                text(weekday, w / 2, t + 240, 24f, col(0xFF2A1A12), true)
                if (o.lunar) {
                    text("Ngày ${lunar.day} tháng ${lunar.month}", w / 2, t + 280, 18f, col(0xFF2A1A12), true)
                    text("Ngày ${Lunar.canChiDay(d, m, y)} · Tháng ${Lunar.canChiMonth(lunar)}", w / 2, t + 306, 14f, col(0xFF2A1A12))
                    text("Năm ${Lunar.canChiYear(lunar.year)}", w / 2, t + 328, 14f, col(0xFF2A1A12))
                }
                noteCard(t + 356, 0x66000000, 0xFFFFFFFF)
            }
            "trangdem" -> {
                bg(0xFF000000)
                val yy = header(0xFFFFFFFF, 0xFFF1EAD2)
                val cy = yy + 120
                circle(195f, cy, 90f, 0xFF1C1C24)
                // Pha trăng theo ngày âm: các dải ngang giữa mép sáng và đường phân chia.
                val phase = (lunar.day - 1) / 29.53 * 2 * Math.PI
                var i = -90
                while (i < 90) {
                    val half = Math.sqrt((8100 - i * i).toDouble()).toFloat()
                    val edge = (Math.cos(phase) * half).toFloat()
                    fill(0xFFF1EAD2)
                    if (phase <= Math.PI) c.drawRect(195 + edge, cy + i, 195 + half, cy + i + 1.5f, p)
                    else c.drawRect(195 - half, cy + i, 195 - edge, cy + i + 1.5f, p)
                    i++
                }
                noteCard(cy + 110, 0xFF15151C, 0xFF9FE0C8)
            }
            "demtet" -> {
                bg(0xFFB3201C)
                val yy = header(0xFFFFF4D6, 0xFFFFD36B)
                val today = Lunar.jdn(d, m, y)
                var left = 0
                val k = now.clone() as Calendar
                while (left < 400) {
                    val l = Lunar.of(k.get(Calendar.DAY_OF_MONTH), k.get(Calendar.MONTH) + 1, k.get(Calendar.YEAR))
                    if (l.day == 1 && l.month == 1 && !l.leap) break
                    k.add(Calendar.DAY_OF_MONTH, 1)
                    left = Lunar.jdn(k.get(Calendar.DAY_OF_MONTH), k.get(Calendar.MONTH) + 1, k.get(Calendar.YEAR)) - today
                }
                val name = Lunar.canChiYear(Lunar.of(k.get(Calendar.DAY_OF_MONTH), k.get(Calendar.MONTH) + 1, k.get(Calendar.YEAR)).year)
                if (left == 0) text("Chúc mừng năm mới!", w / 2, yy + 130, 30f, col(0xFFFFD36B), true)
                else {
                    text("Còn", w / 2, yy + 40, 20f, col(0xFFFFF4D6), true)
                    text(left.toString(), w / 2, yy + 190, 150f, col(0xFFFFD36B), true)
                    text("ngày nữa đến Tết $name", w / 2, yy + 235, 20f, col(0xFFFFF4D6), true)
                }
                noteCard(yy + 265, 0x66000000, 0xFFFFF4D6)
            }
            "khunganh" -> {
                bg(0xFFE9E4DA)
                val t = top
                box(26f, t, w - 26, t + 450, 8f, 0xFFFFFFFF)
                val frame = RectF(40f, t + 14, w - 40, t + 364)
                if (o.photo != null) photo(frame) else {
                    c.drawRect(frame, fill(0xFFCFC8BA))
                    text("Ảnh của bạn", w / 2, t + 195, 16f, col(0xFF26221C))
                }
                if (o.solar) text(solarLine(), w / 2, t + 402, 19f, col(0xFF26221C), true)
                if (o.lunar) text(lunarLine(), w / 2, t + 430, 14f, accent(0xFF5F574A))
                noteCard(t + 466, 0xFFFFFFFF, 0xFF26221C)
            }
            "hoamai" -> {
                bg(0xFFF6ECD8)
                val yy = header(0xFF3A2412, 0xFF8A4B00)
                noteCard(yy + 8, 0xCCFFFFFF, 0xFF3A2412)
                fill(0xFF5A3418); p.style = Paint.Style.STROKE; p.strokeWidth = 9f; p.strokeCap = Paint.Cap.ROUND
                val b = h - 430
                c.drawPath(Path().apply {
                    moveTo(400f, b + 420); cubicTo(280f, b + 340, 260f, b + 230, 150f, b + 200); cubicTo(90f, b + 180, 60f, b + 100, 20f, b + 90)
                    moveTo(250f, b + 265); cubicTo(250f, b + 180, 310f, b + 140, 320f, b + 60)
                    moveTo(160f, b + 204); cubicTo(130f, b + 270, 80f, b + 290, 50f, b + 350)
                }, p)
                listOf(30 to 90, 110 to 140, 318 to 62, 285 to 130, 155 to 200, 240 to 255, 52 to 348, 100 to 285, 330 to 370).forEach { (x, fy) ->
                    for (i in 0 until 5) {
                        val a = Math.toRadians(i * 72.0)
                        circle(x + (13 * Math.sin(a)).toFloat(), b + fy - (13 * Math.cos(a)).toFloat(), 11f, 0xFFF7C531)
                    }
                    circle(x.toFloat(), b + fy, 7f, 0xFFA65A00)
                }
            }
            "tiendo" -> {
                bg(0xFF161C27)
                val yy = header(0xFFE8ECF2, 0xFFFFB293)
                val total = now.getActualMaximum(Calendar.DAY_OF_YEAR)
                val today = now.get(Calendar.DAY_OF_YEAR)
                for (i in 0 until total) circle(43f + (i % 19) * 17, yy + 10 + (i / 19) * 17, 5.5f,
                    if (i + 1 == today) 0xFFFF8A5C else if (i + 1 < today) 0xFFE8ECF2 else 0xFF3C4658)
                val after = yy + 10 + ((total + 18) / 19) * 17
                text("$y đã qua ${today * 100 / total}%", w / 2, after + 30, 22f, col(0xFFE8ECF2), true)
                text("Còn ${total - today} ngày nữa là sang năm mới", w / 2, after + 56, 15f, col(0xFFFFB293))
                noteCard(after + 72, 0xFF222B3B, 0xFFE8ECF2)
            }
            "hoangdao" -> {
                bg(0xFF1B1533)
                val yy = header(0xFFFFFFFF, 0xFFF0CD72)
                text("Giờ hoàng đạo", w / 2, yy + 24, 22f, col(0xFFF0CD72), true)
                Lunar.goodHours(d, m, y).forEachIndexed { i, (chi, time) ->
                    val x = if (i % 2 == 0) 28f else 201f
                    val t = yy + 44 + (i / 2) * 82
                    box(x, t, x + 161, t + 70, 16f, 0xFF2C2350)
                    text(chi, x + 80, t + 32, 24f, col(0xFFF0CD72), true)
                    text(time, x + 80, t + 56, 14f, col(0xFFFFFFFF))
                }
                noteCard(yy + 296, 0xFF2C2350, 0xFFFFFFFF)
            }
            "songbien" -> {
                bg(0xFFBFE3EE)
                val yy = header(0xFF0F2F3D, 0xFF0F2F3D)
                listOf(0xFF6FB8CF, 0xFF3A8EAB, 0xFF1D6280).forEachIndexed { i, color ->
                    val t = h - 320 + i * 100
                    path(color) { moveTo(0f, t); quadTo(100f, t - 60, 200f, t); quadTo(300f, t + 60, w, t - 10); lineTo(w, h); lineTo(0f, h); close() }
                }
                noteCard(yy + 10, 0xCCFFFFFF, 0xFF0F2F3D)
            }
            "ruong" -> {
                bg(0xFFCFE6E0)
                val yy = header(0xFF14301F, 0xFF14301F)
                val b = h - 560
                circle(290f, b + 120, 44f, 0xFFFFF3C4)
                path(0xFF7FA58F) { moveTo(0f, b + 230); lineTo(120f, b + 110); lineTo(220f, b + 210); lineTo(300f, b + 150); lineTo(w, b + 220); lineTo(w, h); lineTo(0f, h); close() }
                listOf(0xFFD9B44A, 0xFFB99A34, 0xFF8FA53C, 0xFF6D9140, 0xFF4F7C3C, 0xFF36652F, 0xFF234D25).forEachIndexed { i, color ->
                    val t = b + 230 + i * 46
                    val a = if (i % 2 == 1) 30f else -30f
                    path(color) { moveTo(0f, t); cubicTo(110f, t - a, 250f, t + a + 20, w, t); lineTo(w, h); lineTo(0f, h); close() }
                }
                noteCard(yy + 6, 0xCCFFFFFF, 0xFF14301F)
            }
            "rungthong" -> {
                bg(0xFFDBE6E4)
                val yy = header(0xFF10282A, 0xFF10282A)
                val r = Random(6)
                listOf(0xFF8AA6A3, 0xFF547873, 0xFF2B4D49, 0xFF14302D).forEachIndexed { row, color ->
                    val base = h - 260 + row * 100f
                    var x = -10f + row * 17
                    while (x < 420) {
                        val s = 110f + row * 30 - r.nextInt(30)
                        val bottom = base + r.nextInt(30) - 15
                        path(color) { moveTo(x, bottom - s); lineTo(x + s * 0.28f, bottom); lineTo(x - s * 0.28f, bottom); close() }
                        x += 46
                    }
                    c.drawRect(0f, base - 14, w, h, fill(color))
                }
                noteCard(yy + 6, 0xCCFFFFFF, 0xFF10282A)
            }
            "hoasen" -> {
                bg(0xFFFDEEE6)
                val yy = header(0xFF3B1F2B, 0xFF8A2E52)
                val b = h - 560
                c.drawRect(0f, b + 250, w, h, fill(0xFF1F5C5A))
                listOf(Triple(70f, 330f, 80f), Triple(320f, 300f, 60f), Triple(300f, 470f, 95f), Triple(60f, 500f, 70f)).forEach { (x, ly, rx) ->
                    fill(0xFF3F8F63)
                    c.drawOval(RectF(x - rx, b + ly - rx * 0.32f, x + rx, b + ly + rx * 0.32f), p)
                }
                listOf(-70f to 0xFFE8739A, 70f to 0xFFE8739A, -42f to 0xFFF08FB0, 42f to 0xFFF08FB0, -18f to 0xFFF7ABC5, 18f to 0xFFF7ABC5, 0f to 0xFFFBC6D8).forEach { (angle, color) ->
                    c.save()
                    c.translate(195f, b + 420)
                    c.rotate(angle)
                    path(color) { moveTo(0f, 0f); cubicTo(-36f, -40f, -30f, -100f, 0f, -132f); cubicTo(30f, -100f, 36f, -40f, 0f, 0f) }
                    c.restore()
                }
                noteCard(yy + 6, 0xCCFFFFFF, 0xFF3B1F2B)
            }
            "hoanghon" -> {
                bg(0xFF8C2F55)
                val yy = header(0xFFFFFFFF, 0xFFFFD166)
                val b = h - 560
                circle(195f, b + 250, 80f, 0xFFFFD166)
                c.drawRect(0f, b + 270, w, h, fill(0xFF5B2A55))
                for (i in 0 until 9) box(105f + i * 9, b + 290 + i * 22, 285f - i * 9, b + 296 + i * 22, 3f, 0xFFFFB45C)
                path(0xFF24102B) { moveTo(0f, b + 470); cubicTo(90f, b + 430, 140f, b + 500, 210f, h); lineTo(0f, h); close() }
                noteCard(yy + 6, 0x66000000, 0xFFFFFFFF)
            }
            "cucquang" -> {
                bg(0xFF08112B)
                stars(70, 3, h - 230)
                val b = h - 560
                fill(0x593FE0A0); p.style = Paint.Style.STROKE; p.strokeWidth = 60f
                c.drawPath(Path().apply { moveTo(-20f, b + 260); cubicTo(80f, b + 80, 160f, b + 300, 260f, b + 130); quadTo(380f, b + 120, 420f, b + 60) }, p)
                path(0xFF101D36) { moveTo(0f, b + 430); lineTo(90f, b + 320); lineTo(150f, b + 400); lineTo(250f, b + 280); lineTo(w, b + 440); lineTo(w, h); lineTo(0f, h); close() }
                path(0xFF060B18) { moveTo(0f, b + 480); cubicTo(120f, b + 440, 260f, b + 520, w, b + 470); lineTo(w, h); lineTo(0f, h); close() }
                noteCard(header(0xFFFFFFFF, 0xFF9FF0CF) + 10, 0x99000000, 0xFFFFFFFF)
            }
            "gradient" -> {
                vertical(0xFF4527A0, 0xFFD81B60)
                glow(330f, 120f, 240f, 0xCC00B8D4)
                glow(40f, h - 180, 280f, 0xCCFF9100)
                val yy = top
                text(d.toString(), 36f, yy + 140, 150f, col(0xFFFFFFFF), true, Paint.Align.LEFT)
                text("$weekday · tháng $m", 40f, yy + 180, 22f, col(0xFFFFFFFF), true, Paint.Align.LEFT)
                if (o.lunar) text(lunarLine(), 40f, yy + 212, 16f, accent(0xFFFFFFFF), align = Paint.Align.LEFT)
                noteCard(yy + 240, 0x40000000, 0xFFFFFFFF)
            }
            "bento" -> {
                bg(0xFF0F1115)
                val t = top
                box(24f, t, 190f, t + 180, 28f, 0xFFD7FF4F)
                text(weekday, 107f, t + 34, 16f, col(0xFF15180C), true, maxWidth = 150f)
                text(d.toString(), 107f, t + 132, 90f, col(0xFF15180C), true)
                text("Tháng $m", 107f, t + 162, 14f, col(0xFF15180C))
                box(200f, t, 366f, t + 180, 28f, 0xFF7C5CFF)
                text("Âm lịch", 283f, t + 34, 16f, col(0xFFFFFFFF), true)
                text(lunar.day.toString(), 283f, t + 132, 90f, col(0xFFFFFFFF), true)
                text("Tháng ${lunar.month}", 283f, t + 162, 14f, col(0xFFFFFFFF))
                box(24f, t + 190, 366f, t + 250, 22f, 0xFF1C2029)
                text("Ngày ${Lunar.canChiDay(d, m, y)} · Năm ${Lunar.canChiYear(lunar.year)}", 195f, t + 227, 15f, accent(0xFFE8ECF2), maxWidth = 310f)
                noteCard(t + 260, 0xFF1C2029, 0xFFE8ECF2)
            }
            "bongbong" -> {
                vertical(0xFF06183D, 0xFF0B4F8A)
                ball(355f, 48f, 28f, 0xFF9BE7FF, 0xFF1565C0)
                ball(55f, h - 330, 70f, 0xFFB3F5FF, 0xFF00838F)
                ball(300f, h - 250, 100f, 0xFF90CAF9, 0xFF283593)
                ball(130f, h - 170, 42f, 0xFFE1F5FE, 0xFF0277BD)
                ball(355f, h - 430, 28f, 0xFFB2EBF2, 0xFF006064)
                noteCard(header(0xFFFFFFFF, 0xFFB3F5FF) + 14, 0x73000000, 0xFFFFFFFF)
            }
            "bongkeo" -> {
                vertical(0xFFFFF1F6, 0xFFE3E7FF)
                ball(40f, 50f, 26f, 0xFFFFD1E3, 0xFFE0548B)
                ball(90f, h - 300, 80f, 0xFFFFE6A8, 0xFFF08A24)
                ball(295f, h - 280, 95f, 0xFFD9C8FF, 0xFF7048D8)
                ball(190f, h - 160, 55f, 0xFFC5F5DE, 0xFF199E72)
                ball(348f, h - 450, 30f, 0xFFBFE6FF, 0xFF2383C4)
                noteCard(header(0xFF2D1E46, 0xFF6A2C91) + 14, 0xD9FFFFFF, 0xFF2D1E46)
            }
            "hanhtinh" -> {
                bg(0xFF070A1C)
                stars(120, 11, h)
                val cy = h - 270
                ball(210f, cy, 115f, 0xFFFFC27A, 0xFF5A2350)
                fill(0xCCE9D7B0); p.style = Paint.Style.STROKE; p.strokeWidth = 10f
                c.save(); c.rotate(-18f, 210f, cy)
                c.drawArc(RectF(30f, cy - 45, 390f, cy + 45), -10f, 200f, false, p)
                c.restore()
                ball(64f, cy - 170, 24f, 0xFFE0E6F0, 0xFF3A4668)
                noteCard(header(0xFFFFFFFF, 0xFFFFC27A) + 14, 0x99141A38, 0xFFFFFFFF)
            }
            "tinhvan" -> {
                bg(0xFF0A0618)
                glow(90f, h - 420, 250f, 0x997B1FA2)
                glow(320f, h - 280, 260f, 0x991565C0)
                glow(190f, h - 130, 220f, 0x80E91E63)
                glow(300f, 140f, 160f, 0x6600BCD4)
                stars(180, 21, h)
                noteCard(header(0xFFFFFFFF, 0xFFD7B8FF) + 14, 0x80000000, 0xFFFFFFFF)
            }
            "mattroi" -> {
                bg(0xFF050816)
                stars(90, 31, h)
                val yy = header(0xFFFFFFFF, 0xFFFFD166)
                val cy = h - 280
                val colors = listOf(0xFFB0BEC5 to 0xFF455A64, 0xFFFFCC80 to 0xFFBF360C, 0xFF81D4FA to 0xFF0D47A1, 0xFFFF8A65 to 0xFF8E2410, 0xFFFFE0B2 to 0xFF8D6E63)
                val day = now.get(Calendar.DAY_OF_YEAR)
                colors.forEachIndexed { i, (light, dark) ->
                    val r = 55f + i * 32
                    fill(0x40FFFFFF); p.style = Paint.Style.STROKE; p.strokeWidth = 1f
                    c.drawCircle(195f, cy, r, p)
                    val a = day * (0.9 / (i + 1)) + i * 1.7
                    ball(195f + (r * Math.cos(a)).toFloat(), cy + (r * Math.sin(a)).toFloat(), 9f + i * 2, light, dark)
                }
                ball(195f, cy, 30f, 0xFFFFF59D, 0xFFFF6F00)
                noteCard(yy + 8, 0x99141A38, 0xFFFFFFFF)
            }
        }
    }
}
