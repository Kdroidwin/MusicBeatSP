package com.music.bitchord.data.sources.lossless

import android.net.Uri
import com.music.bitchord.data.Http
import com.music.bitchord.data.sources.SourceKind
import com.music.bitchord.data.sources.SourceRegistry
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Response
import org.json.JSONObject
import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Raised when Zarz needs the user to pass its browser verification again. */
internal class ZarzVerificationRequired(val challengeUrl: String? = null) : IOException("Verification required")

/** A broker response failed without exposing request URLs, credentials or signed tokens. */
internal class ZarzRequestException(message: String) : IOException(message)

/**
 * Per-provider Zarz session. Session records live only in SourceRegistry's encrypted preferences.
 * The HTTP client is the app's public-internet-only lyrics client, which has no WebDAV credentials,
 * cookies or remote-server authentication interceptors.
 *
 * The protocol follows Laya's GPL-3.0 Tidal/Qobuz integration and the Zarz/Mornye signed-session
 * protocol. Keep provider version strings stable: Zarz binds a session to this value.
 */
internal class ZarzSession(
    private val providerId: String,
    private val appVersion: String,
) {
    private val client = Http.lyricsClient.newBuilder()
        // A provider may keep a response body open while trickling bytes. The
        // resolver has a coroutine deadline, but a call-level bound makes
        // cancellation and the player loading state deterministic as well.
        .callTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        // Zarz signatures and grants are credentials. The API does not need redirects, and
        // OkHttp must never forward those custom headers to a redirect target.
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    private data class Record(
        val installId: String,
        val sessionId: String = "",
        val sessionSecret: String = "",
        val expiresAtMs: Long? = null,
    ) {
        fun usable(now: Long) = sessionId.isNotBlank() && sessionSecret.isNotBlank() &&
            (expiresAtMs == null || now < expiresAtMs)
        fun cleared() = copy(sessionId = "", sessionSecret = "", expiresAtMs = null)
    }

    private val storageKey = "zarz_session_${appVersion.substringBefore('@')}"
    private val mutex = Mutex()
    @Volatile private var record = readRecord() ?: Record(randomHex(16))

    val verified = MutableStateFlow(record.usable(System.currentTimeMillis()))

    fun reload() {
        record = readRecord() ?: record
        verified.value = record.usable(System.currentTimeMillis())
    }

    fun forget() {
        val next = record.cleared()
        if (persist(next)) {
            record = next
            verified.value = false
        }
    }

    /** Bootstrap either grants a session directly or returns a Zarz-hosted verification page. */
    suspend fun verificationUrl(): String = mutex.withLock {
        val url = apiUrl("/bootstrap")
            .newBuilder()
            .addQueryParameter("app_version", appVersion)
            .addQueryParameter("install_id", record.installId)
            .build()
        val response = request("GET", url.toString())
        if (response.code !in 200..299) throw ZarzRequestException("Verification service returned HTTP ${response.code}")
        val body = parseObject(response.body)
        val directId = body.optString("session_id")
        val directSecret = body.optString("session_secret")
        if (directId.isNotBlank() && directSecret.isNotBlank()) {
            save(record.copy(
                sessionId = directId,
                sessionSecret = directSecret,
                expiresAtMs = parseExpiry(body.optString("expires_at")),
            ))
            return@withLock ""
        }

        var challenge = body.optString("auth_url").ifBlank { body.optString("challenge_url") }
        if (challenge.isBlank()) {
            val id = body.optString("challenge_id")
            if (id.isNotBlank()) {
                challenge = apiUrl("/challenge").newBuilder()
                    .addQueryParameter("id", id)
                    .addQueryParameter("cb", "$CALLBACK?cb_version=v2grant")
                    .build().toString()
            }
        }
        val parsed = challenge.toHttpUrlOrNull()
            ?: throw ZarzRequestException("Verification service returned an invalid challenge URL")
        if (!parsed.isHttps || (parsed.host != "zarz.moe" && !parsed.host.endsWith(".zarz.moe"))) {
            throw ZarzRequestException("Verification service returned an unsupported challenge host")
        }
        challenge
    }

    suspend fun completeGrant(grant: String) = mutex.withLock {
        if (grant.length !in 1..2048 || !grant.matches(Regex("[A-Za-z0-9._~+/%=-]+"))) {
            throw ZarzRequestException("Verification returned an invalid grant")
        }
        val body = JSONObject()
            .put("grant", grant)
            .put("install_id", record.installId)
            .put("app_version", appVersion)
            .put("platform", "extension")
            .toString()
        val response = request(
            "POST",
            apiUrl("/session/exchange").toString(),
            body = body,
            headers = mapOf("Content-Type" to "application/json"),
        )
        if (response.code !in 200..299) throw ZarzRequestException("Verification was not accepted (HTTP ${response.code})")
        val fields = parseObject(response.body)
        val id = fields.optString("session_id")
        val secret = fields.optString("session_secret")
        if (id.isBlank() || secret.isBlank()) throw ZarzRequestException("Verification response had no session")
        save(record.copy(sessionId = id, sessionSecret = secret, expiresAtMs = parseExpiry(fields.optString("expires_at"))))
    }

    suspend fun get(path: String): JSONObject = call("GET", path, null, emptyMap())

    suspend fun post(path: String, body: JSONObject, headers: Map<String, String> = emptyMap()): JSONObject =
        call("POST", path, body.toString(), headers)

    private suspend fun call(method: String, path: String, body: String?, extraHeaders: Map<String, String>): JSONObject {
        refreshIfDue()
        var retries = 0
        while (true) {
            val current = record
            if (!current.usable(System.currentTimeMillis())) {
                verified.value = false
                throw ZarzVerificationRequired()
            }
            val now = System.currentTimeMillis()
            val requestPath = "/v2" + path.substringBefore('?')
            val signed = signedHeaders(
                current.sessionId,
                current.sessionSecret,
                appVersion,
                method,
                requestPath,
                body.orEmpty(),
                now,
                randomHex(12),
            )
            val url = apiUrl(path)
            val response = request(method, url.toString(), body, signed + extraHeaders)
            val error = runCatching { parseObject(response.body) }.getOrNull()
            val code = error?.optString("code").orEmpty().uppercase(Locale.ROOT)
            val origin = error?.optString("origin").orEmpty().lowercase(Locale.ROOT)
            when {
                response.code in 200..299 -> return parseObject(response.body)
                response.code == 503 && origin == "provider" && code == "PROVIDER_UNAVAILABLE" && retries < 2 -> {
                    retries++
                    delay(PROVIDER_RETRY_MS)
                }
                (response.code == 401 && code == "SESSION_INVALID") ||
                    (response.code == 428 && code == "VERIFY_REQUIRED") -> {
                    expire(current)
                    throw ZarzVerificationRequired()
                }
                else -> throw ZarzRequestException("Zarz request failed (HTTP ${response.code})")
            }
        }
    }

    /** Best-effort refresh during the last hour, matching the upstream session lifecycle. */
    private suspend fun refreshIfDue() = mutex.withLock {
        val current = record
        val expiry = current.expiresAtMs ?: return@withLock
        val now = System.currentTimeMillis()
        if (!current.usable(now) || expiry - now > REFRESH_WINDOW_MS) return@withLock
        val body = JSONObject().put("install_id", current.installId).toString()
        val signed = signedHeaders(
            current.sessionId,
            current.sessionSecret,
            appVersion,
            "POST",
            "/v2/session/refresh",
            body,
            now,
            randomHex(12),
        )
        runCatching {
            val response = request(
                "POST",
                apiUrl("/session/refresh").toString(),
                body,
                signed + ("Content-Type" to "application/json"),
            )
            if (response.code in 200..299) {
                val fields = parseObject(response.body)
                save(current.copy(
                    sessionId = fields.optString("session_id").ifBlank { current.sessionId },
                    sessionSecret = fields.optString("session_secret").ifBlank { current.sessionSecret },
                    expiresAtMs = parseExpiry(fields.optString("expires_at")) ?: current.expiresAtMs,
                ))
            }
        }
    }

    private fun expire(stale: Record) {
        if (record != stale) return
        val next = stale.cleared()
        if (persist(next)) {
            record = next
            verified.value = false
        }
    }

    private fun save(next: Record) {
        if (!persist(next)) throw ZarzRequestException("Encrypted session storage is unavailable")
        record = next
        verified.value = next.usable(System.currentTimeMillis())
    }

    private fun persist(value: Record): Boolean {
        val json = JSONObject()
            .put("install_id", value.installId)
            .put("session_id", value.sessionId)
            .put("session_secret", value.sessionSecret)
            .put("expires_at_ms", value.expiresAtMs ?: JSONObject.NULL)
            .toString()
        return SourceRegistry.writeProtectedValue(storageKey, json)
    }

    private fun readRecord(): Record? {
        val json = SourceRegistry.readProtectedValue(storageKey)?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return null
        val installId = json.optString("install_id").takeIf { it.matches(Regex("[0-9a-f]{32}")) } ?: randomHex(16)
        val sessionId = json.optString("session_id")
        val secret = json.optString("session_secret")
        val expiry = if (json.isNull("expires_at_ms")) null else json.optLong("expires_at_ms").takeIf { it > 0L }
        return Record(installId, sessionId, secret, expiry)
    }

    private suspend fun request(
        method: String,
        url: String,
        body: String? = null,
        headers: Map<String, String> = emptyMap(),
    ): HttpResult {
        val parsed = url.toHttpUrlOrNull()
            ?: throw ZarzRequestException("Invalid Zarz URL")
        if (!parsed.isHttps || parsed.host != API_HOST) throw ZarzRequestException("Rejected Zarz request host")
        val request = Request.Builder().url(parsed)
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .apply { headers.forEach { (name, value) -> header(name, value) } }
            .apply {
                when (method) {
                    "GET" -> get()
                    "POST" -> post(body.orEmpty().toRequestBody(JSON_MEDIA_TYPE))
                    else -> throw ZarzRequestException("Unsupported Zarz method")
                }
            }
            .build()
        val call = client.newCall(request)
        return suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : okhttp3.Callback {
                override fun onFailure(call: okhttp3.Call, error: IOException) {
                    if (continuation.isActive) continuation.resumeWithException(error)
                }

                override fun onResponse(call: okhttp3.Call, response: Response) {
                    try {
                        val result = response.use { HttpResult(it.code, Http.readBoundedUtf8(it.body, MAX_RESPONSE_BYTES).orEmpty()) }
                        if (continuation.isActive) continuation.resume(result)
                    } catch (error: Exception) {
                        if (continuation.isActive) continuation.resumeWithException(error)
                    }
                }
            })
        }
    }

    private fun apiUrl(path: String) = ("$BASE${if (path.startsWith('/')) path else "/$path"}").toHttpUrlOrNull()
        ?: throw ZarzRequestException("Invalid Zarz endpoint")

    private fun parseObject(text: String): JSONObject = runCatching { JSONObject(text) }
        .getOrElse { throw ZarzRequestException("Zarz returned invalid JSON") }

    private fun parseExpiry(value: String): Long? = value.takeIf(String::isNotBlank)
        ?.let { runCatching { java.time.Instant.parse(it).toEpochMilli() }.getOrNull() }

    companion object {
        private const val BASE = "https://api.zarz.moe/v2"
        private const val API_HOST = "api.zarz.moe"
        const val CALLBACK = "mornye://session-grant"
        private const val SCHEME = "ZARZ-HMAC-V1"
        private const val WINDOW_SECONDS = 300L
        private const val REFRESH_WINDOW_MS = 60 * 60 * 1000L
        private const val PROVIDER_RETRY_MS = 1_500L
        private const val MAX_RESPONSE_BYTES = 2 * 1024 * 1024
        // Zarz's upstream integration pins this protocol's UA to Mornye 5.4.0.
        private const val USER_AGENT = "Mornye/5.4.0"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private val random = SecureRandom()

        fun sessionFor(kind: SourceKind): ZarzSession? = when (kind) {
            SourceKind.TIDAL -> LosslessProvider.Tidal.session
            SourceKind.QOBUZ -> LosslessProvider.Qobuz.session
            else -> null
        }

        fun reloadAll() {
            LosslessProvider.Tidal.session.reload()
            LosslessProvider.Qobuz.session.reload()
        }

        fun grantFrom(url: String): String? {
            val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return null
            if (uri.scheme != "mornye" || uri.host != "session-grant") return null
            return uri.getQueryParameter("grant")?.takeIf { it.isNotBlank() }
        }

        fun sha256Hex(text: String): String = MessageDigest.getInstance("SHA-256")
            .digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(Locale.ROOT, it) }

        internal fun signedHeaders(
            sessionId: String,
            sessionSecret: String,
            appVersion: String,
            method: String,
            path: String,
            body: String,
            nowMs: Long,
            nonce: String,
        ): Map<String, String> {
            val timestamp = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }.format(Date(nowMs))
            val hash = sha256Hex(body)
            val window = (nowMs / 1000L) / WINDOW_SECONDS
            val rolling = hmac(sessionSecret, "$window:$sessionId")
            val signing = listOf(SCHEME, method, path, "", hash, timestamp, nonce, sessionId, appVersion, "extension")
                .joinToString("\n")
            return mapOf(
                "X-Zarz-Session" to sessionId,
                "X-Zarz-Timestamp" to timestamp,
                "X-Zarz-Nonce" to nonce,
                "X-Zarz-Body-SHA256" to hash,
                "X-Zarz-Signature" to hmac(rolling, signing),
                "X-Zarz-App-Version" to appVersion,
                "X-Zarz-Platform" to "extension",
            )
        }

        private fun hmac(key: String, message: String): String {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(key.toByteArray(Charsets.UTF_8), "HmacSHA256"))
            return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(mac.doFinal(message.toByteArray(Charsets.UTF_8)))
        }

        private fun randomHex(bytes: Int): String = ByteArray(bytes).also(random::nextBytes)
            .joinToString("") { "%02x".format(Locale.ROOT, it) }
    }

    private data class HttpResult(val code: Int, val body: String)
}
