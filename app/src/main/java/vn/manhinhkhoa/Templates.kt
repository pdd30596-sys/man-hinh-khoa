package vn.manhinhkhoa

data class Template(val id: String, val name: String, val cat: String)

val CATEGORIES = listOf("Tất cả", "Lịch", "Thiên nhiên", "Hiện đại", "Bong bóng 3D", "Vũ trụ", "Tết", "Khác")

val TEMPLATES = listOf(
    Template("toigian", "Tối giản", "Lịch"), Template("lichthang", "Lịch tháng", "Lịch"),
    Template("ghichu", "Ghi chú", "Khác"), Template("lichbloc", "Lịch bloc", "Lịch"),
    Template("trangdem", "Trăng đêm", "Vũ trụ"), Template("demtet", "Đếm ngược Tết", "Tết"),
    Template("khunganh", "Khung ảnh", "Khác"), Template("hoamai", "Hoa mai", "Tết"),
    Template("tiendo", "Tiến độ năm", "Lịch"), Template("hoangdao", "Giờ hoàng đạo", "Lịch"),
    Template("songbien", "Sóng biển", "Thiên nhiên"), Template("ruong", "Ruộng bậc thang", "Thiên nhiên"),
    Template("rungthong", "Rừng thông", "Thiên nhiên"), Template("hoasen", "Hoa sen", "Thiên nhiên"),
    Template("hoanghon", "Hoàng hôn", "Thiên nhiên"), Template("cucquang", "Cực quang", "Thiên nhiên"),
    Template("gradient", "Sắc màu", "Hiện đại"), Template("bento", "Ô ghép", "Hiện đại"),
    Template("bongbong", "Bong bóng xanh", "Bong bóng 3D"), Template("bongkeo", "Bong bóng kẹo", "Bong bóng 3D"),
    Template("hanhtinh", "Hành tinh", "Vũ trụ"), Template("tinhvan", "Tinh vân", "Vũ trụ"),
    Template("mattroi", "Hệ mặt trời", "Vũ trụ")
)
