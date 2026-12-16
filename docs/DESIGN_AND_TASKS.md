# Thiết kế Kỹ thuật & Checklist Phân công 3 Người — FocusFlow

> **Ứng dụng:** FocusFlow — Trợ lý Tập trung (Pomodoro) & Xây dựng Thói quen (Habit Tracker)  
> **Nền tảng:** Android (Kotlin + Jetpack Compose + Material 3, Offline-first)

---

## 1. Kiến trúc tổng thể & Cấu trúc thư mục

Ứng dụng áp dụng mô hình **MVVM (Model – View – ViewModel)** kết hợp **Repository Pattern** và **Manual DI (`AppContainer`)**.

```text
com.example.focusflow/
├── FocusFlowApp.kt                   # Application class khởi tạo AppContainer
├── MainActivity.kt                   # Host NavigationBar 4 tab + Theme động
├── core/                             # [DÙNG CHUNG - CHỐT CỨNG TỪ ĐẦU]
│   ├── di/AppContainer.kt            # Cung cấp Database, Repository, DataStore
│   ├── data/
│   │   ├── local/                    # Entities, DAOs, AppDatabase
│   │   ├── preferences/              # UserPreferencesRepository (DataStore)
│   │   └── repository/               # FocusFlowRepository
│   ├── navigation/                   # Routes & FocusFlowNavHost
│   ├── theme/                        # Color, Type, Theme (Light/Dark/Accent)
│   └── util/                         # DateUtils (chuẩn yyyy-MM-dd)
├── feature_pomodoro/                 # [THÀNH VIÊN 1]
│   ├── PomodoroUiState.kt
│   ├── PomodoroViewModel.kt
│   ├── PomodoroScreen.kt
│   └── service/PomodoroTimerService.kt
├── feature_habits/                   # [THÀNH VIÊN 2]
│   ├── HabitsUiState.kt
│   ├── HabitsViewModel.kt
│   ├── HabitsScreen.kt
│   ├── domain/StreakCalculator.kt
│   └── reminder/HabitReminderReceiver.kt
├── feature_stats/                    # [THÀNH VIÊN 3 - PHẦN A]
│   ├── StatsUiState.kt
│   ├── StatsViewModel.kt
│   └── StatsScreen.kt
└── feature_settings/                 # [THÀNH VIÊN 3 - PHẦN B]
    ├── SettingsUiState.kt
    ├── SettingsViewModel.kt
    └── SettingsScreen.kt
```

---

## 2. Thiết kế Cơ sở dữ liệu (Room SQLite — `focusflow.db`)

### Bảng 1: `habits` (`HabitEntity`)
| Tên cột | Kiểu Kotlin | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | `Long` | `PK, autoGenerate = true` | Mã định danh thói quen |
| `name` | `String` | `NOT NULL` | Tên thói quen |
| `description` | `String` | Default `""` | Mô tả hoặc mục tiêu ngắn |
| `iconKey` | `String` | Default `"star"` | Khóa icon (`star`, `book`, `code`, `water`, `run`, `meditate`) |
| `colorHex` | `Long` | Default `0xFF4F46E5` | Mã màu ARGB đại diện |
| `targetDaysMask` | `String` | Default `"1111111"` | Chuỗi 7 ký tự Thứ 2 → CN (`1` = mục tiêu, `0` = nghỉ) |
| `reminderHour` | `Int?` | Nullable | Giờ nhắc nhở (0–23) |
| `reminderMinute` | `Int?` | Nullable | Phút nhắc nhở (0–59) |
| `isReminderEnabled` | `Boolean` | Default `false` | Bật/tắt nhắc nhở |
| `isArchived` | `Boolean` | Default `false` | Ẩn mềm thay vì xóa mất lịch sử |
| `createdAt` | `Long` | `NOT NULL` | Timestamp tạo thói quen |

### Bảng 2: `habit_logs` (`HabitLogEntity`)
| Tên cột | Kiểu Kotlin | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | `Long` | `PK, autoGenerate = true` | Mã log |
| `habitId` | `Long` | `FK -> habits.id (CASCADE)` | Tham chiếu thói quen |
| `date` | `String` | `NOT NULL` | Ngày hoàn thành `"yyyy-MM-dd"` |
| `completedAt` | `Long` | `NOT NULL` | Thời điểm tick hoàn thành |

*Index bắt buộc:* `Index(value = ["habitId", "date"], unique = true)`.

### Bảng 3: `pomodoro_sessions` (`PomodoroSessionEntity`)
| Tên cột | Kiểu Kotlin | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | `Long` | `PK, autoGenerate = true` | Mã phiên tập trung |
| `habitId` | `Long?` | `FK -> habits.id (SET NULL)` | Gắn với thói quen nào (nullable) |
| `mode` | `String` | `NOT NULL` | `"FOCUS"`, `"SHORT_BREAK"`, `"LONG_BREAK"` |
| `durationMinutes` | `Int` | `NOT NULL` | Số phút của phiên |
| `date` | `String` | `NOT NULL`, `Index` | Ngày hoàn thành `"yyyy-MM-dd"` |
| `completedAt` | `Long` | `NOT NULL` | Timestamp kết thúc phiên |

---

## 3. Phân công Chi tiết cho 3 Thành viên

### Thành viên 1 — Focus Engine (`feature_pomodoro/**`)
* **Cơ bản:** Đếm ngược 3 chế độ (Focus / Short Break / Long Break), vẽ vòng tròn tiến trình bằng `Canvas`, chọn thói quen đang tập trung, tự động lưu `PomodoroSessionEntity` khi hết giờ.
* **Nâng cao:**
  1. `PomodoroTimerService` (Foreground Service) để đồng hồ chạy nền chuẩn xác khi thoát app/tắt màn hình + Notification hiển thị thời gian và nút Pause/Resume/Stop.
  2. Trình phát âm thanh White Noise offline (`MediaPlayer` từ `res/raw`) kèm chỉnh âm lượng.
  3. Chuông & Rung khi hoàn thành phiên.

### Thành viên 2 — Habit System (`feature_habits/**`)
* **Cơ bản:** CRUD thói quen (Tên, mô tả, icon, màu, ngày lặp lại), tìm kiếm/lọc, xác nhận xóa, Empty State.
* **Nâng cao:**
  1. Thanh Lịch tuần 7 ngày (Horizontal Week Strip) để xem & tick bù.
  2. `StreakCalculator` tính `Current Streak`, `Best Streak` (xét `targetDaysMask`) và mở khóa huy hiệu.
  3. Lên lịch nhắc nhở từng thói quen bằng `AlarmManager` + `HabitReminderReceiver`, kèm nút **"Đã hoàn thành"** ngay trên Notification.

### Thành viên 3 — Analytics, Settings & App Shell (`feature_stats/**`, `feature_settings/**`, `core/**`)
* **Cơ bản:** Khung Navigation 4 tab, xin quyền `POST_NOTIFICATIONS`, Summary Cards, danh sách lịch sử Pomodoro có lọc, chỉnh thời gian Pomodoro mặc định.
* **Nâng cao:**
  1. Biểu đồ cột 7 ngày tự vẽ bằng Compose `Canvas` (chạm vào cột để xem chi tiết).
  2. Biểu đồ nhiệt thói quen 12 tuần (Contribution Heatmap kiểu GitHub).
  3. Đổi Dark/Light Mode + Accent Color toàn app theo thời gian thực qua `DataStore`.
  4. Sao lưu & Khôi phục toàn bộ dữ liệu dạng JSON qua Storage Access Framework + nút nạp dữ liệu Demo.

---

## 4. Quy trình Git cho nhóm 3 người
1. Cả nhóm clone nhánh `main` đã dựng sẵn `core/`.
2. Chia 3 nhánh tính năng: `feat/pomodoro`, `feat/habits`, `feat/stats-settings`.
3. Mỗi người chỉ chỉnh sửa trong package `feature_*` của mình; nếu cần thêm query ở `core/data`, báo cả nhóm cùng review trước khi merge vào `main`.
