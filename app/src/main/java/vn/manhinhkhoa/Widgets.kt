package vn.manhinhkhoa

/** Một khối đặt tự do: x là tâm ngang (0..390), y là mép trên theo tỉ lệ chiều cao, size tính theo %. */
data class Widget(val id: String, val on: Boolean, val x: Float, val y: Float, val size: Int)

val WIDGET_NAMES = linkedMapOf(
    "clock" to "Đồng hồ", "date" to "Ngày dương và âm", "month" to "Lịch tháng",
    "weather" to "Thời tiết", "note" to "Ghi chú"
)

val DEFAULT_WIDGETS = listOf(
    Widget("clock", true, 195f, 0.21f, 100), Widget("date", true, 195f, 0.46f, 100),
    Widget("month", false, 195f, 0.46f, 100), Widget("weather", true, 195f, 0.57f, 100),
    Widget("note", true, 195f, 0.71f, 100)
)

val CLOCK_STYLES = listOf("Số ngang", "Số xếp chồng", "Đồng hồ kim")

data class Weather(val city: String, val temp: Int, val code: Int, val low: Int, val high: Int, val rain: Int, val updated: String) {
    /** Mô tả theo mã thời tiết WMO. */
    val text: String
        get() = when (code) {
            0 -> "Trời quang"
            1, 2 -> "Ít mây"
            3 -> "Nhiều mây"
            45, 48 -> "Sương mù"
            in 51..57 -> "Mưa phùn"
            in 61..67 -> "Mưa"
            in 71..77 -> "Tuyết"
            in 80..86 -> "Mưa rào"
            in 95..99 -> "Dông"
            else -> "Không rõ"
        }
}
