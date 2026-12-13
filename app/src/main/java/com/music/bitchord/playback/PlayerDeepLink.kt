package com.music.bitchord.playback

import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * A request from outside the app to open the full player.
 *
 * Tapping a widget's artwork should land on the now-playing sheet, and there is
 * nothing to hand that intent to: whether the sheet is up is `showNowPlaying`, a
 * `remember`ed boolean inside `BitChordApp`, which only exists once the
 * composition is running and which
 * [MainActivity][com.music.bitchord.MainActivity] cannot reach. Because the
 * activity is `singleTask`, the intent also arrives down two different paths
 * depending on whether the app happened to be alive — `onCreate` for a cold
 * launch, `onNewIntent` for every other time — so both relay through here and
 * the composition watches this.
 */
object PlayerDeepLink {

    /** Set on the widget's artwork intent. Nothing else sets it. */
    const val EXTRA_OPEN_PLAYER = "bitchord.openPlayer"
    /** Also asks the opened player to show its real output-device picker. */
    const val EXTRA_OPEN_OUTPUT_DEVICES = "bitchord.openOutputDevices"

    private val _pending = MutableStateFlow(false)
    private val _pendingOutputDevices = MutableStateFlow(false)

    /** Whether a request is outstanding. Cleared by [handled]. */
    val pending: StateFlow<Boolean> = _pending.asStateFlow()
    val pendingOutputDevices: StateFlow<Boolean> = _pendingOutputDevices.asStateFlow()

    /** Reads an incoming intent, and reports whether it asked for the player. */
    fun consume(intent: Intent?): Boolean {
        if (intent == null) return false
        val openPlayer = runCatching { intent.getBooleanExtra(EXTRA_OPEN_PLAYER, false) }.getOrDefault(false)
        val openOutputDevices = runCatching {
            intent.getBooleanExtra(EXTRA_OPEN_OUTPUT_DEVICES, false)
        }.getOrDefault(false)
        if (!openPlayer && !openOutputDevices) {
            return false
        }
        // Cleared off the intent as well. A singleTask activity keeps the intent
        // that launched it, and getIntent() returns the same one after every
        // configuration change — left in place, a widget tap would reopen the
        // sheet each time the device changed theme or font size.
        runCatching { intent.removeExtra(EXTRA_OPEN_PLAYER) }
        runCatching { intent.removeExtra(EXTRA_OPEN_OUTPUT_DEVICES) }
        _pending.value = true
        if (openOutputDevices) _pendingOutputDevices.value = true
        return true
    }

    /** Called only after the player's output-device sheet has been presented. */
    fun outputDevicesHandled() {
        _pendingOutputDevices.value = false
    }

    /**
     * Called once the player has actually been opened.
     *
     * The flag has to be cleared by whoever acts on it, not by whoever set it:
     * this object outlives the composition, so a request left standing would be
     * served again by the next composition — which is to say, the sheet would
     * spring back open the first time the activity was recreated after the user
     * dismissed it.
     */
    fun handled() {
        _pending.value = false
    }
}
