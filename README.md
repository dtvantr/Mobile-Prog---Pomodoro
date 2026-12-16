# FocusFlow — Pomodoro & Habit Tracker (Android)

Ứng dụng Android viết bằng **Kotlin + Jetpack Compose + Material 3**, lưu trữ offline với **Room Database** và **Preferences DataStore**, thiết kế cho đồ án giữa kỳ nhóm **3 thành viên**.

---

## Cấu trúc mã nguồn

```text
app/src/main/java/com/example/focusflow/
├── FocusFlowApp.kt          # Khởi tạo AppContainer & Notification Channels
├── MainActivity.kt          # Theme động, xin quyền thông báo, host Navigation
├── core/                    # [Dùng chung] Database, Repository, DataStore, Theme, Navigation
├── feature_pomodoro/        # [Thành viên 1] Bộ đếm Pomodoro, Service chạy nền, White Noise
├── feature_habits/          # [Thành viên 2] Thói quen, Lịch tuần, Streak, AlarmManager
├── feature_stats/           # [Thành viên 3] Biểu đồ Canvas (Bar Chart, Heatmap), Thống kê
└── feature_settings/        # [Thành viên 3] Giao diện Sáng/Tối, Thời lượng, Export/Import JSON
```

* Chi tiết thiết kế DB và kiến trúc xem tại: [`docs/DESIGN_AND_TASKS.md`](docs/DESIGN_AND_TASKS.md)
* Danh sách việc cần làm chi tiết cho 3 người xem tại: [`TODO_CONG_VIEC.md`](TODO_CONG_VIEC.md)

---

## Hướng dẫn cài đặt khi kéo code về máy

1. Mở thư mục `FocusFlow` bằng **Android Studio** (*File -> Open*).
2. **Lưu ý nếu gặp lỗi `Incompatible Gradle JVM version` (Java 25 vs Gradle 8.13):**
   * Bấm dòng **`Apply compatible Gradle JDK configuration and sync`** ngay trên thông báo lỗi, **hoặc**
   * Vào **Settings -> Build, Execution, Deployment -> Build Tools -> Gradle -> Gradle JDK**, chọn **JDK 17 hoặc JDK 21** (vd: `jbr-21`), rồi bấm **Sync Now**.
3. Sau khi chạy app lên máy ảo/điện thoại, có thể vào tab **Cài đặt -> Nạp dữ liệu Demo** để có sẵn dữ liệu mẫu kiểm thử biểu đồ và Streak.

---

## Quy trình làm việc nhóm trên Git

```bash
# Tạo nhánh riêng theo từng thành viên trước khi code
git checkout -b feat/pomodoro        # Thành viên 1
git checkout -b feat/habits          # Thành viên 2
git checkout -b feat/stats-settings  # Thành viên 3
```
