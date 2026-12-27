package com.music.bitchord.data.stats

import android.content.Context
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.webdav.WebDavAuth
import com.music.bitchord.data.webdav.WebDavClient
import com.music.bitchord.data.webdav.WebDavConfig
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.KeyStore
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal enum class PeriodicBackupKind(val wireValue: String) {
    EXPORT("export"),
    PCLOUD_EXPORT("pcloud_export"),
    IMPORT("import"),
    M3U_SYNC("m3u_sync"),
}

internal enum class PeriodicBackupFileMode(val storedValue: String) {
    OVERWRITE("overwrite"),
    KEEP_ALL("keep_all"),
    KEEP_LIMIT("keep_limit"),
}

internal data class PeriodicBackupConfig(
    val exportEnabled: Boolean = false,
    val importEnabled: Boolean = false,
    val exportFolder: String? = null,
    val importFolder: String? = null,
    val exportIntervalMinutes: Int = 1440,
    val pCloudExportEnabled: Boolean = false,
    val pCloudExportFolderPath: String = "MusicBeatSP-Backups",
    val pCloudExportIntervalMinutes: Int = 1440,
    val lastPCloudExportStatus: String? = null,
    val importIntervalMinutes: Int = 1440,
    val fileMode: PeriodicBackupFileMode = PeriodicBackupFileMode.OVERWRITE,
    val keepFileCount: Int = 10,
    val lastExportStatus: String? = null,
    val lastImportStatus: String? = null,
    val m3uSyncEnabled: Boolean = false,
    val m3uSyncFolder: String? = null,
    val m3uSyncIntervalMinutes: Int = 60,
    val lastM3uSyncStatus: String? = null,
    val m3uSyncKnownIds: Set<String> = emptySet(),
    val lastImportedFingerprint: String? = null,
    val lastExportedFingerprint: String? = null,
    val lastPCloudExportFingerprint: String? = null,
)

/** Settings deliberately live outside AppSettings so an imported backup cannot disable sync. */
internal object PeriodicBackupStore {
    private const val PREFS = "periodic_backup_settings"

    fun load(context: Context): PeriodicBackupConfig {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return PeriodicBackupConfig(
            exportEnabled = prefs.getBoolean("export_enabled", false),
            importEnabled = prefs.getBoolean("import_enabled", false),
            exportFolder = prefs.getString("export_folder", null),
            importFolder = prefs.getString("import_folder", null),
            exportIntervalMinutes = prefs.getInt("export_interval", 1440).validatedInterval(),
            pCloudExportEnabled = prefs.getBoolean("pcloud_export_enabled", false),
            pCloudExportFolderPath = prefs.getString("pcloud_export_folder_path", "MusicBeatSP-Backups")
                .orEmpty().take(512),
            pCloudExportIntervalMinutes = prefs.getInt("pcloud_export_interval", 1440).validatedInterval(),
            lastPCloudExportStatus = prefs.getString("last_pcloud_export_status", null),
            lastPCloudExportFingerprint = prefs.getString("last_pcloud_export_fingerprint", null),
            importIntervalMinutes = prefs.getInt("import_interval", 1440).validatedInterval(),
            fileMode = PeriodicBackupFileMode.entries.firstOrNull {
                it.storedValue == prefs.getString("file_mode", null)
            } ?: PeriodicBackupFileMode.OVERWRITE,
            keepFileCount = prefs.getInt("keep_count", 10).coerceIn(1, 100),
            lastExportStatus = prefs.getString("last_export_status", null),
            lastImportStatus = prefs.getString("last_import_status", null),
            m3uSyncEnabled = prefs.getBoolean("m3u_sync_enabled", false),
            m3uSyncFolder = prefs.getString("m3u_sync_folder", null),
            m3uSyncIntervalMinutes = prefs.getInt("m3u_sync_interval", 60).validatedInterval(),
            lastM3uSyncStatus = prefs.getString("last_m3u_sync_status", null),
            m3uSyncKnownIds = prefs.getStringSet("m3u_sync_known_ids", emptySet()).orEmpty().toSet(),
            lastImportedFingerprint = prefs.getString("last_import_fingerprint", null),
            lastExportedFingerprint = prefs.getString("last_export_fingerprint", null),
        )
    }

    fun update(context: Context, transform: (PeriodicBackupConfig) -> PeriodicBackupConfig) {
        val updated = transform(load(context))
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("export_enabled", updated.exportEnabled)
            .putBoolean("import_enabled", updated.importEnabled)
            .putOptionalString("export_folder", updated.exportFolder)
            .putOptionalString("import_folder", updated.importFolder)
            .putInt("export_interval", updated.exportIntervalMinutes.validatedInterval())
            .putBoolean("pcloud_export_enabled", updated.pCloudExportEnabled)
            .putString("pcloud_export_folder_path", updated.pCloudExportFolderPath.take(512))
            .putInt("pcloud_export_interval", updated.pCloudExportIntervalMinutes.validatedInterval())
            .putOptionalString("last_pcloud_export_status", updated.lastPCloudExportStatus)
            .putInt("import_interval", updated.importIntervalMinutes.validatedInterval())
            .putString("file_mode", updated.fileMode.storedValue)
            .putInt("keep_count", updated.keepFileCount.coerceIn(1, 100))
            .putOptionalString("last_export_status", updated.lastExportStatus)
            .putOptionalString("last_import_status", updated.lastImportStatus)
            .putBoolean("m3u_sync_enabled", updated.m3uSyncEnabled)
            .putOptionalString("m3u_sync_folder", updated.m3uSyncFolder)
            .putInt("m3u_sync_interval", updated.m3uSyncIntervalMinutes.validatedInterval())
            .putOptionalString("last_m3u_sync_status", updated.lastM3uSyncStatus)
            .putStringSet("m3u_sync_known_ids", updated.m3uSyncKnownIds)
            .putOptionalString("last_import_fingerprint", updated.lastImportedFingerprint)
            .putOptionalString("last_export_fingerprint", updated.lastExportedFingerprint)
            .putOptionalString("last_pcloud_export_fingerprint", updated.lastPCloudExportFingerprint)
            .commit()
    }

    fun updateStatus(
        context: Context,
        kind: PeriodicBackupKind,
        status: String,
        fingerprint: String? = null,
    ) {
        update(context) { current ->
            when (kind) {
                PeriodicBackupKind.EXPORT -> current.copy(
                    lastExportStatus = status,
                    lastExportedFingerprint = fingerprint ?: current.lastExportedFingerprint,
                )
                PeriodicBackupKind.PCLOUD_EXPORT -> current.copy(
                    lastPCloudExportStatus = status,
                    lastPCloudExportFingerprint = fingerprint ?: current.lastPCloudExportFingerprint,
                )
                PeriodicBackupKind.IMPORT -> current.copy(
                    lastImportStatus = status,
                    lastImportedFingerprint = fingerprint ?: current.lastImportedFingerprint,
                )
                PeriodicBackupKind.M3U_SYNC -> current.copy(lastM3uSyncStatus = status)
            }
        }
    }

    private fun Int.validatedInterval(): Int = PERIODS_MINUTES.firstOrNull { it == this } ?: 1440

    private fun android.content.SharedPreferences.Editor.putOptionalString(key: String, value: String?) =
        if (value == null) remove(key) else putString(key, value)
}

/** Stores the periodic task's password with a Keystore AES key, outside device backup. */
internal object PeriodicBackupSecretStore {
    private const val KEY_ALIAS = "musicbeat.periodic.backup.password.v1"
    private const val FILE_NAME = "periodic-backup-password.bin"
    private const val IV_SIZE = 12

    @Synchronized
    fun save(context: Context, password: CharArray) {
        require(password.size >= 8) { "Use at least 8 characters for the backup password" }
        val encoder = StandardCharsets.UTF_8.newEncoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        val encoded = encoder.encode(CharBuffer.wrap(password))
        val clear = ByteArray(encoded.remaining()).also(encoded::get)
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            cipher.updateAAD(PASSWORD_AAD)
            val encrypted = cipher.doFinal(clear)
            val stored = ByteBuffer.allocate(1 + cipher.iv.size + encrypted.size)
                .put(cipher.iv.size.toByte())
                .put(cipher.iv)
                .put(encrypted)
                .array()
            try {
                val target = File(context.noBackupFilesDir, FILE_NAME)
                val temp = File(context.noBackupFilesDir, "$FILE_NAME.tmp")
                temp.writeBytes(stored)
                try {
                    Files.move(
                        temp.toPath(),
                        target.toPath(),
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING,
                    )
                } catch (_: Exception) {
                    // Keep the existing password file intact if replacement
                    // fails; the same-filesystem fallback still replaces it.
                    Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
                }
            } finally {
                stored.fill(0)
                encrypted.fill(0)
            }
        } finally {
            clear.fill(0)
            if (encoded.hasArray()) encoded.array().fill(0)
        }
    }

    @Synchronized
    fun read(context: Context): CharArray? {
        val file = File(context.noBackupFilesDir, FILE_NAME)
        if (!file.isFile) return null
        val stored = file.readBytes()
        require(stored.size > 1 + IV_SIZE && stored[0].toInt() == IV_SIZE) { "Saved backup password is invalid" }
        val iv = stored.copyOfRange(1, 1 + IV_SIZE)
        val encrypted = stored.copyOfRange(1 + IV_SIZE, stored.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        cipher.updateAAD(PASSWORD_AAD)
        val clear = cipher.doFinal(encrypted)
        return try {
            val decoded = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(clear))
            CharArray(decoded.remaining()).also(decoded::get)
        } finally {
            clear.fill(0)
            stored.fill(0)
            iv.fill(0)
            encrypted.fill(0)
        }
    }

    @Synchronized
    fun clear(context: Context) {
        File(context.noBackupFilesDir, FILE_NAME).delete()
        runCatching {
            val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (keyStore.containsAlias(KEY_ALIAS)) keyStore.deleteEntry(KEY_ALIAS)
        }
    }

    fun hasPassword(context: Context): Boolean =
        File(context.noBackupFilesDir, FILE_NAME).isFile

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setRandomizedEncryptionRequired(true)
                    .build(),
            )
            generateKey()
        }
    }

    private val PASSWORD_AAD = "musicbeat-periodic-backup-password-v1".toByteArray(StandardCharsets.UTF_8)
}

internal val PERIODS_MINUTES = listOf(5, 10, 30, 60, 360, 720, 1440, 10_080, 43_200)

internal object PeriodicBackupScheduler {
    private const val EXPORT_WORK = "musicbeat-periodic-backup-export-v1"
    private const val PCLOUD_EXPORT_WORK = "musicbeat-periodic-backup-pcloud-export-v1"
    private const val IMPORT_WORK = "musicbeat-periodic-backup-import-v1"
    private const val M3U_SYNC_WORK = "musicbeat-periodic-m3u-sync-v1"
    private const val INPUT_KIND = "kind"

    fun reconcile(context: Context) {
        schedule(context, PeriodicBackupKind.EXPORT, replace = false)
        schedule(context, PeriodicBackupKind.PCLOUD_EXPORT, replace = false)
        schedule(context, PeriodicBackupKind.IMPORT, replace = false)
        schedule(context, PeriodicBackupKind.M3U_SYNC, replace = false)
    }

    fun schedule(context: Context, kind: PeriodicBackupKind, replace: Boolean = true) {
        val config = PeriodicBackupStore.load(context)
        val enabled = kind.isEnabled(config)
        val folder = kind.folder(config)
        if (!enabled || folder.isNullOrBlank() || (kind != PeriodicBackupKind.M3U_SYNC && !PeriodicBackupSecretStore.hasPassword(context))) {
            WorkManager.getInstance(context).cancelUniqueWork(kind.workName())
            return
        }
        val delay = kind.interval(config).toLong()
        val requestBuilder = OneTimeWorkRequestBuilder<PeriodicBackupWorker>()
            .setInputData(Data.Builder().putString(INPUT_KIND, kind.wireValue).build())
            .setInitialDelay(delay, java.util.concurrent.TimeUnit.MINUTES)
        if (kind == PeriodicBackupKind.PCLOUD_EXPORT) {
            requestBuilder.setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build(),
            )
        }
        val request = requestBuilder.build()
        val policy = if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP
        WorkManager.getInstance(context).enqueueUniqueWork(kind.workName(), policy, request)
    }

    fun scheduleM3uSyncNow(context: Context) {
        val config = PeriodicBackupStore.load(context)
        if (!config.m3uSyncEnabled || config.m3uSyncFolder.isNullOrBlank()) return
        val request = OneTimeWorkRequestBuilder<PeriodicBackupWorker>()
            .setInputData(Data.Builder().putString(INPUT_KIND, PeriodicBackupKind.M3U_SYNC.wireValue).build())
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(M3U_SYNC_WORK, ExistingWorkPolicy.REPLACE, request)
    }

    fun schedulePCloudExportNow(context: Context) {
        val config = PeriodicBackupStore.load(context)
        if (!config.pCloudExportEnabled || config.pCloudExportFolderPath.isBlank() ||
            !PeriodicBackupSecretStore.hasPassword(context)
        ) return
        val request = OneTimeWorkRequestBuilder<PeriodicBackupWorker>()
            .setInputData(Data.Builder().putString(INPUT_KIND, PeriodicBackupKind.PCLOUD_EXPORT.wireValue).build())
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(PCLOUD_EXPORT_WORK, ExistingWorkPolicy.REPLACE, request)
    }

    internal fun scheduleNext(context: Context, kind: PeriodicBackupKind) {
        val config = PeriodicBackupStore.load(context)
        if (!kind.isEnabled(config) || kind.folder(config).isNullOrBlank() || (kind != PeriodicBackupKind.M3U_SYNC && !PeriodicBackupSecretStore.hasPassword(context))) return
        val requestBuilder = OneTimeWorkRequestBuilder<PeriodicBackupWorker>()
            .setInputData(Data.Builder().putString(INPUT_KIND, kind.wireValue).build())
            .setInitialDelay(kind.interval(config).toLong(), java.util.concurrent.TimeUnit.MINUTES)
        if (kind == PeriodicBackupKind.PCLOUD_EXPORT) {
            requestBuilder.setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build(),
            )
        }
        val request = requestBuilder.build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(kind.workName(), ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    private fun PeriodicBackupKind.isEnabled(config: PeriodicBackupConfig) = when (this) {
        PeriodicBackupKind.EXPORT -> config.exportEnabled
        PeriodicBackupKind.PCLOUD_EXPORT -> config.pCloudExportEnabled
        PeriodicBackupKind.IMPORT -> config.importEnabled
        PeriodicBackupKind.M3U_SYNC -> config.m3uSyncEnabled
    }

    private fun PeriodicBackupKind.folder(config: PeriodicBackupConfig) = when (this) {
        PeriodicBackupKind.EXPORT -> config.exportFolder
        PeriodicBackupKind.PCLOUD_EXPORT -> config.pCloudExportFolderPath
        PeriodicBackupKind.IMPORT -> config.importFolder
        PeriodicBackupKind.M3U_SYNC -> config.m3uSyncFolder
    }

    private fun PeriodicBackupKind.interval(config: PeriodicBackupConfig) = when (this) {
        PeriodicBackupKind.EXPORT -> config.exportIntervalMinutes
        PeriodicBackupKind.PCLOUD_EXPORT -> config.pCloudExportIntervalMinutes
        PeriodicBackupKind.IMPORT -> config.importIntervalMinutes
        PeriodicBackupKind.M3U_SYNC -> config.m3uSyncIntervalMinutes
    }

    private fun PeriodicBackupKind.workName() = when (this) {
        PeriodicBackupKind.EXPORT -> EXPORT_WORK
        PeriodicBackupKind.PCLOUD_EXPORT -> PCLOUD_EXPORT_WORK
        PeriodicBackupKind.IMPORT -> IMPORT_WORK
        PeriodicBackupKind.M3U_SYNC -> M3U_SYNC_WORK
    }
}

internal class PeriodicBackupWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val kind = PeriodicBackupKind.entries.firstOrNull { it.wireValue == inputData.getString("kind") }
            ?: return Result.failure()
        if (!isConfigured(kind)) {
            PeriodicBackupStore.updateStatus(applicationContext, kind, "Not configured")
            return Result.success()
        }
        try {
            PeriodicBackupExecution.mutex.withLock {
                if (isStopped) return Result.success()
                when (kind) {
                    PeriodicBackupKind.EXPORT -> export()
                    PeriodicBackupKind.PCLOUD_EXPORT -> exportToPCloud()
                    PeriodicBackupKind.IMPORT -> importLatest()
                    PeriodicBackupKind.M3U_SYNC -> syncM3u()
                }
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            PeriodicBackupStore.updateStatus(
                applicationContext,
                kind,
                "Failed: ${error.message ?: error.javaClass.simpleName}".take(500),
            )
        } finally {
            if (!isStopped) PeriodicBackupScheduler.scheduleNext(applicationContext, kind)
        }
        return Result.success()
    }

    private fun isConfigured(kind: PeriodicBackupKind): Boolean {
        val config = PeriodicBackupStore.load(applicationContext)
        val enabled = when (kind) {
            PeriodicBackupKind.EXPORT -> config.exportEnabled
            PeriodicBackupKind.PCLOUD_EXPORT -> config.pCloudExportEnabled
            PeriodicBackupKind.IMPORT -> config.importEnabled
            PeriodicBackupKind.M3U_SYNC -> config.m3uSyncEnabled
        }
        val folder = when (kind) {
            PeriodicBackupKind.EXPORT -> config.exportFolder
            PeriodicBackupKind.PCLOUD_EXPORT -> config.pCloudExportFolderPath
            PeriodicBackupKind.IMPORT -> config.importFolder
            PeriodicBackupKind.M3U_SYNC -> config.m3uSyncFolder
        }
        return enabled && !folder.isNullOrBlank() && (kind == PeriodicBackupKind.M3U_SYNC || PeriodicBackupSecretStore.hasPassword(applicationContext))
    }

    private suspend fun exportToPCloud() {
        val config = PeriodicBackupStore.load(applicationContext)
        val baseUrl = AppSettings.webdavUrl.value
        val username = AppSettings.webdavUsername.value
        val webDavPassword = AppSettings.webdavPassword.value
        require(WebDavConfig.isPCloudEndpoint(baseUrl)) { "Configure an official pCloud WebDAV endpoint first" }
        require(username.isNotBlank() && webDavPassword.isNotBlank()) { "Save your pCloud WebDAV sign-in first" }
        val base = WebDavConfig.normalizeUrl(baseUrl).toHttpUrlOrNull()
            ?: error("The saved pCloud WebDAV address is invalid")
        val segments = validateRemoteFolder(config.pCloudExportFolderPath)
        var folder = base.newBuilder().encodedPath(base.encodedPath.trimEnd('/') + "/").build()
        require(WebDavAuth.isAllowedUrl(folder)) { "pCloud backup folder is outside the configured WebDAV root" }
        for (segment in segments) {
            folder = folder.newBuilder().addPathSegment(segment).addPathSegment("").build()
            require(WebDavAuth.isAllowedUrl(folder)) { "pCloud backup folder is outside the configured WebDAV root" }
            WebDavClient.ensureCollection(folder.toString(), username, webDavPassword).getOrThrow()
        }

        val sharedDir = File(applicationContext.cacheDir, "shared").apply { mkdirs() }
        require(sharedDir.isDirectory) { "Could not create a temporary backup file" }
        val local = File(sharedDir, "pcloud-backup-${UUID.randomUUID()}.json")
        val localUri = FileProvider.getUriForFile(
            applicationContext,
            "${applicationContext.packageName}.fileprovider",
            local,
        )
        val historyPassword = requireNotNull(PeriodicBackupSecretStore.read(applicationContext)) {
            "Set a backup password in periodic backup settings"
        }
        try {
            Backup.exportTo(applicationContext, localUri, historyPassword).getOrThrow()
            val fingerprint = Backup.readStateFingerprint(applicationContext, localUri, historyPassword).getOrThrow()
            val name = if (config.fileMode == PeriodicBackupFileMode.OVERWRITE) {
                "musicbeat-backup-current.json"
            } else {
                "musicbeat-backup-${FILE_STAMP.format(Instant.now())}.json"
            }
            val stageName = "musicbeat-backup-${UUID.randomUUID()}.pending"
            val stage = folder.newBuilder().addPathSegment(stageName).build()
            val destination = folder.newBuilder().addPathSegment(name).build()
            require(WebDavAuth.isAllowedUrl(stage) && WebDavAuth.isAllowedUrl(destination)) {
                "pCloud backup file is outside the configured WebDAV root"
            }
            try {
                FileInputStream(local).use { input ->
                    WebDavClient.putFile(
                        fileUrl = stage.toString(),
                        stream = input,
                        contentLength = local.length(),
                        mimeType = "application/json",
                        username = username,
                        password = webDavPassword,
                        overwrite = false,
                    ).getOrThrow()
                }
                WebDavClient.moveFile(
                    sourceUrl = stage.toString(),
                    destinationUrl = destination.toString(),
                    username = username,
                    password = webDavPassword,
                    overwrite = config.fileMode == PeriodicBackupFileMode.OVERWRITE,
                ).getOrThrow()
            } catch (error: Exception) {
                WebDavClient.deleteFile(stage.toString(), username, webDavPassword)
                throw error
            }
            if (config.fileMode == PeriodicBackupFileMode.KEEP_LIMIT) {
                runCatching { prunePCloudBackups(folder.toString(), username, webDavPassword, config.keepFileCount) }
            }
            PeriodicBackupStore.updateStatus(
                applicationContext,
                PeriodicBackupKind.PCLOUD_EXPORT,
                "Completed ${Instant.now()}",
                fingerprint,
            )
        } finally {
            historyPassword.fill('\u0000')
            local.delete()
        }
    }

    private suspend fun prunePCloudBackups(directoryUrl: String, username: String, password: String, maxFiles: Int) {
        val backups = WebDavClient.listChildren(directoryUrl, username, password).getOrThrow()
            .filter { !it.isCollection && isManagedBackupName(it.displayName) }
            .sortedBy { it.displayName }
        backups.take((backups.size - maxFiles).coerceAtLeast(0)).forEach { old ->
            WebDavClient.deleteFile(old.url, username, password).getOrThrow()
        }
    }

    private fun validateRemoteFolder(raw: String): List<String> {
        val value = raw.trim().trim('/')
        require(value.isNotEmpty() && value.length <= 512 && !value.any(Char::isISOControl)) {
            "Enter a relative pCloud folder path"
        }
        val segments = value.split('/')
        require(segments.size <= 32 && segments.all { it.isNotBlank() && it != "." && it != ".." && '\\' !in it }) {
            "The pCloud folder path contains an invalid segment"
        }
        return segments
    }

    private fun isManagedBackupName(name: String): Boolean =
        name == "musicbeat-backup-current.json" ||
            Regex("""musicbeat-backup-\d{4}-\d{2}-\d{2}-\d{2}-\d{2}-\d{2}-\d{3}\.json""")
                .matches(name)

    private suspend fun export() {
        val config = PeriodicBackupStore.load(applicationContext)
        val root = DocumentFile.fromTreeUri(applicationContext, Uri.parse(requireNotNull(config.exportFolder)))
            ?: error("The selected export folder is unavailable")
        require(root.isDirectory && root.canWrite()) { "The selected export folder is not writable" }
        val password = requireNotNull(PeriodicBackupSecretStore.read(applicationContext)) {
            "Set a backup password in periodic backup settings"
        }
        try {
            val name = if (config.fileMode == PeriodicBackupFileMode.OVERWRITE) {
                "musicbeat-backup-current.json"
            } else {
                "musicbeat-backup-${FILE_STAMP.format(Instant.now())}.json"
            }
            val stageName = "musicbeat-backup-${System.currentTimeMillis()}.pending"
            val stage = root.createFile("application/json", stageName)
                ?: error("The backup folder could not create files")
            var stateFingerprint: String? = null
            try {
                Backup.exportTo(applicationContext, stage.uri, password).getOrThrow()
                stateFingerprint = Backup.readStateFingerprint(applicationContext, stage.uri, password).getOrThrow()
                if (config.fileMode == PeriodicBackupFileMode.OVERWRITE) {
                    val old = root.findFile(name)
                    val previousName = "musicbeat-backup-previous.json"
                    val previous = root.findFile(previousName)
                    if (previous != null && !previous.delete()) error("Could not rotate the previous backup")
                    if (old != null && !old.renameTo(previousName)) {
                        error("This folder provider does not support safe backup replacement")
                    }
                    if (!stage.renameTo(name)) {
                        old?.let { root.findFile(previousName)?.renameTo(name) }
                        error("Could not finish replacing the backup; the prior file was preserved")
                    }
                    root.findFile(previousName)?.delete()
                } else if (!stage.renameTo(name)) {
                    error("Could not finalize the backup file")
                }
                if (config.fileMode == PeriodicBackupFileMode.KEEP_LIMIT) {
                    pruneBackups(root, config.keepFileCount)
                }
            } catch (error: Exception) {
                stage.takeIf { it.exists() && it.name?.endsWith(".pending") == true }?.delete()
                throw error
            }
            PeriodicBackupStore.updateStatus(
                applicationContext,
                PeriodicBackupKind.EXPORT,
                "Completed ${Instant.now()}",
                stateFingerprint,
            )
        } finally {
            password.fill('\u0000')
        }
    }

    private suspend fun importLatest() {
        val config = PeriodicBackupStore.load(applicationContext)
        val root = DocumentFile.fromTreeUri(applicationContext, Uri.parse(requireNotNull(config.importFolder)))
            ?: error("The selected import folder is unavailable")
        require(root.isDirectory && root.canRead()) { "The selected import folder is not readable" }
        val latest = root.listFiles()
            .filter { doc ->
                val name = doc.name.orEmpty()
                doc.isFile && name.startsWith("musicbeat-backup-") && name.endsWith(".json", ignoreCase = true)
            }
            .maxWithOrNull(compareBy<DocumentFile> { it.lastModified() }.thenBy { it.name.orEmpty() })
            ?: error("No MusicBeat backup was found in the selected folder")
        val password = requireNotNull(PeriodicBackupSecretStore.read(applicationContext)) {
            "Set a backup password in periodic backup settings"
        }
        try {
            val fingerprint = Backup.readStateFingerprint(applicationContext, latest.uri, password).getOrThrow()
            val lastFingerprint = PeriodicBackupStore.load(applicationContext).lastImportedFingerprint
            if (fingerprint == lastFingerprint || fingerprint == config.lastExportedFingerprint) {
                PeriodicBackupStore.updateStatus(applicationContext, PeriodicBackupKind.IMPORT, "Already up to date")
                return
            }
            Backup.importFrom(applicationContext, latest.uri, password).getOrThrow()
            PeriodicBackupStore.updateStatus(
                applicationContext,
                PeriodicBackupKind.IMPORT,
                "Imported ${latest.name.orEmpty()} at ${Instant.now()}",
                fingerprint,
            )
        } finally {
            password.fill('\u0000')
        }
    }

    private suspend fun syncM3u() {
        val folder = requireNotNull(PeriodicBackupStore.load(applicationContext).m3uSyncFolder)
        val result = com.music.bitchord.feature.localmusic.data.M3uPlaylistSync.sync(
            applicationContext,
            Uri.parse(folder),
        )
        PeriodicBackupStore.updateStatus(
            applicationContext,
            PeriodicBackupKind.M3U_SYNC,
            "Synced ${result.importedPlaylists} received, ${result.exportedPlaylists} sent, ${result.blockedPlaylists} waiting for local track matches at ${Instant.now()}",
        )
    }

    private fun pruneBackups(root: DocumentFile, maxFiles: Int) {
        val backups = root.listFiles()
            .filter { doc ->
                val name = doc.name.orEmpty()
                doc.isFile && name.startsWith("musicbeat-backup-") && name.endsWith(".json", ignoreCase = true)
            }
            .sortedWith(compareBy<DocumentFile> { it.lastModified() }.thenBy { it.name.orEmpty() })
        backups.take((backups.size - maxFiles).coerceAtLeast(0)).forEach { old -> old.delete() }
    }

    private companion object {
        val FILE_STAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd-HH-mm-ss-SSS")
            .withZone(ZoneOffset.UTC)
    }
}

private object PeriodicBackupExecution {
    val mutex = Mutex()
}
