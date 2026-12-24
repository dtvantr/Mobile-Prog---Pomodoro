package com.example.focusflow.feature_pomodoro.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.database.sqlite.SQLiteConstraintException
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.annotation.RawRes
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.focusflow.FocusFlowApp
import com.example.focusflow.MainActivity
import com.example.focusflow.R
import com.example.focusflow.core.data.local.PomodoroMode
import com.example.focusflow.core.data.preferences.AmbientSound
import com.example.focusflow.core.data.preferences.UserPreferences
import com.example.focusflow.core.dnd.FocusDndManager
import com.example.focusflow.core.util.DateUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Foreground Service cho Thành viên 1:
 * - Chạy bộ đếm ngược chính xác theo đồng hồ hệ thống (SystemClock.elapsedRealtime) kể cả khi tắt màn hình/thoát app.
 * - Cập nhật Notification mỗi giây với MM:SS, tiến trình, tên thói quen và các nút Tạm dừng / Tiếp tục / Dừng.
 * - Phát âm thanh White Noise lặp bằng MediaPlayer và điều chỉnh âm lượng tức thì không rò rỉ tài nguyên.
 * - Rung + phát chuông trọn vẹn + lưu Room duy nhất 1 lần + bắn Notification hoàn thành khi về 00:00.
 */
class PomodoroTimerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var countdownJob: Job? = null
    private var pendingStopJob: Job? = null

    private var ambientPlayer: MediaPlayer? = null
    private var activeTrackSound: AmbientSound = AmbientSound.NONE
    private var chimePlayer: MediaPlayer? = null
    private var activeRingtone: Ringtone? = null
    private var isForegroundActive = false
    private var autoDndEnabled = false
    private val dndManager by lazy { FocusDndManager(this) }

    private val completionCoordinator by lazy {
        val appContainer = (application as FocusFlowApp).appContainer
        PomodoroCompletionCoordinator(
            stateHolder = PomodoroRuntimeStore,
            persistSession = { habitId, mode, durationMinutes ->
                withContext(Dispatchers.IO + NonCancellable) {
                    appContainer.repository.recordPomodoroSession(
                        habitId = habitId,
                        mode = mode,
                        durationMinutes = durationMinutes,
                        date = DateUtils.todayIso()
                    )
                }
            },
            resolveResetSeconds = { completedMode ->
                withContext(Dispatchers.IO + NonCancellable) {
                    val latestPrefs = runCatching {
                        appContainer.preferencesRepository.userPreferencesFlow.first()
                    }.getOrDefault(UserPreferences())
                    PomodoroTimerMath.secondsForMode(completedMode, latestPrefs)
                }
            },
            habitExists = { habitId ->
                withContext(Dispatchers.IO + NonCancellable) {
                    appContainer.repository.getHabitById(habitId) != null
                }
            },
            isConstraintViolation = { it is SQLiteConstraintException }
        )
    }

    override fun onCreate() {
        super.onCreate()
        ensureCompletionChannel()
        val prefsRepo = (application as FocusFlowApp).appContainer.preferencesRepository
        serviceScope.launch {
            prefsRepo.userPreferencesFlow.collect { prefs ->
                autoDndEnabled = prefs.autoDndEnabled
                syncDndState()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) {
            stopForegroundSafely()
            return START_NOT_STICKY
        }

        val expectForeground = intent.getBooleanExtra(EXTRA_EXPECT_FOREGROUND, false)
        val incomingSeq = intent.getLongExtra(EXTRA_COMMAND_SEQ, -1L)
        if (incomingSeq > 0L && PomodoroRuntimeStore.isStaleCommandSeq(incomingSeq)) {
            if (expectForeground && !isForegroundActive) {
                enterForeground()
            }
            if (!PomodoroRuntimeStore.snapshot.value.hasActiveSession) {
                stopForegroundSafely()
            }
            return START_NOT_STICKY
        }

        when (intent.action) {
            ACTION_START -> handleStart(intent, expectForeground)
            ACTION_RESUME -> handleResume(intent, incomingSeq, expectForeground)
            ACTION_PAUSE -> handlePause(incomingSeq)
            ACTION_STOP -> handleStop(intent, incomingSeq)
            ACTION_UPDATE_AUDIO -> handleUpdateAudio(intent)
            ACTION_UPDATE_HABIT -> handleUpdateHabit(intent)
            else -> {
                if (expectForeground && !isForegroundActive) {
                    enterForeground()
                }
                if (!PomodoroRuntimeStore.snapshot.value.hasActiveSession) {
                    stopForegroundSafely()
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        pendingStopJob?.cancel()
        pendingStopJob = null
        countdownJob?.cancel()
        countdownJob = null
        releaseAmbientPlayer()
        releaseChimePlayer()
        dndManager.syncForFocusSession(shouldEnableDnd = false)
        isForegroundActive = false
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun handleStart(intent: Intent, expectForeground: Boolean) {
        val current = PomodoroRuntimeStore.snapshot.value
        val incomingToken = intent.getLongExtra(EXTRA_SESSION_TOKEN, -1L)
        val snapshotToRun = if (incomingToken > 0L && current.hasActiveSession && current.sessionToken == incomingToken) {
            current
        } else if (incomingToken > 0L) {
            // Lệnh Start từ UI đã bị hủy/thay thế bởi phiên khác
            if (expectForeground && !isForegroundActive) enterForeground()
            if (!current.hasActiveSession) stopForegroundSafely()
            return
        } else {
            val mode = intent.getStringExtra(EXTRA_MODE)
                ?.let { name -> PomodoroMode.entries.firstOrNull { it.name == name } }
                ?: current.mode
            val totalSeconds = intent.getIntExtra(EXTRA_TOTAL_SECONDS, 25 * 60).coerceAtLeast(1)
            val remainingSeconds = intent.getIntExtra(EXTRA_REMAINING_SECONDS, totalSeconds).coerceIn(1, totalSeconds)
            val rawHabitId = intent.getLongExtra(EXTRA_HABIT_ID, -1L)
            val habitId = if (rawHabitId > 0L) rawHabitId else null
            val habitName = intent.getStringExtra(EXTRA_HABIT_NAME)
            val ambientSound = intent.getStringExtra(EXTRA_AMBIENT_SOUND)
                ?.let { name -> AmbientSound.entries.firstOrNull { it.name == name } }
                ?: current.ambientSound
            val ambientVolume = intent.getFloatExtra(EXTRA_AMBIENT_VOLUME, current.ambientVolume)

            PomodoroRuntimeStore.applyStarted(
                mode = mode,
                totalSeconds = totalSeconds,
                remainingSeconds = remainingSeconds,
                habitId = habitId,
                habitName = habitName,
                ambientSound = ambientSound,
                ambientVolume = ambientVolume
            )
        }

        pendingStopJob?.cancel()
        pendingStopJob = null
        releaseChimePlayer()
        enterForeground()
        syncDndState()
        syncAmbientPlayer(snapshotToRun.ambientSound, snapshotToRun.ambientVolume, shouldPlay = true)
        startCountdownLoop(snapshotToRun.sessionToken)
    }

    private fun handleResume(intent: Intent, incomingSeq: Long, expectForeground: Boolean) {
        val snap = if (incomingSeq < 0L) {
            PomodoroRuntimeStore.applyResumed()
        } else {
            val incomingToken = intent.getLongExtra(EXTRA_SESSION_TOKEN, -1L)
            val current = PomodoroRuntimeStore.snapshot.value
            if (current.hasActiveSession &&
                current.remainingSeconds > 0 &&
                (incomingToken <= 0L || current.sessionToken == incomingToken)
            ) {
                current
            } else {
                null
            }
        }

        if (snap == null || !snap.hasActiveSession || snap.remainingSeconds <= 0) {
            if (expectForeground && !isForegroundActive) {
                enterForeground()
            }
            if (!PomodoroRuntimeStore.snapshot.value.hasActiveSession) {
                stopForegroundSafely()
            }
            return
        }

        pendingStopJob?.cancel()
        pendingStopJob = null
        releaseChimePlayer()
        enterForeground()
        syncDndState()
        syncAmbientPlayer(snap.ambientSound, snap.ambientVolume, shouldPlay = true)
        startCountdownLoop(snap.sessionToken)
    }

    private fun handlePause(incomingSeq: Long) {
        val current = if (incomingSeq < 0L) {
            PomodoroRuntimeStore.applyPaused() ?: PomodoroRuntimeStore.snapshot.value
        } else {
            PomodoroRuntimeStore.snapshot.value
        }

        if (current.isRunning && current.hasActiveSession) {
            return
        }

        countdownJob?.cancel()
        countdownJob = null
        pauseAmbientPlayer()
        syncDndState()
        if (current.hasActiveSession) {
            enterForeground()
        } else {
            stopForegroundSafely()
        }
    }

    private fun handleStop(intent: Intent, incomingSeq: Long) {
        val current = if (incomingSeq < 0L) {
            val resetTotal = intent.getIntExtra(EXTRA_TOTAL_SECONDS, -1).takeIf { it > 0 }
            PomodoroRuntimeStore.applyStopped(resetTotal)
        } else {
            PomodoroRuntimeStore.snapshot.value
        }

        if (current.hasActiveSession) {
            return
        }

        pendingStopJob?.cancel()
        pendingStopJob = null
        countdownJob?.cancel()
        countdownJob = null
        releaseAmbientPlayer()
        releaseChimePlayer()
        dndManager.syncForFocusSession(shouldEnableDnd = false)
        stopForegroundSafely()
    }

    private fun handleUpdateAudio(intent: Intent) {
        val current = PomodoroRuntimeStore.snapshot.value
        val incomingToken = intent.getLongExtra(EXTRA_SESSION_TOKEN, -1L)
        if (incomingToken > 0L && (!current.hasActiveSession || current.sessionToken != incomingToken)) return

        val sound = intent.getStringExtra(EXTRA_AMBIENT_SOUND)
            ?.let { name -> AmbientSound.entries.firstOrNull { it.name == name } }
            ?: current.ambientSound
        val volume = intent.getFloatExtra(EXTRA_AMBIENT_VOLUME, current.ambientVolume)
        val updated = PomodoroRuntimeStore.applyAudio(sound, volume)
        syncAmbientPlayer(
            sound = updated.ambientSound,
            volume = updated.ambientVolume,
            shouldPlay = updated.hasActiveSession && updated.isRunning
        )
    }

    private fun handleUpdateHabit(intent: Intent) {
        val current = PomodoroRuntimeStore.snapshot.value
        val incomingToken = intent.getLongExtra(EXTRA_SESSION_TOKEN, -1L)
        if (incomingToken > 0L && (!current.hasActiveSession || current.sessionToken != incomingToken)) return

        val rawHabitId = intent.getLongExtra(EXTRA_HABIT_ID, -1L)
        val habitId = if (rawHabitId > 0L) rawHabitId else null
        val habitName = intent.getStringExtra(EXTRA_HABIT_NAME)
        val updated = PomodoroRuntimeStore.selectHabit(habitId, habitName)
        if (updated.hasActiveSession) {
            updateOngoingNotification()
        }
    }

    private fun startCountdownLoop(expectedSessionToken: Long) {
        countdownJob?.cancel()
        val initialRemaining = PomodoroRuntimeStore.snapshot.value.remainingSeconds
        if (initialRemaining <= 0) {
            serviceScope.launch { onTimerCompleted(expectedSessionToken) }
            return
        }

        countdownJob = serviceScope.launch {
            val startMs = SystemClock.elapsedRealtime()
            val endMs = startMs + initialRemaining.toLong() * 1000L
            var lastRenderedSec = initialRemaining

            while (isActive) {
                val snap = PomodoroRuntimeStore.snapshot.value
                if (!snap.isRunning || !snap.hasActiveSession || snap.sessionToken != expectedSessionToken) {
                    return@launch
                }

                val step = PomodoroTimerMath.computeCountdownStep(
                    endElapsedMs = endMs,
                    currentElapsedMs = SystemClock.elapsedRealtime(),
                    lastRenderedSec = lastRenderedSec
                )
                if (step.isCompleted) {
                    lastRenderedSec = 0
                    PomodoroRuntimeStore.applyTick(0, expectedSessionToken)
                    break
                }

                if (step.didSecondChange) {
                    lastRenderedSec = step.nextRemainingSeconds
                    if (PomodoroRuntimeStore.applyTick(step.nextRemainingSeconds, expectedSessionToken)) {
                        updateOngoingNotification()
                    }
                }
                delay(step.nextDelayMs)
            }

            if (isActive && lastRenderedSec == 0) {
                countdownJob = null
                onTimerCompleted(expectedSessionToken)
            }
        }
    }

    private suspend fun onTimerCompleted(expectedSessionToken: Long) {
        completionCoordinator.completeSession(
            expectedSessionToken = expectedSessionToken,
            onClaimed = { claimedSnapshot, completedMinutes ->
                dndManager.syncForFocusSession(shouldEnableDnd = false)
                releaseAmbientPlayer()
                dropForegroundBannerImmediately()
                vibrateCompletion()
                showCompletionNotification(
                    mode = claimedSnapshot.mode,
                    completedSeconds = claimedSnapshot.totalSeconds,
                    habitName = claimedSnapshot.selectedHabitName
                )
                playCompletionChime {
                    stopSelfIfIdle()
                }
                // Bảo hiểm tối đa 2.5s phòng trường hợp HAL không bắn OnCompletionListener
                pendingStopJob?.cancel()
                pendingStopJob = serviceScope.launch {
                    delay(2_500L)
                    stopSelfIfIdle()
                }
            }
        )
    }

    private fun syncDndState() {
        val snap = PomodoroRuntimeStore.snapshot.value
        val shouldEnable = autoDndEnabled &&
            snap.hasActiveSession &&
            snap.isRunning &&
            snap.mode == PomodoroMode.FOCUS
        dndManager.syncForFocusSession(shouldEnableDnd = shouldEnable)
    }

    private fun syncAmbientPlayer(sound: AmbientSound, volume: Float, shouldPlay: Boolean) {
        val safeVolume = volume.coerceIn(0f, 1f)
        if (sound == AmbientSound.NONE || !shouldPlay) {
            if (sound == AmbientSound.NONE) {
                releaseAmbientPlayer()
            } else {
                pauseAmbientPlayer()
            }
            return
        }

        val resId = PomodoroTimerMath.rawResForAmbientSound(sound) ?: run {
            releaseAmbientPlayer()
            return
        }

        val existing = ambientPlayer
        if (existing != null && activeTrackSound == sound) {
            val reusedOk = runCatching {
                existing.setVolume(safeVolume, safeVolume)
                if (!existing.isPlaying) {
                    existing.start()
                }
                true
            }.getOrDefault(false)
            if (reusedOk) return
            releaseAmbientPlayer()
        }

        releaseAmbientPlayer()
        val created = createPreparedRawPlayer(
            resId = resId,
            usage = AudioAttributes.USAGE_MEDIA,
            contentType = AudioAttributes.CONTENT_TYPE_MUSIC,
            isLooping = true,
            volume = safeVolume
        ) ?: return

        created.setOnErrorListener { player, _, _ ->
            if (ambientPlayer === player) {
                releaseAmbientPlayer()
            } else {
                runCatching { player.release() }
            }
            true
        }

        val startedOk = runCatching {
            created.start()
            ambientPlayer = created
            activeTrackSound = sound
            true
        }.getOrDefault(false)

        if (!startedOk) {
            runCatching { created.release() }
            ambientPlayer = null
            activeTrackSound = AmbientSound.NONE
        }
    }

    private fun createPreparedRawPlayer(
        @RawRes resId: Int,
        usage: Int,
        contentType: Int,
        isLooping: Boolean,
        volume: Float
    ): MediaPlayer? {
        val player = MediaPlayer()
        return try {
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(usage)
                    .setContentType(contentType)
                    .build()
            )
            resources.openRawResourceFd(resId)?.use { afd ->
                player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            } ?: run {
                runCatching { player.release() }
                return null
            }
            player.isLooping = isLooping
            player.setVolume(volume, volume)
            player.prepare()
            player
        } catch (_: Throwable) {
            runCatching { player.release() }
            null
        }
    }

    private fun pauseAmbientPlayer() {
        val player = ambientPlayer ?: return
        val pausedOk = runCatching {
            if (player.isPlaying) {
                player.pause()
            }
            true
        }.getOrDefault(false)
        if (!pausedOk) {
            releaseAmbientPlayer()
        }
    }

    private fun releaseAmbientPlayer() {
        val player = ambientPlayer
        ambientPlayer = null
        activeTrackSound = AmbientSound.NONE
        if (player != null) {
            runCatching { player.release() }
        }
    }

    private fun playCompletionChime(onPlaybackFinished: () -> Unit) {
        releaseChimePlayer()
        val created = createPreparedRawPlayer(
            resId = R.raw.bell_complete,
            usage = AudioAttributes.USAGE_ALARM,
            contentType = AudioAttributes.CONTENT_TYPE_SONIFICATION,
            isLooping = false,
            volume = 1f
        )

        if (created != null) {
            created.setOnCompletionListener { player ->
                runCatching { player.release() }
                if (chimePlayer === player) chimePlayer = null
                onPlaybackFinished()
            }
            created.setOnErrorListener { player, _, _ ->
                runCatching { player.release() }
                if (chimePlayer === player) chimePlayer = null
                onPlaybackFinished()
                true
            }
            val startedOk = runCatching {
                chimePlayer = created
                created.start()
                true
            }.getOrDefault(false)
            if (startedOk) return

            runCatching { created.release() }
            if (chimePlayer === created) chimePlayer = null
        }

        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            activeRingtone = RingtoneManager.getRingtone(this, uri)?.apply { play() }
        }
    }

    private fun releaseChimePlayer() {
        val player = chimePlayer
        chimePlayer = null
        if (player != null) {
            runCatching { player.release() }
        }
        val ringtone = activeRingtone
        activeRingtone = null
        if (ringtone != null) {
            runCatching { ringtone.stop() }
        }
    }

    private fun vibrateCompletion() {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Vibrator::class.java)
            }
            if (vibrator?.hasVibrator() == true) {
                val timings = longArrayOf(0L, 450L, 180L, 450L, 180L, 650L)
                val effect = if (vibrator.hasAmplitudeControl()) {
                    VibrationEffect.createWaveform(timings, intArrayOf(0, 255, 0, 255, 0, 255), -1)
                } else {
                    VibrationEffect.createWaveform(timings, -1)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val attrs = VibrationAttributes.Builder()
                        .setUsage(VibrationAttributes.USAGE_ALARM)
                        .build()
                    vibrator.vibrate(effect, attrs)
                } else {
                    @Suppress("DEPRECATION")
                    val audioAttrs = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    vibrator.vibrate(effect, audioAttrs)
                }
            }
        }
    }

    private fun enterForeground() {
        val notification = buildOngoingNotification(PomodoroRuntimeStore.snapshot.value)
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
        isForegroundActive = true
    }

    private fun updateOngoingNotification() {
        if (!hasNotificationPermission()) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.notify(NOTIFICATION_ID, buildOngoingNotification(PomodoroRuntimeStore.snapshot.value))
    }

    private fun buildOngoingNotification(snapshot: PomodoroServiceSnapshot): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val primaryActionLabel = if (snapshot.isRunning) "Tạm dừng" else "Tiếp tục"
        val primaryActionIntent = PendingIntent.getService(
            this,
            if (snapshot.isRunning) 1 else 2,
            Intent(this, PomodoroTimerService::class.java).apply {
                action = if (snapshot.isRunning) ACTION_PAUSE else ACTION_RESUME
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            3,
            Intent(this, PomodoroTimerService::class.java).apply {
                action = ACTION_STOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val elapsed = (snapshot.totalSeconds - snapshot.remainingSeconds).coerceIn(0, snapshot.totalSeconds)
        val contentText = PomodoroTimerMath.buildNotificationContent(
            mode = snapshot.mode,
            remainingSeconds = snapshot.remainingSeconds,
            isRunning = snapshot.isRunning,
            habitName = snapshot.selectedHabitName
        )

        return NotificationCompat.Builder(this, FocusFlowApp.CHANNEL_POMODORO)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("FocusFlow Pomodoro")
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setProgress(snapshot.totalSeconds, elapsed, false)
            .setContentIntent(openAppIntent)
            .addAction(0, primaryActionLabel, primaryActionIntent)
            .addAction(0, "Dừng", stopIntent)
            .build()
    }

    private fun showCompletionNotification(
        mode: PomodoroMode,
        completedSeconds: Int,
        habitName: String?
    ) {
        if (!hasNotificationPermission()) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val openAppIntent = PendingIntent.getActivity(
            this,
            10,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val durationLabel = PomodoroTimerMath.formatDurationSummary(completedSeconds)
        val body = buildString {
            append("Bạn đã hoàn thành $durationLabel (${mode.labelVi})")
            if (!habitName.isNullOrBlank()) {
                append(" • $habitName")
            }
        }
        val notification = NotificationCompat.Builder(this, CHANNEL_POMODORO_COMPLETE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Hết giờ! Hoàn thành phiên ${mode.labelVi}")
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent)
            .build()
        manager.notify(NOTIFICATION_COMPLETE_ID, notification)
    }

    private fun ensureCompletionChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_POMODORO_COMPLETE) == null) {
            val channel = NotificationChannel(
                CHANNEL_POMODORO_COMPLETE,
                "Hoàn thành phiên Pomodoro",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Thông báo và rung rõ khi phiên Pomodoro kết thúc"
                enableVibration(true)
                vibrationPattern = longArrayOf(0L, 450L, 180L, 450L, 180L, 650L)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun hasNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun dropForegroundBannerImmediately() {
        if (isForegroundActive) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            isForegroundActive = false
        }
        getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
    }

    private fun stopSelfIfIdle() {
        pendingStopJob?.cancel()
        pendingStopJob = null
        val snap = PomodoroRuntimeStore.snapshot.value
        if (!snap.hasActiveSession && countdownJob == null) {
            stopSelf()
        }
    }

    private fun stopForegroundSafely() {
        dropForegroundBannerImmediately()
        stopSelf()
    }

    companion object {
        const val NOTIFICATION_ID = 1001
        const val NOTIFICATION_COMPLETE_ID = 1002
        const val CHANNEL_POMODORO_COMPLETE = "pomodoro_complete_channel"

        const val ACTION_START = "com.example.focusflow.ACTION_POMODORO_START"
        const val ACTION_RESUME = "com.example.focusflow.ACTION_POMODORO_RESUME"
        const val ACTION_PAUSE = "com.example.focusflow.ACTION_POMODORO_PAUSE"
        const val ACTION_STOP = "com.example.focusflow.ACTION_POMODORO_STOP"
        const val ACTION_UPDATE_AUDIO = "com.example.focusflow.ACTION_POMODORO_UPDATE_AUDIO"
        const val ACTION_UPDATE_HABIT = "com.example.focusflow.ACTION_POMODORO_UPDATE_HABIT"

        const val EXTRA_MODE = "extra_mode"
        const val EXTRA_TOTAL_SECONDS = "extra_total_seconds"
        const val EXTRA_REMAINING_SECONDS = "extra_remaining_seconds"
        const val EXTRA_HABIT_ID = "extra_habit_id"
        const val EXTRA_HABIT_NAME = "extra_habit_name"
        const val EXTRA_AMBIENT_SOUND = "extra_ambient_sound"
        const val EXTRA_AMBIENT_VOLUME = "extra_ambient_volume"
        const val EXTRA_COMMAND_SEQ = "extra_command_seq"
        const val EXTRA_SESSION_TOKEN = "extra_session_token"
        const val EXTRA_EXPECT_FOREGROUND = "extra_expect_foreground"
    }
}
