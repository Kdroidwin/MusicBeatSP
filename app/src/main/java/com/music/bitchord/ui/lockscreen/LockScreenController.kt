package com.music.bitchord.ui.lockscreen

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.util.Log
import com.music.bitchord.data.settings.AppSettings

/** Small bridge from the media service's screen receiver to the lock-screen UI. */
internal object LockScreenController {
    @Volatile var isVisible: Boolean = false
    @Volatile var dismissedWhileLocked: Boolean = false
    @Volatile var lyricsOpen: Boolean = false

    fun onScreenOff(context: Context, hasTrack: Boolean, isPlaying: Boolean) {
        dismissedWhileLocked = false
        launchIfWanted(context, hasTrack, isPlaying)
    }

    fun onScreenOn(context: Context, hasTrack: Boolean, isPlaying: Boolean) {
        if (dismissedWhileLocked || isVisible) return
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (keyguard?.isKeyguardLocked != true) return
        launchIfWanted(context, hasTrack, isPlaying)
    }

    fun onUserPresent() {
        dismissedWhileLocked = false
    }

    fun dismissToSystemKeyguard() {
        dismissedWhileLocked = true
        isVisible = false
    }

    private fun launchIfWanted(context: Context, hasTrack: Boolean, isPlaying: Boolean) {
        val shouldShow = AppSettings.lockScreenPlayer.value &&
            (isPlaying || (hasTrack && AppSettings.lockScreenWhenPaused.value))
        if (!shouldShow || isVisible || !LockScreenAccess.granted(context)) return
        runCatching {
            context.startActivity(
                Intent(context, LockScreenActivity::class.java).addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION or
                        Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP,
                ),
            )
        }.onFailure { Log.d("LockScreenPlayer", "Could not show lock-screen player", it) }
    }
}
