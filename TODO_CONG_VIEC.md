# Danh sách công việc cần thực hiện — FocusFlow (Nhóm 3 người)

Tài liệu này tổng hợp **những gì đã có sẵn trong khung** và **các việc từng thành viên cần làm tiếp** để hoàn thiện đồ án giữa kỳ.

---

## 0. Việc chung cả nhóm cần làm ngay
- [ ] Kéo code nhánh `main` về mở trên Android Studio, đổi **Gradle JDK** sang JDK 17/21 (nếu IDE đang dùng Java 25) và bấm **Sync + Run** thành công trên máy ảo hoặc điện thoại.
- [ ] Thống nhất 3 nhánh Git riêng:
  - Thành viên 1: `feat/pomodoro` (chỉ sửa trong `feature_pomodoro/`, thêm file âm thanh vào `res/raw/` nếu cần)
  - Thành viên 2: `feat/habits` (chỉ sửa trong `feature_habits/`)
  - Thành viên 3: `feat/stats-settings` (chỉ sửa trong `feature_stats/` và `feature_settings/`)
- [ ] Không tự ý sửa cấu trúc bảng trong `core/data/local/Entities.kt` khi chưa báo cả nhóm (nếu có sửa DB phải tăng `version` hoặc gỡ app cài lại).

---

## 1. Thành viên 1 — Focus Engine (`feature_pomodoro/`)

### Đã có sẵn trong khung
- Màn hình `PomodoroScreen.kt`: chọn 3 chế độ (*Tập trung / Nghỉ ngắn / Nghỉ dài*), vòng tròn tiến trình `Canvas`, nút Bắt đầu / Tạm dừng / Đặt lại, chọn thói quen gắn với phiên, chọn loại White Noise + âm lượng lưu DataStore.
- `PomodoroViewModel.kt`: đếm ngược khi app đang mở và tự lưu `PomodoroSessionEntity` khi hết giờ.
- `PomodoroTimerService.kt`: khung `Service` đã khai báo sẵn trong `AndroidManifest.xml`.

### Việc cần thực hiện tiếp
- [ ] **Hoàn thiện chạy nền bằng Foreground Service (`PomodoroTimerService.kt`):**
  - Chuyển bộ đếm coroutine từ ViewModel vào `PomodoroTimerService` (hoặc đồng bộ 2 chiều qua `StateFlow`/binder) để khi thoát app hoặc khóa màn hình đồng hồ vẫn chạy chính xác.
  - Cập nhật Notification đếm ngược mỗi giây (`MM:SS` + tên chế độ đang chạy).
  - Thêm nút **Tạm dừng / Tiếp tục** và **Dừng** trực tiếp trên thanh Notification bằng `PendingIntent`.
- [ ] **Phát âm thanh nền White Noise (`MediaPlayer`):**
  - Thêm 2–3 file `.mp3`/`.ogg` nhẹ (tiếng mưa, quán cà phê, rừng cây) vào `app/src/main/res/raw/`.
  - Khi bấm Bắt đầu (và đã chọn âm thanh khác `NONE`), dùng `MediaPlayer` phát lặp (`isLooping = true`), chỉnh âm lượng theo `ambientVolume`, tự dừng khi Pause/Reset/Hết giờ và giải phóng (`release()`) đúng vòng đời.
- [ ] **Chuông & Rung báo hết giờ:**
  - Khi đồng hồ về `00:00`, rung máy (`Vibrator` / `VibratorManager`), phát âm báo nhẹ và bắn Notification thông báo hoàn thành phiên.
- [ ] **Làm mượt giao diện Pomodoro:**
  - Hiển thị tên thói quen đang chọn rõ ràng dưới đồng hồ, hoặc thêm hiệu ứng chuyển màu / gradient cho vòng tròn `Canvas`.

---

## 2. Thành viên 2 — Habit System (`feature_habits/`)

### Đã có sẵn trong khung
- Màn hình `HabitsScreen.kt`: thanh Lịch tuần 7 ngày, tìm kiếm theo tên, lọc (*Tất cả / Chưa xong / Đã xong*), thêm/sửa/xóa thói quen (tên, mô tả, màu, ngày lặp `T2..CN`), xác nhận khi xóa.
- `StreakCalculator.kt` + `StreakCalculatorTest.kt`: tính `currentStreak` và `bestStreak` kèm 3 unit test mẫu.
- `HabitReminderReceiver.kt`: đã có sẵn khung `BroadcastReceiver` hiển thị Notification kèm nút **"Đã hoàn thành"** ghi thẳng vào Room.

### Việc cần thực hiện tiếp
- [ ] **Đặt giờ nhắc nhở theo từng thói quen (`AlarmManager`):**
  - Trong `HabitFormDialog` (`HabitsScreen.kt`), bổ sung `Switch` bật/tắt nhắc nhở và `TimePicker` (hoặc `TimePickerDialog`) chọn `reminderHour` / `reminderMinute`.
  - Tạo class `HabitReminderScheduler` dùng `AlarmManager` để đặt lịch khi lưu thói quen (`upsertHabit`) và hủy lịch khi tắt nhắc nhở hoặc xóa thói quen (`deleteHabit`).
  - Xử lý xin/kiểm tra quyền `SCHEDULE_EXACT_ALARM` trên Android 12+ (hoặc fallback `setAndAllowWhileIdle` nếu chưa cấp quyền exact alarm).
- [ ] **Kiểm thử luồng tick nhanh trên Notification:**
  - Test bấm nút **"Đã hoàn thành"** ngay trên thanh Notification của `HabitReminderReceiver` để xác nhận tự động lưu `HabitLogEntity` cho ngày hôm nay và hủy Notification.
- [ ] **Chọn Icon & Huy hiệu Streak:**
  - Thêm bộ chọn Icon (`iconKey`: sách, code, nước, chạy bộ, thiền, ngôi sao...) trong `HabitFormDialog` và hiển thị icon lên `HabitCard`.
  - Hiển thị huy hiệu cột mốc khi đạt `3`, `7`, `21`, `30` ngày liên tiếp.
- [ ] **Bổ sung Unit Test:**
  - Viết thêm test trong `StreakCalculatorTest.kt` cho các trường hợp biên (qua tháng/năm mới, chưa tick hôm nay nhưng hôm qua đã tick, đổi `targetDaysMask`).

---

## 3. Thành viên 3 — Analytics, Cá nhân hóa & Điều phối (`feature_stats/`, `feature_settings/`)

### Đã có sẵn trong khung
- `StatsScreen.kt` + `StatsViewModel.kt`: 2 thẻ tổng quan, biểu đồ cột 7 ngày (`WeeklyFocusBarChart`), lưới Heatmap 12 tuần (`HabitHeatmapGrid`), danh sách 20 phiên gần đây.
- `SettingsScreen.kt` + `SettingsViewModel.kt` + `BackupManager.kt`: đổi Theme Sáng/Tối/Hệ thống & 4 Accent Color toàn app tức thì, chỉnh thời lượng Pomodoro, nút Nạp dữ liệu Demo, Export/Import JSON qua Storage Access Framework.

### Việc cần thực hiện tiếp
- [x] **Tương tác biểu đồ `Canvas` (`StatsScreen.kt`):**
  - Thêm `pointerInput { detectTapGestures(...) }` cho `WeeklyFocusBarChart` để khi chạm vào một cột sẽ nổi bật cột đó và hiện thẻ Tooltip (*Ngày, số phút, số phiên*).
  - Tương tác chạm vào ô trên `HabitHeatmapGrid` để hiện ngày tương ứng và tỉ lệ hoàn thành thói quen ngày đó; thêm chú thích màu (*Ít -> Nhiều*).
- [x] **Bộ lọc lịch sử phiên tập trung (`StatsScreen.kt` & `StatsViewModel.kt`):**
  - Thêm `FilterChip` lọc danh sách phiên gần đây theo chế độ (*Tất cả / Tập trung / Nghỉ ngơi*).
- [x] **Chế độ Không làm phiền & Trải nghiệm thực tế (`FocusDndManager.kt`, `SettingsScreen.kt`):**
  - Tích hợp công tắc **Tự động bật Không làm phiền (DND)** khi chạy phiên Tập trung và tự khôi phục trạng thái ban đầu khi tạm dừng, dừng hoặc hết giờ (kèm kiểm tra quyền `ACCESS_NOTIFICATION_POLICY`).
  - Hỗ trợ lưu trữ thói quen đã hoàn thành (giữ lịch sử Heatmap) bên cạnh nút xóa vĩnh viễn.
- [x] **Kiểm tra trải nghiệm tổng thể (`core/`):**
  - Kiểm tra thông báo nếu người dùng từ chối quyền `POST_NOTIFICATIONS` trên Android 13+.
  - Rà soát Dark Mode và xoay màn hình ngang/dọc ở cả 4 tab xem có bị mất chữ hay tràn bố cục không.

---

## 4. Checklist nghiệm thu trước khi bảo vệ đồ án
- [ ] Chạy `.\gradlew.bat testDebugUnitTest assembleDebug` không lỗi, tất cả unit test đều pass.
- [ ] Pomodoro đang chạy -> thu nhỏ app / tắt màn hình -> Notification vẫn đếm, hết giờ vẫn rung/kêu và ghi nhận vào tab **Thống kê**.
- [ ] Tạo thói quen có hẹn giờ -> đến giờ hiện Notification -> bấm **"Đã hoàn thành"** ngay trên Notification -> mở app thấy đã tick và tăng Streak.
- [ ] Đổi Dark Mode + Accent Color -> tắt app mở lại vẫn giữ đúng giao diện đã chọn.
- [ ] Xuất file `.json` -> xóa thói quen -> Nhập lại file `.json` -> dữ liệu khôi phục đầy đủ.
- [ ] Chuẩn bị kịch bản demo 5 phút (mỗi thành viên trình bày rõ 1 tính năng nâng cao của mình).
