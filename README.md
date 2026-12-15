# Touch Optimizer — Shizuku edition

App Android chạy lệnh ở quyền `adb shell` (qua Shizuku, **không cần root**) để:
- ⚡ **Tối ưu nhanh** — chạy cả 5 lệnh tối ưu bên dưới trong 1 lần bấm
- Tắt animation hệ thống → giảm cảm giác trễ UI
- Tăng `pointer_speed` → cảm ứng/con trỏ phản hồi nhanh hơn
- Giảm `long_press_timeout` → gesture nhạy hơn
- `pm trim-caches` toàn hệ thống → fix lag do đầy cache
- `am kill-all` → kill app nền giải phóng RAM
- Khôi phục từng phần hoặc **toàn bộ** về mặc định gốc
- Xem RAM trống (`/proc/meminfo`) và đếm số tiến trình nền đang chạy
- Mở thẳng Shizuku Manager từ trong app để kiểm tra/cấp quyền

Có xin quyền `POST_NOTIFICATIONS` (Android 13+) để báo kết quả qua notification.

### Về việc "đã cấp quyền mà app vẫn báo chưa có"

Bản đầu chỉ kiểm tra trạng thái Shizuku **một lần duy nhất lúc mở app**
(`onCreate`), nên nếu bạn cấp quyền từ bên trong Shizuku Manager rồi quay lại,
hoặc Shizuku bị khởi động lại, màn hình vẫn hiện trạng thái cũ. Đã sửa: app giờ
nghe trực tiếp sự kiện "binder sống/chết" của Shizuku và tự refresh mỗi khi
quay lại màn hình (`onResume`), nên trạng thái luôn đúng ngay lập tức.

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

## Build APK

### Cách 1 — GitHub Actions (tự động, không cần cài gì)
Repo này có sẵn workflow `.github/workflows/build-apk.yml`: mỗi lần push lên
`main`/`master` (hoặc chạy tay qua tab **Actions → Build APK → Run workflow**),
GitHub tự cài JDK 17 + Android SDK + Gradle rồi build `assembleDebug`.
Lấy file `.apk` ở tab **Actions** → chọn lần chạy mới nhất → mục **Artifacts**
→ tải `touch-optimizer-debug-apk`.

### Cách 2 — Android Studio (build trên máy)
1. Mở Android Studio → "Open" → chọn thư mục repo này.
2. Để Android Studio tự sync Gradle (nó tự tạo `gradlew`/`gradlew.bat` nếu
   thiếu, và tự tải SDK components cần thiết).
3. `Build > Build Bundle(s) / APK(s) > Build APK(s)`.
4. File `.apk` nằm ở `app/build/outputs/apk/debug/app-debug.apk`.

### Cách 3 — command line (nếu đã có Android SDK + Gradle cài sẵn)
```bash
export ANDROID_HOME=/path/to/Android/Sdk
gradle assembleDebug          # repo chưa có gradlew (xem ghi chú bên dưới)
```

> **Ghi chú:** repo này chưa kèm `gradlew`/`gradlew.bat`/`gradle-wrapper.jar`
> vì môi trường tạo project không tải được file wrapper từ
> `services.gradle.org` (mạng bị chặn). Mở project bằng Android Studio một
> lần sẽ tự sinh lại các file này, hoặc chạy `gradle wrapper --gradle-version 8.7`
> nếu máy bạn đã có Gradle cài sẵn. Workflow GitHub Actions không bị ảnh hưởng
> vì nó dùng Gradle do action tự cài, không qua `gradlew`.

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
