# Screen Recorder — Handoff

## 1. Tổng quan dự án

Đây là ứng dụng Android Screen Recorder viết bằng Kotlin với Jetpack Compose.

Mục tiêu ban đầu:

- Android minimum API 26 / Android 8.
- Giao diện English, gần với mẫu Screen Recorder đã cung cấp.
- Quay màn hình thành file MP4/H.264.
- Cho phép chọn thư mục lưu bằng System Folder Picker.
- Có các lựa chọn resolution, bitrate, FPS, orientation, audio source, area và recording options.
- Điều khiển quay qua notification và floating control.

Project nằm trong thư mục `root`.

---

## 2. Cấu trúc file chính

```text
root/
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/example/screenrecorder/
│       │   ├── MainActivity.kt
│       │   └── RecordingService.kt
│       └── res/values/
│           ├── strings.xml
│           └── themes.xml
├── .github/workflows/android.yml
├── build.gradle.kts
├── gradle.properties
├── settings.gradle.kts
├── README.md
├── handoff.md
└── screen-recorder-sua-doi.txt
```

---

## 3. Công nghệ và cấu hình build

- Kotlin.
- Jetpack Compose.
- Material 3.
- Android Gradle Plugin 8.5.2.
- Kotlin 2.0.21.
- Compile SDK 35.
- Target SDK 35.
- Minimum SDK 26.
- Java/Kotlin JVM target 17.
- Gradle CI setup dùng Gradle 8.7.
- Android SDK platform 35.
- Build-tools 35.0.0.

Các dependency chính:

- `androidx.activity:activity-compose`.
- `androidx.core:core-ktx`.
- Compose BOM.
- Material 3.
- Lifecycle runtime compose.

---

## 4. Giao diện đã làm

`MainActivity.kt` hiện có màn hình cài đặt chính bằng Compose.

Các lựa chọn đã có trong UI:

### Recording Parameters

- Resolution:
  - 480p.
  - 720p.
  - 1080p.
- Video quality / bitrate:
  - 4 Mbps.
  - 8 Mbps.
  - 16 Mbps.
  - 24 Mbps.
  - 32 Mbps.
  - 64 Mbps.
  - 100 Mbps.
- Orientation:
  - Auto.
  - Portrait.
  - Landscape.
- Sound source:
  - No sound.
  - Device sound.
  - Microphone.
  - Device sound + microphone.
- Frame rate:
  - 15 fps.
  - 24 fps.
  - 30 fps.
- Area:
  - Full screen.
  - Custom area.
- Fixed frame rate switch.

### Recording Options

- Lock screen to end.
- Show touch gestures.
- Visualize navigation buttons.
- Go back to Screen Recorder.

### Save location

- Nút Choose folder.
- Sử dụng Android `OpenDocumentTree`.
- Ứng dụng xin persistable URI permission cho thư mục được chọn.

### Record

- Nút Record gọi luồng bắt đầu quay.
- Cấu hình UI được đóng gói thành `RecordingConfig` và truyền vào luồng MediaProjection/service.

---

## 5. MediaProjection và recording service

`RecordingService.kt` đã được tạo và đăng ký trong manifest dưới dạng foreground service với type `mediaProjection`.

Service hiện có các thành phần:

- `MediaProjection`.
- `VirtualDisplay`.
- `MediaRecorder`.
- MP4 container.
- H.264 video encoder.
- Tên file dạng:

```text
ScreenRecord_yyyy-MM-dd_HH-mm-ss.mp4
```

- File được tạo trong thư mục người dùng chọn bằng `DocumentsContract.createDocument`.
- `ParcelFileDescriptor` được giữ trong suốt quá trình ghi và đóng khi service dừng.
- Có cleanup cho recorder, display, projection và file descriptor.

Cấu hình đã nối vào service:

- Bitrate.
- FPS.
- Resolution mục tiêu 480p/720p/1080p.
- Sound source ở mức microphone/no sound.
- Một phần orientation và lock-screen được truyền dưới dạng extra, nhưng chưa hoàn chỉnh logic xử lý.

Kích thước hiện tại được tính theo chiều cao mục tiêu và tỷ lệ màn hình vật lý. Cần kiểm tra thêm trên thiết bị có tỷ lệ màn hình khác nhau.

---

## 6. Notification

Service tạo notification channel `screen_recording` với importance thấp.

Notification có:

- Tiêu đề Screen Recorder.
- Trạng thái Recording, Paused hoặc Starting.
- Nút Pause.
- Nút Play/Resume khi paused.
- Nút Stop.

Các action service:

```text
com.example.screenrecorder.PAUSE
com.example.screenrecorder.RESUME
com.example.screenrecorder.STOP
```

Pause/resume hiện gọi `MediaRecorder.pause()` và `MediaRecorder.resume()` nếu thiết bị/API hỗ trợ.

Stop gọi `stopSelf()`, sau đó service cố gắng stop và release MediaRecorder, VirtualDisplay, MediaProjection và file descriptor.

Timer thực tế chưa được triển khai; notification hiện chỉ hiển thị trạng thái.

---

## 7. Quyền Android đã khai báo

Trong `AndroidManifest.xml` hiện có:

- `RECORD_AUDIO`.
- `POST_NOTIFICATIONS`.
- `SYSTEM_ALERT_WINDOW`.
- `FOREGROUND_SERVICE`.
- `FOREGROUND_SERVICE_MEDIA_PROJECTION`.

Activity xin runtime microphone permission khi người dùng chọn Microphone hoặc Device sound + microphone.

MediaProjection permission được yêu cầu qua:

```kotlin
MediaProjectionManager.createScreenCaptureIntent()
```

Lưu ý: runtime notification permission chưa có luồng xin đầy đủ trong Activity. Overlay permission cũng mới chỉ khai báo, chưa có floating overlay service.

---

## 8. GitHub Actions CI

Workflow nằm tại:

```text
.github/workflows/android.yml
```

Workflow:

- Chạy khi push lên `main` hoặc `master`.
- Chạy khi có pull request.
- Có thể chạy thủ công bằng `workflow_dispatch`.
- Checkout source.
- Cài JDK 17.
- Cài Android SDK qua `android-actions/setup-android@v3`.
- Khai báo packages:
  - platform-tools.
  - platforms;android-35.
  - build-tools;35.0.0.
- Cài Gradle 8.7 bằng `gradle/actions/setup-gradle@v4`.
- Chạy:

```bash
gradle --no-daemon clean assembleDebug
```

- Upload artifact APK debug:

```text
screen-recorder-debug
```

- Upload build reports nếu có.

File `screen-recorder-sua-doi.txt` ghi lại hai thay đổi mà người dùng đã thực hiện để CI build xanh:

1. Chuyển việc cài Android SDK packages vào cấu hình `with.packages` của setup-android.
2. Đồng bộ Java/Kotlin target về Java 17 trong `app/build.gradle.kts`.

Theo ghi chú của người dùng, các thay đổi đó không sửa logic ứng dụng.

---

## 9. Kết quả thử nghiệm đã nhận được

Người dùng đã build được APK bằng GitHub Actions và cài lên điện thoại.

Kết quả:

- Màn hình và các lựa chọn hiển thị đúng mẫu.
- Có chức năng hỏi thư mục lưu.
- Khi chọn Custom area chưa có hành vi chọn vùng.
- Khi bấm Record trước bản sửa gần đây, không thấy hộp thoại xin quyền ghi màn hình.
- Ứng dụng thoát về màn hình điện thoại nhưng chưa xác định được có file quay hay không.

Đã sửa tiếp các vấn đề logic đã phát hiện:

- Sau khi chọn folder lần đầu, luồng tiếp tục sang MediaProjection thay vì dừng ở folder picker.
- Foreground service gọi `startForeground()` sớm hơn, trước khi tạo MediaRecorder/VirtualDisplay.
- Truyền cấu hình từ UI vào service.
- Thêm runtime microphone permission.
- Bổ sung xử lý file descriptor.

Chưa có báo cáo thử nghiệm sau các sửa đổi mới nhất.

---

## 10. Những phần đã hoàn thành ở mức prototype

- Project Android build được qua GitHub Actions.
- UI Compose hoạt động.
- Các dropdown và switch cơ bản hoạt động trong phiên chạy Activity.
- Chọn thư mục bằng System Folder Picker.
- MediaProjection request flow đã được nối trong code.
- Foreground recording service đã được khai báo.
- VirtualDisplay đã được tạo trong service.
- MediaRecorder MP4/H.264 đã được cấu hình.
- Notification Pause/Play/Stop đã có.
- Bitrate, FPS và resolution mục tiêu đã được truyền vào encoder.
- Microphone permission và cấu hình microphone cơ bản đã được thêm.

---

## 11. Những phần chưa hoàn thành

Đây là danh sách quan trọng nhất cho người tiếp quản.

### 11.1 Bắt buộc để hoàn thiện MVP

- Build và chạy lại sau các thay đổi mới nhất.
- Xác nhận hộp thoại MediaProjection xuất hiện.
- Xác nhận service thực sự bắt đầu.
- Xác nhận file MP4 được tạo và mở được.
- Xử lý rõ ràng các lỗi `prepare`, `start`, `stop`, thiếu dung lượng và mất quyền folder.
- Lưu URI folder bằng DataStore hoặc SharedPreferences để tồn tại sau khi app bị đóng.
- Khôi phục cấu hình khi mở lại app.
- Xin notification permission trên Android 13+.
- Kiểm tra microphone permission trên thiết bị thật.
- Xử lý projection bị hệ thống thu hồi.
- Xử lý service bị kill.
- Bổ sung timer thực tế.
- Đồng bộ state giữa Activity, Service và notification.

### 11.2 Floating control

Chưa triển khai:

- Overlay permission flow.
- Floating control trước khi quay.
- Pause-only control trong trạng thái recording.
- Resume và Stop trong trạng thái paused.
- Kéo control trên màn hình.
- Giới hạn control trong màn hình.
- Dọn view khi service dừng.
- Đảm bảo control không xuất hiện trong video.

### 11.3 Custom area

Lựa chọn Custom area hiện chỉ là UI, chưa có logic.

Cần triển khai:

- Overlay/màn hình chọn vùng.
- Khung chọn vùng.
- Kéo toàn bộ khung.
- Kéo cạnh/góc.
- Confirm/Cancel.
- Chuyển tọa độ vùng sang recording pipeline.
- Crop vùng quay.
- Xử lý orientation và display density.

MediaRecorder đơn giản có thể không đủ linh hoạt cho crop vùng; có thể cần chuyển sang MediaCodec + Surface hoặc pipeline xử lý video riêng.

### 11.4 Audio

- Microphone mới được cấu hình cơ bản.
- Device sound chưa được triển khai thật.
- Device sound + microphone chưa được mix thật.
- Cần dùng AudioPlaybackCapture trên Android 10+ khi thiết bị và ứng dụng nguồn cho phép.
- Cần xử lý giới hạn Android 8/9.
- Cần kiểm tra các ứng dụng chặn audio capture.

### 11.5 Orientation

- Giá trị orientation đã truyền nhưng chưa có logic hoàn chỉnh.
- Cần xử lý Auto/Portrait/Landscape.
- Cần xử lý xoay màn hình trong lúc quay.
- Cần kiểm tra tỷ lệ video và metadata orientation.

### 11.6 Lock screen

- Tùy chọn đã có trên UI và được truyền vào service.
- Chưa có logic hoàn chỉnh để dừng ngay khi màn hình khóa.
- Cần dùng screen/keyguard state hoặc callback phù hợp.
- Cần đảm bảo file được finalize an toàn.

### 11.7 Touch gestures

- UI switch đã có.
- Chưa có chấm touch trong video.
- Android không cung cấp trực tiếp đầy đủ touch events của ứng dụng khác cho MediaProjection thông thường.
- Có thể cần Accessibility Service hoặc overlay/input strategy, nhưng phải đánh giá quyền, chính sách Play Store và giới hạn thiết bị.

### 11.8 Visualize navigation buttons

- UI switch đã có.
- Chưa triển khai việc hiển thị prompt Home/Menu/Back.
- Không nên dùng Accessibility Service nếu không thật sự cần.

---

## 12. Vấn đề cần kiểm tra đầu tiên khi CI build xong

Thực hiện test theo thứ tự:

1. Cài APK mới, gỡ APK cũ nếu cần.
2. Mở ứng dụng.
3. Chọn `No sound`.
4. Chọn thư mục lưu.
5. Bấm Record.
6. Xác nhận hộp thoại Android cho phép ghi màn hình.
7. Kiểm tra notification Screen Recorder xuất hiện.
8. Chờ 5–10 giây.
9. Nhấn Stop trong notification.
10. Mở thư mục đã chọn.
11. Kiểm tra file MP4.
12. Mở file bằng trình phát video.
13. Thử Pause rồi Resume.
14. Thử Stop sau khi Pause.

Sau đó mới thử microphone và các bitrate/resolution khác.

Nếu không có hộp thoại MediaProjection:

- Kiểm tra Activity có gọi `createScreenCaptureIntent()` không.
- Kiểm tra callback Activity Result.
- Kiểm tra logcat nếu có thể lấy từ điện thoại.
- Kiểm tra app có đang ở trạng thái service cũ hay không.
- Gỡ app và cài lại để loại bỏ permission/state cũ.

Nếu notification không xuất hiện:

- Kiểm tra Android 13+ notification permission.
- Kiểm tra foreground service declaration.
- Kiểm tra `startForegroundService()` và `startForeground()`.
- Kiểm tra logcat.

Nếu notification xuất hiện nhưng không có file:

- Kiểm tra folder URI còn quyền truy cập không.
- Kiểm tra `DocumentsContract.createDocument()`.
- Kiểm tra `MediaRecorder.prepare()` và `start()`.
- Kiểm tra `stop()` không bị exception.
- Kiểm tra file descriptor còn mở trong suốt quá trình ghi.

---

## 13. Hướng phát triển đề xuất

### Pha 1 — ổn định full-screen recording

1. Sửa build/runtime errors.
2. Xác nhận file MP4 hợp lệ.
3. Hoàn thiện notification permission.
4. Thêm timer.
5. Thêm DataStore.
6. Hoàn thiện error handling.
7. Hoàn thiện pause/resume/stop.

### Pha 2 — audio và lifecycle

1. Microphone ổn định.
2. Device audio Android 10+.
3. Orientation.
4. Lock screen.
5. Projection callback.
6. Thiếu dung lượng và service kill.

### Pha 3 — floating overlay

1. Xin overlay permission.
2. Overlay service/view.
3. Drag behavior.
4. State-specific controls.
5. Timer.
6. Cleanup.

### Pha 4 — custom area và touch

1. Area selection overlay.
2. Coordinate conversion.
3. Crop pipeline.
4. Touch indicator feasibility.
5. Navigation visualization.
6. Test nhiều thiết bị và orientation.

---

## 14. Nguyên tắc khi tiếp tục phát triển

- Không tuyên bố tính năng hoàn thành nếu chưa build và chạy được trên thiết bị thật.
- Mỗi thay đổi logic cần được commit riêng để dễ rollback.
- Sau mỗi thay đổi nên chạy GitHub Actions.
- Ưu tiên làm full-screen recording ổn định trước custom area và touch gestures.
- Android 8–9, Android 10–12 và Android 13+ có khác biệt quan trọng về audio, notification, foreground service và MediaProjection.
- Không nhúng quyền hoặc Accessibility Service nếu chưa đánh giá ảnh hưởng đến chính sách phân phối ứng dụng.
- CI chỉ chứng minh APK compile được; không chứng minh MediaProjection, recorder, overlay hoặc audio hoạt động trên thiết bị.

---

## 15. Trạng thái hiện tại

**Trạng thái:** Prototype build được, giao diện hoạt động, recording pipeline đã được nối nhưng chưa được xác nhận end-to-end trên thiết bị sau các sửa đổi gần nhất.

**Chưa đủ điều kiện nghiệm thu MVP.**

Ưu tiên ngay lúc này:

1. Build APK mới qua GitHub Actions.
2. Kiểm tra lại MediaProjection permission.
3. Xác nhận notification.
4. Xác nhận MP4 được tạo và mở được.
5. Sửa các lỗi runtime phát sinh từ kết quả thực tế.
6. Sau đó mới triển khai floating control và custom area.


## 16. Latest continuation status

### MVP scope finalized

The project has been narrowed to a truthful full-screen recording MVP. The active supported scope is:

- Full-screen recording only.
- MP4/H.264 output.
- 480p, 720p and 1080p target resolutions.
- Selectable bitrate and frame rate.
- No sound or microphone audio.
- User-selected persistent save folder through `OpenDocumentTree`.
- MediaProjection consent flow.
- Foreground recording notification.
- Pause, resume and stop actions.
- Cleanup when recording stops or MediaProjection is revoked.

The UI no longer offers unsupported device-audio or custom-area modes. Orientation is restricted to the currently supported Auto mode. Touch gestures, navigation-button visualization and return-to-start-page behavior are visibly marked unavailable rather than presented as working features.

### Final hardening changes

The latest source changes include:

- Android 13+ typed `Parcelable` retrieval for the MediaProjection result.
- Persisted folder access validation before starting a recording.
- Pause/resume exception handling.
- Startup error logging with the `RecordingService` tag.
- Failure notification when service/recorder startup fails.
- Cleanup of incomplete output documents if recorder setup fails.
- Guarded MediaRecorder finalization.
- Projection callback handling when Android revokes capture.
- Reset of recorder, projection, pause and startup state during service cleanup.
- Foreground-service microphone declaration and dynamic microphone service type.
- Removal of the unused `SYSTEM_ALERT_WINDOW` permission.
- README updated to match the actual MVP.

### Current validation state

The latest source is considered ready for one consolidated MVP build. It has not been device-validated after the final hardening changes because this workspace cannot build/install on the user's phone.

The next build should be tested with:

- `No sound`
- `Full screen`
- `720p`
- `8 Mbps`
- `30 fps`

Acceptance sequence:

1. Build a fresh debug APK.
2. Install it and allow notification permission if requested.
3. Choose a writable folder again.
4. Tap Record and accept the Android screen-capture dialog.
5. Confirm the Screen Recorder notification remains visible.
6. Record for 5–10 seconds and press Stop.
7. Confirm the MP4 exists and plays.
8. Test Pause/Resume and Stop while paused.
9. Repeat with Microphone after granting microphone permission.

If startup fails, inspect the failure notification and logcat entries filtered by `RecordingService`. The expected failure notification includes the exception class, while logcat contains the full exception.

### Explicitly deferred after MVP

These remain outside the MVP:

- Device audio capture and audio mixing.
- Custom-area selection and cropping.
- Floating overlay controls.
- Touch indicators.
- Navigation-button visualization.
- Orientation locking and rotation metadata handling.
- Lock-screen stop policy.
- Recording timer.
- Release signing, privacy policy and Play Store production hardening.

**Current status:** Source-level MVP work finalized; one fresh build and physical-device acceptance test remain before claiming the MVP works end-to-end.
