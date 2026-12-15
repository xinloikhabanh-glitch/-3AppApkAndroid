# Touch Optimizer — Shizuku edition

App Android chạy lệnh ở quyền `adb shell` (qua Shizuku, **không cần root**) để:
- Tắt animation hệ thống → giảm cảm giác trễ UI
- Tăng `pointer_speed` → cảm ứng/con trỏ phản hồi nhanh hơn
- Giảm `long_press_timeout` → gesture nhạy hơn
- `pm trim-caches` toàn hệ thống → fix lag do đầy cache
- `am kill-all` → kill app nền giải phóng RAM

Có xin quyền `POST_NOTIFICATIONS` (Android 13+) để báo kết quả qua notification.

## Vì sao cần Shizuku

App thường (kể cả chính app này nếu không qua Shizuku) chỉ chạy trong sandbox
của chính nó — không thể tự gọi `adb` hay đổi `settings put system/global` của
máy. Shizuku khởi một tiến trình chạy ở quyền `adb shell` (hoặc root nếu máy đã
root), rồi cho app xin quyền giao tiếp với tiến trình đó qua Binder. Đây là
cách hợp lệ, không cần cấp quyền ADB thủ công mỗi lần mở app, đúng cơ chế mà
Brevent/các app tối ưu tương tự dùng.

Code theo đúng kiến trúc UserService hiện tại của Shizuku API 13 (không dùng
`Shizuku.newProcess` cũ đã bị loại bỏ vì lý do bảo mật):
- `IUserService.aidl` — interface Binder
- `UserService.kt` — phần code THỰC SỰ chạy ở quyền shell (do Shizuku khởi tiến
  trình và nạp class này bằng reflection)
- `ShizukuHelper.kt` — xin quyền + bind service từ phía app chính
- `OptimizeCommands.kt` — các lệnh `adb shell` cụ thể
- `MainActivity.kt` — UI + xin quyền notification

## Setup trên máy (một lần)

1. Cài app **Shizuku** từ Play Store hoặc GitHub (`RikkaApps/Shizuku`).
2. Khởi động Shizuku bằng 1 trong 2 cách:
   - **Không cần PC**: Android 11+, trong app Shizuku chọn "Khởi động qua gỡ lỗi không dây"
     (Wireless debugging), làm theo hướng dẫn ghép cặp với Developer Options.
   - **Có PC**: bật USB debugging, cắm cáp, chạy:
     ```
     adb shell sh /sdcard/Android/data/moe.shizuku.privileged.api/start.sh
     ```
     (chỉ cần làm lại sau mỗi lần reboot máy, trừ khi dùng mode không dây ở trên
     hoặc máy đã root — lúc đó Shizuku tự khởi bằng root).
3. Cài Touch Optimizer, mở app → bấm "Cấp quyền Shizuku" → chọn Allow trên
   dialog Shizuku hiện ra.

## Build project này

Project đã viết đầy đủ Gradle + Kotlin, nhưng **mình không build được file
.apk tại đây** — sandbox này không có Android SDK và cũng không có quyền tải
SDK từ `dl.google.com` (mạng bị chặn ở gói Free). Cách build:

### Cách 1 — Android Studio (khuyên dùng)
1. Mở Android Studio → "Open" → chọn thư mục `TouchOptimizer/`.
2. Để Android Studio tự sync Gradle (nó sẽ tự tạo `gradlew`/`gradlew.bat` nếu
   thiếu, và tự tải SDK components cần thiết).
3. `Build > Build Bundle(s) / APK(s) > Build APK(s)`.
4. File `.apk` nằm ở `app/build/outputs/apk/debug/app-debug.apk`.

### Cách 2 — command line (nếu đã có Android SDK cài sẵn)
```bash
export ANDROID_HOME=/path/to/Android/Sdk
cd TouchOptimizer
gradle wrapper          # sinh gradlew nếu thư mục thiếu gradlew.bat/gradlew
./gradlew assembleDebug
```

## Lưu ý quan trọng

- `settings put` / `pm trim-caches` / `am kill-all` là các lệnh ADB **tài
  liệu hoá công khai**, không phải API ẩn — an toàn, không gây brick máy.
- Một số OEM (MIUI, ColorOS, OneUI...) giới hạn thêm quyền cho `adb shell`
  (App Ops "Install via USB", "Modify system settings" phải bật tay trong
  Settings trước, tuỳ hãng) — nếu lệnh trả về `ERR(1)` hay tương tự, đó là do
  hãng chặn thêm, không phải bug của app.
- Tăng `pointer_speed` ảnh hưởng rõ nhất với chuột/trackpad/S-Pen; trên màn
  cảm ứng thường thì tác dụng thực tế nhỏ hơn so với marketing hay nói — lệnh
  tắt animation mới là cái tạo khác biệt "đỡ lag" rõ nhất.
