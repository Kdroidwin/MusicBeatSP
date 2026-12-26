package com.music.bitchord.ui.lockscreen

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color as AndroidColor
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.music.bitchord.ui.theme.BitChordTheme

/** Renders over the keyguard; the system's PIN, pattern and fingerprint remain in control. */
class LockScreenActivity : ComponentActivity() {
    private var torchOn by mutableStateOf(false)
    private var torchCameraId: String? = null
    private var unlockReceiverRegistered = false
    private val cameraManager by lazy { getSystemService(CAMERA_SERVICE) as? CameraManager }
    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == torchCameraId) torchOn = enabled
        }
    }
    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_USER_PRESENT) finishQuietly()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            // BitChord's lock screen keeps the Android status bar over the
            // artwork and replaces only the navigation bar with its own
            // home-indicator treatment.
            hide(WindowInsetsCompat.Type.navigationBars())
        }

        if (!keyguardLocked()) {
            finishQuietly()
            return
        }
        ContextCompat.registerReceiver(
            this,
            unlockReceiver,
            IntentFilter(Intent.ACTION_USER_PRESENT),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        unlockReceiverRegistered = true
        torchCameraId = findTorchCamera()
        if (torchCameraId != null) {
            runCatching { cameraManager?.registerTorchCallback(torchCallback, Handler(Looper.getMainLooper())) }
        }

        setContent {
            BitChordTheme(darkTheme = true) {
                LockScreenPlayer(
                    torchAvailable = torchCameraId != null,
                    torchOn = torchOn,
                    onToggleTorch = ::toggleTorch,
                    onOpenApp = { requestKeyguardDismiss(openAppAfterUnlock = true) },
                    onOpenCamera = ::openSecureCamera,
                    onUnlock = { requestKeyguardDismiss(openAppAfterUnlock = false) },
                    onBackToSystemLock = ::dismissToSystemLock,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // A side fingerprint sensor can unlock while this window is still in
        // front. Close as soon as Android reports that the keyguard is gone.
        if (!keyguardLocked()) finishQuietly()
    }

    override fun onStart() {
        super.onStart()
        LockScreenController.isVisible = true
    }

    override fun onStop() {
        LockScreenController.isVisible = false
        super.onStop()
    }

    override fun onDestroy() {
        LockScreenController.isVisible = false
        if (unlockReceiverRegistered) runCatching { unregisterReceiver(unlockReceiver) }
        if (torchCameraId != null) runCatching { cameraManager?.unregisterTorchCallback(torchCallback) }
        super.onDestroy()
    }

    private fun findTorchCamera(): String? = runCatching {
        cameraManager?.cameraIdList?.firstOrNull { id ->
            cameraManager?.getCameraCharacteristics(id)
                ?.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
    }.getOrNull()

    private fun toggleTorch() {
        val id = torchCameraId ?: return
        runCatching { cameraManager?.setTorchMode(id, !torchOn) }
    }

    private fun openSecureCamera() {
        // The secure camera intent is intentionally used: it does not expose
        // the photo gallery before the user has unlocked the device.
        runCatching {
            startActivity(Intent("android.media.action.STILL_IMAGE_CAMERA_SECURE"))
        }
    }

    private fun requestKeyguardDismiss(openAppAfterUnlock: Boolean) {
        val keyguard = getSystemService(KEYGUARD_SERVICE) as? KeyguardManager
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1 || keyguard?.isKeyguardLocked != true) {
            if (openAppAfterUnlock) openMainApp()
            finishQuietly()
            return
        }
        keyguard.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
            override fun onDismissSucceeded() {
                LockScreenController.onUserPresent()
                if (openAppAfterUnlock) openMainApp()
                finishQuietly()
            }

            override fun onDismissError() {
                // OEMs can refuse a dismissal from a show-when-locked window;
                // reveal the system keyguard instead of bypassing it.
                dismissToSystemLock()
            }
        })
    }

    private fun openMainApp() {
        packageManager.getLaunchIntentForPackage(packageName)?.let { intent ->
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            runCatching { startActivity(intent) }
        }
    }

    private fun dismissToSystemLock() {
        LockScreenController.dismissToSystemKeyguard()
        finishQuietly()
    }

    private fun keyguardLocked(): Boolean =
        (getSystemService(KEYGUARD_SERVICE) as? KeyguardManager)?.isKeyguardLocked == true

    private fun finishQuietly() {
        if (!isFinishing) finish()
    }
}
