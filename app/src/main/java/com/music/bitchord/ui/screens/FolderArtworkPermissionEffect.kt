package com.music.bitchord.ui.screens

import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.music.bitchord.R
import com.music.bitchord.data.settings.FolderArtworkFallbackMode

/** Requests photo access only while the user has enabled folder-cover fallback. */
@Composable
internal fun FolderArtworkPermissionEffect(mode: FolderArtworkFallbackMode) {
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) {
            Toast.makeText(context, R.string.folder_artwork_permission_denied, Toast.LENGTH_LONG).show()
        }
    }

    LaunchedEffect(mode) {
        if (mode != FolderArtworkFallbackMode.DISABLED &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !Environment.isExternalStorageManager() &&
            context.checkSelfPermission(android.Manifest.permission.READ_MEDIA_IMAGES) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(android.Manifest.permission.READ_MEDIA_IMAGES)
        }
    }
}
