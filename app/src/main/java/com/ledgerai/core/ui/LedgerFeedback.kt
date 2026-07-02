package com.ledgerai.core.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.staticCompositionLocalOf
import com.ledgerai.R
import java.util.concurrent.atomic.AtomicBoolean

enum class LedgerFeedbackKind {
    Tap,
    Select,
    Confirm,
}

val LocalLedgerFeedback = staticCompositionLocalOf<LedgerFeedback?> { null }

class LedgerFeedback(context: Context) {
    private val appContext = context.applicationContext
    private val soundPool by lazy(LazyThreadSafetyMode.NONE) {
        SoundPool.Builder()
            .setMaxStreams(2)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .build()
    }
    private val soundsLoaded = AtomicBoolean(false)
    private var tapSound = 0
    private var selectSound = 0
    private var confirmSound = 0
    private var lastPlayedAt = 0L

    fun warmUp() {
        if (!soundsLoaded.compareAndSet(false, true)) return
        tapSound = soundPool.load(appContext, R.raw.ui_tap, 1)
        selectSound = soundPool.load(appContext, R.raw.ui_select, 1)
        confirmSound = soundPool.load(appContext, R.raw.ui_confirm, 1)
    }

    fun perform(view: View, kind: LedgerFeedbackKind = LedgerFeedbackKind.Tap) {
        if (!view.isAttachedToWindow) return
        performHaptic(view, kind)
        warmUp()
        play(kind)
    }

    fun release() {
        if (soundsLoaded.get()) {
            soundPool.release()
        }
    }

    private fun performHaptic(view: View, kind: LedgerFeedbackKind) {
        val constant = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && kind == LedgerFeedbackKind.Confirm ->
                HapticFeedbackConstants.CONFIRM
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 && kind == LedgerFeedbackKind.Select ->
                HapticFeedbackConstants.TEXT_HANDLE_MOVE
            else -> HapticFeedbackConstants.VIRTUAL_KEY
        }
        view.performHapticFeedback(
            constant,
            HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING,
        )
    }

    private fun play(kind: LedgerFeedbackKind) {
        if (!touchSoundsEnabled()) return
        if (!soundsLoaded.get()) return
        val now = android.os.SystemClock.uptimeMillis()
        val minInterval = if (kind == LedgerFeedbackKind.Tap) 42L else 64L
        if (now - lastPlayedAt < minInterval) return
        lastPlayedAt = now
        val soundId = when (kind) {
            LedgerFeedbackKind.Tap -> tapSound
            LedgerFeedbackKind.Select -> selectSound
            LedgerFeedbackKind.Confirm -> confirmSound
        }
        soundPool.play(soundId, 0.34f, 0.34f, 1, 0, 1f)
    }

    private fun touchSoundsEnabled(): Boolean =
        Settings.System.getInt(appContext.contentResolver, Settings.System.SOUND_EFFECTS_ENABLED, 1) == 1
}
