# Màn Hình Khóa

Ứng dụng Android đặt hình nền khóa có lịch dương, lịch âm, ghi chú và 31 mẫu giao diện (8 mẫu động), kèm hình nền HTML động, bố cục kéo thả và thời tiết (Open-Meteo).

## Build trên GitHub
1. Đẩy toàn bộ mã này lên nhánh `main` (kể cả thư mục `.github`).
2. Mở tab **Actions**, chờ "Build APK release" chạy xong.
3. Tải `ManHinhKhoa.apk` ở mục **Releases**.

## Khóa ký (để cài đè bản mới không phải gỡ)
Nếu không đặt, APK được ký bằng khóa debug tạm, mỗi lần build một khóa khác nên phải gỡ app cũ trước khi cài.

    keytool -genkeypair -keystore release.jks -alias mhk -keyalg RSA -keysize 2048 -validity 10000
    base64 -w0 release.jks

Vào Settings > Secrets and variables > Actions, tạo `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` (`mhk`).
Không commit file `.jks`.
