package com.music.bitchord.playback.dlna

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkRequest
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.music.bitchord.MainActivity
import com.music.bitchord.R
import com.music.bitchord.data.net.PublicInternetDns
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.xml.SafeXmlParser
import com.music.bitchord.playback.PlaybackService
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.IOException
import java.net.DatagramPacket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import org.w3c.dom.Element

/** Local UPnP AV MediaRenderer that forwards incoming transport commands to the app session. */
class DlnaRendererService : Service() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val alive = AtomicBoolean(false)
    private val workers = ThreadPoolExecutor(
        4, 8, 30L, TimeUnit.SECONDS, LinkedBlockingQueue(24),
    ) { task -> Thread(task, "MusicBeat-DLNA").apply { isDaemon = true } }
    private val serverLock = Any()
    private val acceptedHttpClients = mutableSetOf<Socket>()
    private var httpServer: ServerSocket? = null
    private var ssdpSocket: MulticastSocket? = null
    private var activeHost: Inet4Address? = null
    private var activeInterface: NetworkInterface? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null
    @Volatile private var mediaController: MediaController? = null
    @Volatile private var currentUri: String = ""
    @Volatile private var currentPlaybackUri: Uri? = null
    @Volatile private var currentMetadata = TrackMetadata()
    @Volatile private var nextUri: String = ""
    @Volatile private var nextMetadata = TrackMetadata()
    @Volatile private var mimeType: String = "audio/mpeg"
    @Volatile private var pendingPlay = false
    @Volatile private var pendingMediaItem: MediaItem? = null
    private var muted = false
    private var previousVolume = 0
    private val subscriptions = mutableListOf<Subscription>()
    private val networkRefresh = Runnable {
        if (alive.get()) workers.execute {
            stopNetwork()
            runCatching {
                ensureNetworkServer()
                sendAliveAnnouncements()
            }.onFailure { Log.i(TAG, "UPnP renderer is waiting for the active local network") }
        }
    }
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = scheduleNetworkRefresh()
        override fun onLost(network: Network) = scheduleNetworkRefresh()
        override fun onLinkPropertiesChanged(network: Network, linkProperties: android.net.LinkProperties) = scheduleNetworkRefresh()
    }

    private val udn: String by lazy {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.getString(KEY_UDN, null) ?: "uuid:${UUID.randomUUID()}".also {
            prefs.edit().putString(KEY_UDN, it).apply()
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!AppSettings.dlnaRendererEnabled.value) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (alive.compareAndSet(false, true)) {
            enterForeground()
            registerNetworkCallback()
            connectPlaybackSession()
            workers.execute(::networkStartupLoop)
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        alive.set(false)
        mainHandler.removeCallbacks(networkRefresh)
        runCatching {
            (getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager).unregisterNetworkCallback(networkCallback)
        }
        stopNetwork()
        controllerFuture?.let(MediaController::releaseFuture)
        controllerFuture = null
        mediaController = null
        workers.shutdownNow()
        super.onDestroy()
    }

    private fun connectPlaybackSession() {
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                if (!alive.get()) {
                    MediaController.releaseFuture(future)
                    return@addListener
                }
                val controller = runCatching { future.get() }.getOrNull()
                if (controller == null) {
                    Log.w(TAG, "Could not connect to the local media session")
                    return@addListener
                }
                if (!alive.get()) {
                    controller.release()
                    return@addListener
                }
                mediaController = controller
                val pending = pendingMediaItem
                if (pending != null) {
                    runOnPlayer {
                        it.setMediaItem(pending)
                        if (pendingPlay) {
                            it.prepare()
                            it.play()
                            pendingPlay = false
                        }
                    }
                }
            },
            MoreExecutors.directExecutor(),
        )
    }

    private fun registerNetworkCallback() {
        runCatching {
            val connectivity = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                connectivity.registerDefaultNetworkCallback(networkCallback)
            } else {
                connectivity.registerNetworkCallback(NetworkRequest.Builder().build(), networkCallback)
            }
        }.onFailure { Log.w(TAG, "Could not monitor local network changes", it) }
    }

    private fun scheduleNetworkRefresh() {
        if (!alive.get()) return
        mainHandler.removeCallbacks(networkRefresh)
        mainHandler.postDelayed(networkRefresh, NETWORK_CHANGE_DEBOUNCE_MS)
    }

    private fun networkStartupLoop() {
        while (alive.get()) {
            try {
                ensureNetworkServer()
                sendAliveAnnouncements()
                Thread.sleep(15 * 60 * 1000L)
            } catch (interrupted: InterruptedException) {
                Thread.currentThread().interrupt()
                return
            } catch (error: Exception) {
                Log.w(TAG, "UPnP renderer is waiting for a local network", error)
                stopNetwork()
                try {
                    Thread.sleep(NETWORK_RETRY_MS)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    return
                }
            }
        }
    }

    private fun ensureNetworkServer() = synchronized(serverLock) {
        if (!alive.get()) return@synchronized
        if (httpServer?.isClosed == false && ssdpSocket?.isClosed == false) return@synchronized
        val (host, networkInterface) = chooseLocalNetwork()
            ?: throw IOException("No local Wi-Fi or Ethernet address is available")
        acquireMulticastLock()
        val http = ServerSocket(0, 24, host).apply { soTimeout = 1_000 }
        val ssdp = try {
            MulticastSocket(null).apply {
                reuseAddress = true
                soTimeout = 1_000
                bind(InetSocketAddress(SSDP_PORT))
                joinGroup(InetSocketAddress(SSDP_GROUP, SSDP_PORT), networkInterface)
            }
        } catch (error: Exception) {
            runCatching { http.close() }
            throw error
        }
        httpServer = http
        ssdpSocket = ssdp
        activeHost = host
        activeInterface = networkInterface
        DlnaLanAddress.bind(networkInterface)
        workers.execute { acceptHttp(http) }
        workers.execute { receiveSsdp(ssdp) }
        sendAliveAnnouncements()
        Log.i(TAG, "Advertising UPnP MediaRenderer at ${host.hostAddress}:${http.localPort}")
    }

    private fun stopNetwork() = synchronized(serverLock) {
        sendByebyeAnnouncements()
        runCatching { activeInterface?.let { ssdpSocket?.leaveGroup(InetSocketAddress(SSDP_GROUP, SSDP_PORT), it) } }
        runCatching { ssdpSocket?.close() }
        runCatching { httpServer?.close() }
        acceptedHttpClients.toList().forEach { client -> runCatching { client.close() } }
        acceptedHttpClients.clear()
        ssdpSocket = null
        httpServer = null
        activeHost = null
        activeInterface = null
        DlnaLanAddress.bind(null)
        synchronized(subscriptions) { subscriptions.clear() }
        multicastLock?.let { lock ->
            if (lock.isHeld) runCatching { lock.release() }
        }
        multicastLock = null
    }

    private fun acquireMulticastLock() {
        if (multicastLock?.isHeld == true) return
        val manager = getSystemService(WIFI_SERVICE) as? WifiManager ?: return
        multicastLock = manager.createMulticastLock("MusicBeatSP-DLNA").apply {
            setReferenceCounted(false)
            acquire()
        }
    }

    private fun chooseLocalNetwork(): Pair<Inet4Address, NetworkInterface>? {
        val interfaces = runCatching { NetworkInterface.getNetworkInterfaces().toList() }.getOrDefault(emptyList())
        val candidates = interfaces.asSequence()
            // Never advertise on a cellular, VPN, or otherwise unknown
            // interface. The renderer has no authentication, so it must only
            // bind to a local Wi-Fi/Ethernet segment the user can see.
            .filter { iface ->
                val name = iface.name.lowercase(Locale.ROOT)
                val localNetwork = name.startsWith("wlan") || name.startsWith("wifi") || name.startsWith("eth")
                localNetwork && runCatching { iface.isUp && !iface.isLoopback && !iface.isVirtual }.getOrDefault(false)
            }
            .flatMap { iface -> iface.interfaceAddresses.asSequence().mapNotNull { address ->
                val ip = address.address as? Inet4Address ?: return@mapNotNull null
                if (ip.isLoopbackAddress || ip.isLinkLocalAddress || ip.isAnyLocalAddress) return@mapNotNull null
                ip to iface
            } }
            .toList()
        return candidates.firstOrNull { it.second.name.startsWith("wlan", true) || it.second.name.startsWith("wifi", true) }
            ?: candidates.firstOrNull { it.second.name.startsWith("eth", true) }
    }

    private fun acceptHttp(server: ServerSocket) {
        while (alive.get() && !server.isClosed) {
            try {
                val client = server.accept().apply { soTimeout = HTTP_READ_TIMEOUT_MS }
                val registered = synchronized(serverLock) {
                    if (alive.get() && httpServer === server) {
                        acceptedHttpClients += client
                        true
                    } else {
                        false
                    }
                }
                if (!registered) {
                    runCatching { client.close() }
                    continue
                }
                try {
                    workers.execute { handleHttp(client) }
                } catch (_: RejectedExecutionException) {
                    // A burst of slow local clients must not terminate the
                    // accept loop or grow an unbounded request queue.
                    synchronized(serverLock) { acceptedHttpClients.remove(client) }
                    runCatching { client.close() }
                }
            } catch (_: SocketTimeoutException) {
                // Periodically re-check service state without a separate watcher.
            } catch (error: Exception) {
                if (alive.get() && !server.isClosed) Log.w(TAG, "UPnP HTTP accept failed", error)
                return
            }
        }
    }

    private fun receiveSsdp(socket: MulticastSocket) {
        val buffer = ByteArray(8 * 1024)
        while (alive.get() && !socket.isClosed) {
            try {
                val packet = DatagramPacket(buffer, buffer.size)
                socket.receive(packet)
                if (!sameLan(packet.address)) continue
                val message = String(packet.data, packet.offset, packet.length, StandardCharsets.ISO_8859_1)
                if (!message.startsWith("M-SEARCH", ignoreCase = true)) continue
                val headers = parseHeaders(message.substringAfter('\n', ""))
                if (!headers["man"].orEmpty().contains("ssdp:discover", ignoreCase = true)) continue
                val searchTarget = headers["st"]?.trim().orEmpty()
                matchingTargets(searchTarget).forEach { target ->
                    val response = ssdpResponse(target)
                    val bytes = response.toByteArray(StandardCharsets.ISO_8859_1)
                    socket.send(DatagramPacket(bytes, bytes.size, packet.address, packet.port))
                }
            } catch (_: SocketTimeoutException) {
                // Keepalive thread owns periodic announcements.
            } catch (error: Exception) {
                if (alive.get() && !socket.isClosed) Log.w(TAG, "UPnP SSDP receive failed", error)
                return
            }
        }
    }

    private fun matchingTargets(requested: String): List<String> {
        val all = listOf(
            "upnp:rootdevice",
            udn,
            DEVICE_TYPE,
            AVT_TYPE,
            CONNECTION_TYPE,
            RENDERING_TYPE,
        )
        return when {
            requested.equals("ssdp:all", true) -> all
            requested.equals("upnp:rootdevice", true) -> listOf("upnp:rootdevice")
            requested.equals(udn, true) -> listOf(udn)
            all.any { it.equals(requested, true) } -> listOf(all.first { it.equals(requested, true) })
            else -> emptyList()
        }
    }

    private fun ssdpResponse(target: String): String {
        val host = activeHost?.hostAddress ?: return ""
        val port = httpServer?.localPort ?: return ""
        val usn = if (target == udn) udn else "$udn::$target"
        return "HTTP/1.1 200 OK\r\n" +
            "CACHE-CONTROL: max-age=1800\r\n" +
            "DATE: ${java.time.ZonedDateTime.now(java.time.ZoneOffset.UTC)}\r\n" +
            "EXT:\r\n" +
            "LOCATION: http://$host:$port/device.xml\r\n" +
            "SERVER: Android/1.0 UPnP/1.1 MusicBeatSP/3.5.1\r\n" +
            "ST: $target\r\n" +
            "USN: $usn\r\n\r\n"
    }

    private fun sendAliveAnnouncements() {
        val socket = ssdpSocket ?: return
        val host = activeHost ?: return
        val port = httpServer?.localPort ?: return
        val destination = InetSocketAddress(SSDP_GROUP, SSDP_PORT)
        matchingTargets("ssdp:all").forEach { target ->
            val usn = if (target == udn) udn else "$udn::$target"
            val message = "NOTIFY * HTTP/1.1\r\n" +
                "HOST: ${SSDP_GROUP.hostAddress}:$SSDP_PORT\r\n" +
                "CACHE-CONTROL: max-age=1800\r\n" +
                "LOCATION: http://${host.hostAddress}:$port/device.xml\r\n" +
                "NT: $target\r\n" +
                "NTS: ssdp:alive\r\n" +
                "SERVER: Android/1.0 UPnP/1.1 MusicBeatSP/3.5.1\r\n" +
                "USN: $usn\r\n\r\n"
            val bytes = message.toByteArray(StandardCharsets.ISO_8859_1)
            runCatching { socket.send(DatagramPacket(bytes, bytes.size, destination)) }
        }
    }

    private fun sendByebyeAnnouncements() {
        val socket = ssdpSocket ?: return
        matchingTargets("ssdp:all").forEach { target ->
            val usn = if (target == udn) udn else "$udn::$target"
            val bytes = "NOTIFY * HTTP/1.1\r\nHOST: ${SSDP_GROUP.hostAddress}:$SSDP_PORT\r\nNT: $target\r\nNTS: ssdp:byebye\r\nUSN: $usn\r\n\r\n"
                .toByteArray(StandardCharsets.ISO_8859_1)
            runCatching { socket.send(DatagramPacket(bytes, bytes.size, InetSocketAddress(SSDP_GROUP, SSDP_PORT))) }
        }
    }

    private fun handleHttp(client: Socket) {
        try {
            client.use { socket ->
                try {
                    val remote = socket.inetAddress ?: return
                    if (!sameLan(remote)) {
                        writeResponse(socket, 403, "Forbidden", "text/plain", "Local network only")
                        return
                    }
                    val input = BufferedInputStream(socket.getInputStream())
                    val output = BufferedOutputStream(socket.getOutputStream())
                    val requestLine = readLine(input) ?: return
                    val parts = requestLine.split(' ', limit = 3)
                    if (parts.size < 2) {
                        writeResponse(socket, 400, "Bad Request", "text/plain", "")
                        return
                    }
                    val method = parts[0].uppercase(Locale.ROOT)
                    val path = Uri.parse(parts[1]).encodedPath.orEmpty()
                    val headers = linkedMapOf<String, String>()
                    var headerBytes = 0
                    var headerCount = 0
                    while (true) {
                        val line = readLine(input) ?: return
                        headerBytes += line.length + 2
                        headerCount++
                        if (headerBytes > MAX_HTTP_HEADER_BYTES || headerCount > MAX_HTTP_HEADER_COUNT) {
                            writeResponse(output, 431, "Request Header Fields Too Large", "text/plain", "")
                            return
                        }
                        if (line.isEmpty()) break
                        val split = line.indexOf(':')
                        if (split > 0) headers[line.substring(0, split).trim().lowercase(Locale.ROOT)] = line.substring(split + 1).trim()
                    }
                    if (!alive.get()) return
                    when (method) {
                        "GET", "HEAD" -> handleGet(path, method == "HEAD", output)
                        "POST" -> {
                            if (headers.containsKey("transfer-encoding")) {
                                writeResponse(output, 400, "Bad Request", "text/plain", "")
                                return
                            }
                            val size = headers["content-length"]?.toIntOrNull()
                                ?: run { writeResponse(output, 411, "Length Required", "text/plain", ""); return }
                            if (size < 0) {
                                writeResponse(output, 400, "Bad Request", "text/plain", "")
                                return
                            }
                            if (size > MAX_SOAP_BYTES) {
                                writeResponse(output, 413, "Payload Too Large", "text/plain", "")
                                return
                            }
                            val body = ByteArray(size)
                            var offset = 0
                            while (offset < size) {
                                val count = input.read(body, offset, size - offset)
                                if (count < 0) throw IOException("Incomplete SOAP request")
                                offset += count
                            }
                            if (!alive.get()) return
                            val reply = handleSoap(path, headers, String(body, StandardCharsets.UTF_8), remote)
                            writeResponse(output, reply.status, reply.reason, "text/xml; charset=\"utf-8\"", reply.body)
                        }
                        "SUBSCRIBE" -> handleSubscribe(path, headers, remote, output)
                        "UNSUBSCRIBE" -> handleUnsubscribe(headers, output)
                        else -> writeResponse(output, 405, "Method Not Allowed", "text/plain", "")
                    }
                } catch (error: Exception) {
                    if (alive.get()) Log.w(TAG, "UPnP HTTP request failed", error)
                    runCatching { writeResponse(socket, 500, "Internal Server Error", "text/plain", "") }
                }
            }
        } finally {
            synchronized(serverLock) { acceptedHttpClients.remove(client) }
        }
    }

    private fun handleGet(path: String, headOnly: Boolean, output: BufferedOutputStream) {
        val body = when (path) {
            "/device.xml" -> deviceDescription()
            "/scpd/avtransport.xml" -> AVTRANSPORT_SCPD
            "/scpd/connectionmanager.xml" -> CONNECTION_MANAGER_SCPD
            "/scpd/renderingcontrol.xml" -> RENDERING_CONTROL_SCPD
            else -> null
        }
        if (body == null) {
            writeResponse(output, 404, "Not Found", "text/plain", "")
        } else if (headOnly) {
            writeResponse(output, 200, "OK", "text/xml; charset=utf-8", "", body.toByteArray(StandardCharsets.UTF_8).size)
        } else {
            writeResponse(output, 200, "OK", "text/xml; charset=utf-8", body)
        }
    }

    private fun deviceDescription(): String {
        val base = "http://${activeHost?.hostAddress}:${httpServer?.localPort}"
        return """<?xml version="1.0" encoding="utf-8"?>
<root xmlns="urn:schemas-upnp-org:device-1-0"><specVersion><major>1</major><minor>1</minor></specVersion><URLBase>$base/</URLBase><device><deviceType>$DEVICE_TYPE</deviceType><friendlyName>MusicBeatSP</friendlyName><manufacturer>MusicBeatSP</manufacturer><manufacturerURL>https://github.com/Kdroidwin/MusicBeatSP</manufacturerURL><modelDescription>MusicBeatSP UPnP MediaRenderer</modelDescription><modelName>MusicBeatSP</modelName><modelNumber>3.5.1</modelNumber><UDN>$udn</UDN><serviceList>
<service><serviceType>$AVT_TYPE</serviceType><serviceId>urn:upnp-org:serviceId:AVTransport</serviceId><SCPDURL>/scpd/avtransport.xml</SCPDURL><controlURL>/ctl/avtransport</controlURL><eventSubURL>/evt/avtransport</eventSubURL></service>
<service><serviceType>$CONNECTION_TYPE</serviceType><serviceId>urn:upnp-org:serviceId:ConnectionManager</serviceId><SCPDURL>/scpd/connectionmanager.xml</SCPDURL><controlURL>/ctl/connectionmanager</controlURL><eventSubURL>/evt/connectionmanager</eventSubURL></service>
<service><serviceType>$RENDERING_TYPE</serviceType><serviceId>urn:upnp-org:serviceId:RenderingControl</serviceId><SCPDURL>/scpd/renderingcontrol.xml</SCPDURL><controlURL>/ctl/renderingcontrol</controlURL><eventSubURL>/evt/renderingcontrol</eventSubURL></service>
</serviceList></device></root>""".trimIndent()
    }

    private fun handleSoap(path: String, headers: Map<String, String>, body: String, remote: InetAddress): HttpReply {
        if (!alive.get()) return HttpReply(503, "Service Unavailable", "")
        if (body.length > MAX_SOAP_BYTES) return HttpReply(413, "Payload Too Large", "")
        val actionHeader = headers["soapaction"].orEmpty().trim().trim('"')
        val action = actionHeader.substringAfterLast('#').ifBlank { return fault(401, "Invalid Action") }
        val serviceType = when (path) {
            "/ctl/avtransport" -> AVT_TYPE
            "/ctl/connectionmanager" -> CONNECTION_TYPE
            "/ctl/renderingcontrol" -> RENDERING_TYPE
            else -> return fault(401, "Invalid Action")
        }
        val values = parseActionArguments(body, action) ?: return fault(402, "Invalid Args")
        if (values["InstanceID"]?.toIntOrNull()?.let { it != 0 } == true) return fault(718, "Invalid InstanceID")
        val output = try {
            when (path) {
                "/ctl/avtransport" -> handleAvTransport(action, values, remote)
                "/ctl/connectionmanager" -> handleConnectionManager(action, values)
                else -> handleRenderingControl(action, values)
            }
        } catch (error: UnsupportedOperationException) {
            return fault(401, error.message ?: "Invalid Action")
        } catch (error: IllegalArgumentException) {
            return fault(402, error.message ?: "Invalid Args")
        } catch (error: Exception) {
            Log.w(TAG, "UPnP action $action failed", error)
            return fault(501, "Action Failed")
        }
        notifySubscriptions()
        return HttpReply(200, "OK", soapEnvelope("${action}Response", serviceType, output))
    }

    private fun validatedMediaUri(value: String): String {
        if (value.length > MAX_URI_LENGTH) throw IllegalArgumentException("URI is too long")
        if (DlnaUriSafety.hasControlCharacters(value)) {
            throw IllegalArgumentException("URI must not contain control characters")
        }
        val normalized = value.trim()
        if (normalized.isEmpty()) throw IllegalArgumentException("Media URI is empty")
        if (DlnaUriSafety.requestTarget(Uri.parse(normalized)) == null) {
            throw IllegalArgumentException("URI contains characters invalid in an HTTP request target")
        }
        return normalized
    }

    private fun handleAvTransport(action: String, values: Map<String, String>, remote: InetAddress): String = when (action) {
        "SetAVTransportURI" -> {
            val rawUri = validatedMediaUri(values["CurrentURI"].orEmpty())
            val parsed = Uri.parse(rawUri)
            val scheme = parsed.scheme?.lowercase(Locale.ROOT)
            if (scheme !in setOf("http", "https")) throw IllegalArgumentException("Only HTTP(S) media URIs are supported")
            if (parsed.host.isNullOrBlank() || parsed.encodedAuthority?.contains('@') == true) throw IllegalArgumentException("Invalid media URI")
            if (scheme == "http" && !isHostOnSameLan(parsed.host!!, remote)) {
                throw IllegalArgumentException("Cleartext media must be on the sender's local network")
            }
            if (scheme == "https" && !isPublicHttpsHost(parsed.host!!)) {
                throw IllegalArgumentException("HTTPS media must resolve to a public Internet address")
            }
            currentUri = rawUri
            currentMetadata = parseDidl(values["CurrentURIMetaData"].orEmpty())
            mimeType = currentMetadata.mimeType.ifBlank { mimeFromUri(parsed) }
            currentPlaybackUri = when (scheme) {
                "http" -> parsed.buildUpon().scheme(DLNA_HTTP_SCHEME).build()
                else -> parsed.buildUpon().scheme(DLNA_HTTPS_SCHEME).build()
            }
            val item = buildMediaItem(currentPlaybackUri!!, currentMetadata, mimeType)
            pendingMediaItem = item
            pendingPlay = false
            runOnPlayer { player ->
                player.setMediaItem(item)
                if (player.isPlaying) player.pause()
            }
            ""
        }
        "SetNextAVTransportURI" -> {
            val rawUri = values["NextURI"].orEmpty()
            if (DlnaUriSafety.hasControlCharacters(rawUri)) {
                throw IllegalArgumentException("URI must not contain control characters")
            }
            if (rawUri.isNotBlank()) {
                val safeRawUri = validatedMediaUri(rawUri)
                val uri = Uri.parse(safeRawUri)
                val scheme = uri.scheme?.lowercase(Locale.ROOT)
                if (scheme !in setOf("http", "https") || uri.host.isNullOrBlank() || uri.encodedAuthority?.contains('@') == true) throw IllegalArgumentException("Invalid next URI")
                if (scheme == "http" && !isHostOnSameLan(uri.host!!, remote)) throw IllegalArgumentException("Cleartext media must be on the sender's local network")
                if (scheme == "https" && !isPublicHttpsHost(uri.host!!)) throw IllegalArgumentException("HTTPS media must resolve to a public Internet address")
                nextUri = safeRawUri
            } else {
                nextUri = ""
            }
            nextMetadata = parseDidl(values["NextURIMetaData"].orEmpty())
            ""
        }
        "Play" -> {
            if (currentUri.isBlank()) throw IllegalArgumentException("No media URI has been set")
            pendingPlay = true
            runOnPlayer { player ->
                if (player.mediaItemCount == 0 || player.currentMediaItem?.mediaId != pendingMediaItem?.mediaId) {
                    pendingMediaItem?.let(player::setMediaItem)
                }
                if (player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED) player.prepare()
                player.play()
                pendingPlay = false
            }
            ""
        }
        "Pause" -> { pendingPlay = false; runOnPlayer { it.pause() }; "" }
        "Stop" -> { pendingPlay = false; runOnPlayer { it.stop() }; "" }
        "Next" -> {
            if (nextUri.isNotBlank()) {
                val next = Uri.parse(nextUri)
                currentUri = nextUri
                currentMetadata = nextMetadata
                mimeType = currentMetadata.mimeType.ifBlank { mimeFromUri(next) }
                currentPlaybackUri = if (next.scheme.equals("http", true)) {
                    next.buildUpon().scheme(DLNA_HTTP_SCHEME).build()
                } else {
                    next.buildUpon().scheme(DLNA_HTTPS_SCHEME).build()
                }
                val item = buildMediaItem(currentPlaybackUri!!, currentMetadata, mimeType)
                pendingMediaItem = item
                nextUri = ""
                runOnPlayer { it.setMediaItem(item); it.prepare(); it.play() }
            } else runOnPlayer { it.seekToNextMediaItem() }
            ""
        }
        "Previous" -> { runOnPlayer { it.seekToPreviousMediaItem() }; "" }
        "Seek" -> {
            val unit = values["Unit"].orEmpty()
            val target = values["Target"].orEmpty()
            val position = if (unit.equals("REL_TIME", true)) parseTimeMillis(target)
                else throw IllegalArgumentException("Unsupported seek unit")
            runOnPlayer { it.seekTo(position) }
            ""
        }
        "GetTransportInfo" -> {
            val state = playerState()
            outputArgs("CurrentTransportState" to state, "CurrentTransportStatus" to "OK", "CurrentSpeed" to "1")
        }
        "GetPositionInfo" -> {
            val snapshot = playerSnapshot()
            outputArgs(
                "Track" to if (currentUri.isBlank()) "0" else "1",
                "TrackDuration" to formatTime(snapshot?.duration ?: -1L),
                "TrackMetaData" to didlMetadata(currentMetadata, currentUri, mimeType),
                "TrackURI" to currentUri,
                "RelTime" to formatTime(snapshot?.position ?: 0L),
                "AbsTime" to formatTime(snapshot?.position ?: 0L),
                "RelCount" to "0",
                "AbsCount" to "0",
            )
        }
        "GetMediaInfo" -> outputArgs(
            "NrTracks" to if (currentUri.isBlank()) "0" else "1",
            "MediaDuration" to formatTime(playerSnapshot()?.duration ?: -1L),
            "CurrentURI" to currentUri,
            "CurrentURIMetaData" to didlMetadata(currentMetadata, currentUri, mimeType),
            "NextURI" to nextUri,
            "NextURIMetaData" to didlMetadata(nextMetadata, nextUri, nextMetadata.mimeType),
            "PlayMedium" to "NETWORK",
            "RecordMedium" to "NOT_IMPLEMENTED",
            "WriteStatus" to "NOT_IMPLEMENTED",
        )
        "GetDeviceCapabilities" -> outputArgs("PlayMedia" to "NETWORK", "RecMedia" to "NOT_IMPLEMENTED", "RecQualityModes" to "NOT_IMPLEMENTED")
        "GetTransportSettings" -> outputArgs("PlayMode" to "NORMAL", "RecQualityMode" to "NOT_IMPLEMENTED")
        "GetCurrentTransportActions" -> {
            val state = playerState()
            outputArgs("Actions" to if (state == "NO_MEDIA_PRESENT") "" else "Play,Pause,Stop,Seek,Next,Previous")
        }
        else -> throw UnsupportedOperationException("Invalid Action")
    }

    private fun handleConnectionManager(action: String, values: Map<String, String>): String = when (action) {
        "GetProtocolInfo" -> outputArgs("Source" to "", "Sink" to "http-get:*:audio/mpeg:*;http-get:*:audio/flac:*;http-get:*:audio/mp4:*;http-get:*:audio/aac:*;http-get:*:audio/ogg:*;http-get:*:audio/wav:*;https-get:*:audio/*:*")
        "GetCurrentConnectionIDs" -> outputArgs("ConnectionIDs" to "0")
        "GetCurrentConnectionInfo" -> outputArgs(
            "RcsID" to "0", "AVTransportID" to "0", "ProtocolInfo" to "http-get:*:$mimeType:*",
            "PeerConnectionManager" to "", "PeerConnectionID" to "-1", "Direction" to "Input", "Status" to if (currentUri.isBlank()) "Unknown" else "OK",
        )
        "PrepareForConnection" -> outputArgs("ConnectionID" to "0", "AVTransportID" to "0", "RcsID" to "0")
        else -> throw UnsupportedOperationException("Invalid Action")
    }

    private fun handleRenderingControl(action: String, values: Map<String, String>): String = synchronized(serverLock) {
        if (!alive.get()) return@synchronized ""
        val audio = getSystemService(AUDIO_SERVICE) as AudioManager
        when (action) {
            "GetVolume" -> outputArgs("CurrentVolume" to getVolumePercent(audio).toString())
            "SetVolume" -> {
                val percent = values["DesiredVolume"]?.toIntOrNull()?.coerceIn(0, 100)
                    ?: throw IllegalArgumentException("Invalid DesiredVolume")
                setVolumePercent(audio, percent)
                ""
            }
            "GetMute" -> outputArgs("CurrentMute" to if (muted) "1" else "0")
            "SetMute" -> {
                val desired = values["DesiredMute"]?.let { it == "1" || it.equals("true", true) }
                    ?: throw IllegalArgumentException("Invalid DesiredMute")
                if (desired && !muted) {
                    previousVolume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                    audio.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
                } else if (!desired && muted) {
                    audio.setStreamVolume(AudioManager.STREAM_MUSIC, previousVolume.coerceAtLeast(1), 0)
                }
                muted = desired
                ""
            }
            else -> throw UnsupportedOperationException("Invalid Action")
        }
    }

    private fun setVolumePercent(audio: AudioManager, percent: Int) {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, (percent * max / 100f).toInt().coerceIn(0, max), 0)
        if (percent > 0) muted = false
    }

    private fun getVolumePercent(audio: AudioManager): Int {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return (audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100f / max).toInt().coerceIn(0, 100)
    }

    private fun buildMediaItem(uri: Uri, metadata: TrackMetadata, type: String): MediaItem {
        val title = metadata.title.ifBlank { uri.lastPathSegment?.substringBefore('?').orEmpty() }.ifBlank { "DLNA stream" }
        val mediaMetadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(metadata.artist.takeIf(String::isNotBlank))
            .setAlbumTitle(metadata.album.takeIf(String::isNotBlank))
            .setArtworkUri(metadata.artworkUri?.takeIf { it.scheme == "https" })
            .build()
        return MediaItem.Builder()
            .setMediaId("dlna:${UUID.randomUUID()}")
            .setUri(uri)
            .setMimeType(type.takeIf { it.contains('/') })
            .setMediaMetadata(mediaMetadata)
            .build()
    }

    private fun runOnPlayer(action: (MediaController) -> Unit): Boolean {
        if (!alive.get()) return false
        val ready = mediaController ?: return false
        if (Looper.myLooper() == Looper.getMainLooper()) {
            if (!alive.get()) return false
            action(ready)
            return true
        }
        val latch = CountDownLatch(1)
        var succeeded = false
        mainHandler.post {
            try {
                if (alive.get()) mediaController?.let { action(it); succeeded = true }
            } catch (error: Exception) {
                Log.w(TAG, "MediaSession command from UPnP failed", error)
            } finally {
                latch.countDown()
            }
        }
        return runCatching { latch.await(PLAYER_COMMAND_TIMEOUT_MS, TimeUnit.MILLISECONDS) && succeeded }.getOrDefault(false)
    }

    private fun <T> queryPlayer(default: T, query: (MediaController) -> T): T {
        if (!alive.get()) return default
        val ready = mediaController ?: return default
        if (Looper.myLooper() == Looper.getMainLooper()) {
            if (!alive.get()) return default
            return runCatching { query(ready) }.getOrDefault(default)
        }
        val latch = CountDownLatch(1)
        var result = default
        mainHandler.post {
            try { if (alive.get()) mediaController?.let { result = query(it) } } catch (error: Exception) {
                Log.w(TAG, "Could not read the local playback state", error)
            } finally { latch.countDown() }
        }
        runCatching { latch.await(PLAYER_COMMAND_TIMEOUT_MS, TimeUnit.MILLISECONDS) }
        return result
    }

    private fun playerState(): String = when {
        currentUri.isBlank() -> "NO_MEDIA_PRESENT"
        queryPlayer(false) { it.isPlaying } -> "PLAYING"
        queryPlayer(Player.STATE_IDLE) { it.playbackState } == Player.STATE_BUFFERING -> "TRANSITIONING"
        queryPlayer(Player.STATE_IDLE) { it.playbackState } == Player.STATE_ENDED -> "STOPPED"
        queryPlayer(false) { it.playWhenReady } -> "TRANSITIONING"
        else -> "PAUSED_PLAYBACK"
    }

    private data class PlayerSnapshot(val position: Long, val duration: Long)

    private fun playerSnapshot(): PlayerSnapshot? = queryPlayer<PlayerSnapshot?>(null) { player ->
        PlayerSnapshot(player.currentPosition.coerceAtLeast(0L), player.duration.takeIf { it >= 0L } ?: -1L)
    }

    private fun parseActionArguments(body: String, action: String): Map<String, String>? = runCatching {
        val document = SafeXmlParser.parse(body, namespaceAware = true) ?: return@runCatching null
        val node = document.getElementsByTagNameNS("*", action).item(0) as? Element ?: return null
        buildMap<String, String> {
            val children = node.childNodes
            for (i in 0 until children.length) {
                val child = children.item(i) as? Element ?: continue
                val key = child.localName ?: child.tagName.substringAfter(':')
                put(key, child.textContent.orEmpty().trim())
            }
        }
    }.getOrNull()

    private fun parseDidl(raw: String): TrackMetadata {
        if (raw.isBlank() || raw == "NOT_IMPLEMENTED") return TrackMetadata()
        return runCatching {
            val document = SafeXmlParser.parse(raw, namespaceAware = true) ?: return@runCatching TrackMetadata()
            fun text(name: String): String = document.getElementsByTagNameNS("*", name).item(0)?.textContent?.trim().orEmpty().take(500)
            val resource = document.getElementsByTagNameNS("*", "res").item(0) as? Element
            val protocolInfo = resource?.getAttribute("protocolInfo").orEmpty()
            val type = protocolInfo.split(':').getOrNull(2)?.substringBefore(';').orEmpty()
            val artwork = document.getElementsByTagNameNS("*", "albumArtURI").item(0)?.textContent?.trim()?.take(2048)
                ?.let(Uri::parse)?.takeIf { it.scheme == "https" }
            TrackMetadata(text("title"), text("artist"), text("album"), artwork, type)
        }.getOrDefault(TrackMetadata())
    }

    private fun mimeFromUri(uri: Uri): String = when (uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase(Locale.ROOT)) {
        "mp3" -> "audio/mpeg"
        "flac" -> "audio/flac"
        "m4a", "mp4" -> "audio/mp4"
        "aac" -> "audio/aac"
        "ogg", "opus" -> "audio/ogg"
        "wav" -> "audio/wav"
        "aiff", "aif" -> "audio/aiff"
        "mp2" -> "audio/mpeg"
        else -> "audio/mpeg"
    }

    private fun didlMetadata(metadata: TrackMetadata, uri: String, type: String): String {
        if (uri.isBlank()) return ""
        val title = metadata.title.ifBlank { Uri.parse(uri).lastPathSegment.orEmpty() }
        return "<DIDL-Lite xmlns=\"urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/\" xmlns:dc=\"http://purl.org/dc/elements/1.1/\" xmlns:upnp=\"urn:schemas-upnp-org:metadata-1-0/upnp/\"><item id=\"0\" parentID=\"0\" restricted=\"1\"><dc:title>${xmlEscape(title)}</dc:title><dc:creator>${xmlEscape(metadata.artist)}</dc:creator><upnp:album>${xmlEscape(metadata.album)}</upnp:album><res protocolInfo=\"http-get:*:${xmlEscape(type.ifBlank { "audio/mpeg" })}:*\">${xmlEscape(uri)}</res></item></DIDL-Lite>"
    }

    private fun parseTimeMillis(value: String): Long {
        val fields = value.trim().split(':')
        if (fields.size !in 2..3) throw IllegalArgumentException("Invalid time")
        val seconds = fields.last().toDoubleOrNull() ?: throw IllegalArgumentException("Invalid time")
        val minutes = fields[fields.lastIndex - 1].toLongOrNull() ?: throw IllegalArgumentException("Invalid time")
        val hours = if (fields.size == 3) fields[0].toLongOrNull() ?: throw IllegalArgumentException("Invalid time") else 0L
        return ((hours * 3600 + minutes * 60) * 1000 + seconds * 1000).toLong().coerceAtLeast(0L)
    }

    private fun formatTime(durationMs: Long): String {
        if (durationMs < 0L) return "00:00:00"
        val seconds = durationMs / 1000
        return "%02d:%02d:%02d".format(Locale.ROOT, seconds / 3600, seconds / 60 % 60, seconds % 60)
    }

    private fun outputArgs(vararg pairs: Pair<String, String>): String = pairs.joinToString("") { (name, value) ->
        "<$name>${xmlEscape(value)}</$name>"
    }

    private fun soapEnvelope(responseName: String, serviceType: String, output: String): String =
        "<?xml version=\"1.0\" encoding=\"utf-8\"?><s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\"><s:Body><u:${responseName} xmlns:u=\"$serviceType\">$output</u:${responseName}></s:Body></s:Envelope>"

    private fun fault(code: Int, description: String) = HttpReply(
        500,
        "Internal Server Error",
        "<?xml version=\"1.0\"?><s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\"><s:Body><s:Fault><faultcode>s:Client</faultcode><faultstring>UPnPError</faultstring><detail><UPnPError xmlns=\"urn:schemas-upnp-org:control-1-0\"><errorCode>$code</errorCode><errorDescription>${xmlEscape(description)}</errorDescription></UPnPError></detail></s:Fault></s:Body></s:Envelope>",
    )

    private fun handleSubscribe(path: String, headers: Map<String, String>, remote: InetAddress, output: BufferedOutputStream) {
        val type = when (path) {
            "/evt/avtransport" -> "avtransport"
            "/evt/connectionmanager" -> "connectionmanager"
            "/evt/renderingcontrol" -> "renderingcontrol"
            else -> { writeResponse(output, 404, "Not Found", "text/plain", ""); return }
        }
        val callbackHeader = headers["callback"]
        if (callbackHeader != null && DlnaUriSafety.hasControlCharacters(callbackHeader)) {
            writeResponse(output, 412, "Precondition Failed", "text/plain", "")
            return
        }
        val callback = callbackHeader?.trim()?.removePrefix("<")?.substringBefore('>')
        val existingSid = headers["sid"]
        if (!existingSid.isNullOrBlank()) {
            val renewed = synchronized(subscriptions) {
                subscriptions.firstOrNull { it.sid == existingSid }?.also {
                    it.expiresAt = System.currentTimeMillis() + subscriptionTimeoutMs(headers["timeout"])
                }
            }
            if (renewed == null) {
                writeResponse(output, 412, "Precondition Failed", "text/plain", "")
            } else {
                val response = "HTTP/1.1 200 OK\r\nSID: $existingSid\r\nTIMEOUT: Second-${subscriptionTimeoutSeconds(headers["timeout"])}\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                output.write(response.toByteArray(StandardCharsets.ISO_8859_1))
                output.flush()
            }
            return
        }
        if (callback.isNullOrBlank() || headers["nt"]?.equals("upnp:event", true) != true) {
            writeResponse(output, 412, "Precondition Failed", "text/plain", "")
            return
        }
        val callbackUri = Uri.parse(callback)
        if (callbackUri.scheme != "http" || callbackUri.host.isNullOrBlank() ||
            DlnaUriSafety.requestTarget(callbackUri) == null ||
            (callbackUri.port != -1 && callbackUri.port !in 1..65_535) ||
            !sameLan(remote) || !isHostOnSameLan(callbackUri.host!!, remote)
        ) {
            writeResponse(output, 412, "Precondition Failed", "text/plain", "")
            return
        }
        // New UPnP subscriptions receive a renderer-generated SID. Do not
        // reflect an untrusted request header into the later NOTIFY request.
        val sid = "uuid:${UUID.randomUUID()}"
        synchronized(serverLock) {
            if (!alive.get()) return
            synchronized(subscriptions) {
                val now = System.currentTimeMillis()
                subscriptions.removeAll { it.expiresAt < now }
                if (subscriptions.none { it.sid == sid } && subscriptions.size >= MAX_SUBSCRIPTIONS) {
                    writeResponse(output, 429, "Too Many Requests", "text/plain", "")
                    return
                }
                subscriptions.removeAll { it.sid == sid }
                subscriptions += Subscription(sid, callback, type, now + subscriptionTimeoutMs(headers["timeout"]))
            }
        }
        val bytes = "HTTP/1.1 200 OK\r\nSID: $sid\r\nTIMEOUT: Second-${subscriptionTimeoutSeconds(headers["timeout"])}\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
            .toByteArray(StandardCharsets.ISO_8859_1)
        output.write(bytes)
        output.flush()
        sendSubscriptionEvent(sid)
    }

    private fun handleUnsubscribe(headers: Map<String, String>, output: BufferedOutputStream) {
        val sid = headers["sid"]
        if (sid.isNullOrBlank()) {
            writeResponse(output, 412, "Precondition Failed", "text/plain", "")
            return
        }
        synchronized(subscriptions) { subscriptions.removeAll { it.sid == sid } }
        writeResponse(output, 200, "OK", "text/plain", "")
    }

    private fun subscriptionTimeoutSeconds(value: String?): Long =
        value.orEmpty().substringAfter('-', "1800").toLongOrNull()?.coerceIn(60L, 86_400L) ?: 1_800L

    private fun subscriptionTimeoutMs(value: String?): Long = subscriptionTimeoutSeconds(value) * 1_000L

    private fun notifySubscriptions() {
        if (!alive.get()) return
        val current = synchronized(subscriptions) {
            val now = System.currentTimeMillis()
            subscriptions.removeAll { it.expiresAt < now }
            subscriptions.toList()
        }
        current.forEach { sendSubscriptionEvent(it.sid) }
    }

    private fun sendSubscriptionEvent(sid: String) {
        if (!alive.get()) return
        val subscription = synchronized(subscriptions) { subscriptions.firstOrNull { it.sid == sid } } ?: return
        val uri = Uri.parse(subscription.callback)
        val host = uri.host ?: return
        val localHost = activeHost
        // Re-resolve on every callback. This prevents a previously accepted
        // hostname from being rebound to a non-local address after subscribe.
        if (localHost == null || !isHostOnSameLan(host, localHost)) {
            synchronized(subscriptions) { subscriptions.removeAll { it.sid == sid } }
            return
        }
        val port = if (uri.port > 0) uri.port else 80
        val path = DlnaUriSafety.requestTarget(uri) ?: run {
            synchronized(subscriptions) { subscriptions.removeAll { it.sid == sid } }
            return
        }
        val state = playerState()
        val position = playerSnapshot()?.position ?: 0L
        val xml = when (subscription.service) {
            "avtransport" -> "<Event xmlns=\"urn:schemas-upnp-org:metadata-1-0/AVT/\"><InstanceID val=\"0\"><TransportState val=\"$state\"/><CurrentTrackURI val=\"${xmlEscape(currentUri)}\"/><RelativeTimePosition val=\"${formatTime(position)}\"/></InstanceID></Event>"
            "renderingcontrol" -> "<Event xmlns=\"urn:schemas-upnp-org:metadata-1-0/RCS/\"><InstanceID val=\"0\"><Mute channel=\"Master\" val=\"${if (muted) 1 else 0}\"/><Volume channel=\"Master\" val=\"${getVolumePercent(getSystemService(AUDIO_SERVICE) as AudioManager)}\"/></InstanceID></Event>"
            else -> "<Event xmlns=\"urn:schemas-upnp-org:metadata-1-0/CM/\"><SourceProtocolInfo val=\"\"/><SinkProtocolInfo val=\"http-get:*:audio/mpeg:*\"/><CurrentConnectionIDs val=\"0\"/></Event>"
        }
        val body = "<?xml version=\"1.0\"?><e:propertyset xmlns:e=\"urn:schemas-upnp-org:event-1-0\"><e:property><LastChange>${xmlEscape(xml)}</LastChange></e:property></e:propertyset>"
        try {
            workers.execute {
                runCatching {
                    if (!alive.get()) return@runCatching
                    Socket().use { socket ->
                        socket.connect(InetSocketAddress(host, port), 1_500)
                        socket.soTimeout = 1_500
                        val bytes = body.toByteArray(StandardCharsets.UTF_8)
                        val request = "NOTIFY $path HTTP/1.1\r\nHOST: $host:$port\r\nCONTENT-TYPE: text/xml; charset=\"utf-8\"\r\nNT: upnp:event\r\nNTS: upnp:propchange\r\nSID: $sid\r\nSEQ: ${subscription.nextSequence()}\r\nCONTENT-LENGTH: ${bytes.size}\r\nCONNECTION: close\r\n\r\n"
                        socket.getOutputStream().apply { write(request.toByteArray(StandardCharsets.ISO_8859_1)); write(bytes); flush() }
                    }
                }
            }
        } catch (_: RejectedExecutionException) {
            // A slow subscriber must not grow the worker queue or break the
            // renderer. Drop the event; the next state change will retry.
        }
    }

    private fun sameLan(address: InetAddress): Boolean {
        if (DlnaUriSafety.isForbiddenAddress(address)) return false
        // The renderer is deliberately bound to one user-visible Wi-Fi or
        // Ethernet interface. Do not let a matching prefix on a VPN, cellular,
        // or another interface authorize a request to that socket.
        val iface = activeInterface ?: return false
        return runCatching {
            iface.isUp && !iface.isLoopback && !iface.isVirtual && iface.interfaceAddresses.any { entry ->
                val local = entry.address
                val remote = address.address
                local is Inet4Address && remote.size == 4 &&
                    inPrefix(local.address, remote, entry.networkPrefixLength.toInt())
            }
        }.getOrDefault(false)
    }

    private fun isHostOnSameLan(host: String, sender: InetAddress): Boolean {
        val addresses = runCatching { InetAddress.getAllByName(host).toList() }.getOrDefault(emptyList())
        val iface = activeInterface ?: return false
        if (DlnaUriSafety.isForbiddenAddress(sender)) return false
        return addresses.any { candidate ->
            candidate is Inet4Address && !DlnaUriSafety.isForbiddenAddress(candidate) && runCatching {
                iface.isUp && !iface.isLoopback && !iface.isVirtual && iface.interfaceAddresses.any { entry ->
                    val local = entry.address
                    local is Inet4Address && inPrefix(local.address, sender.address, entry.networkPrefixLength.toInt()) &&
                        inPrefix(local.address, candidate.address, entry.networkPrefixLength.toInt())
                }
            }.getOrDefault(false)
        }
    }

    private fun isPublicHttpsHost(host: String): Boolean =
        runCatching { PublicInternetDns.lookup(host).isNotEmpty() }.getOrDefault(false)

    private fun inPrefix(local: ByteArray, other: ByteArray, prefixLength: Int): Boolean {
        if (local.size != other.size || prefixLength !in 0..(local.size * 8)) return false
        val wholeBytes = prefixLength / 8
        val partialBits = prefixLength % 8
        for (index in 0 until wholeBytes) if (local[index] != other[index]) return false
        if (partialBits == 0 || wholeBytes >= local.size) return true
        val mask = (0xFF shl (8 - partialBits)) and 0xFF
        return (local[wholeBytes].toInt() and 0xFF and mask) == (other[wholeBytes].toInt() and 0xFF and mask)
    }

    private fun parseHeaders(text: String): Map<String, String> = buildMap {
        text.lineSequence().forEach { line ->
            val index = line.indexOf(':')
            if (index > 0) put(line.substring(0, index).trim().lowercase(Locale.ROOT), line.substring(index + 1).trim())
        }
    }

    private fun readLine(input: BufferedInputStream): String? {
        val line = StringBuilder()
        while (line.length < MAX_HTTP_LINE) {
            val next = input.read()
            if (next < 0) return if (line.isEmpty()) null else line.toString()
            if (next == '\n'.code) return line.toString().removeSuffix("\r")
            line.append(next.toChar())
        }
        throw IOException("HTTP request line is too long")
    }

    private fun writeResponse(socket: Socket, status: Int, reason: String, contentType: String, body: String) {
        writeResponse(BufferedOutputStream(socket.getOutputStream()), status, reason, contentType, body)
    }

    private fun writeResponse(output: BufferedOutputStream, status: Int, reason: String, contentType: String, body: String, explicitLength: Int? = null) {
        val bytes = body.toByteArray(StandardCharsets.UTF_8)
        val header = "HTTP/1.1 $status $reason\r\nContent-Type: $contentType\r\nContent-Length: ${explicitLength ?: bytes.size}\r\nConnection: close\r\nEXT:\r\n\r\n"
        output.write(header.toByteArray(StandardCharsets.ISO_8859_1))
        if (body.isNotEmpty()) output.write(bytes)
        output.flush()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, getString(R.string.dlna_renderer), NotificationManager.IMPORTANCE_LOW))
        }
    }

    private fun enterForeground() {
        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(getString(R.string.dlna_renderer))
            .setContentText(getString(R.string.dlna_renderer_active_notification))
            .setContentIntent(openIntent)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private data class TrackMetadata(
        val title: String = "",
        val artist: String = "",
        val album: String = "",
        val artworkUri: Uri? = null,
        val mimeType: String = "",
    )

    private data class HttpReply(val status: Int, val reason: String, val body: String)

    private class Subscription(val sid: String, val callback: String, val service: String, @Volatile var expiresAt: Long) {
        private var sequence = 0L
        @Synchronized fun nextSequence(): Long = sequence++
    }

    private companion object {
        const val MAX_SUBSCRIPTIONS = 16
        const val TAG = "MusicBeatDLNA"
        const val PREFS_NAME = "dlna_renderer"
        const val KEY_UDN = "stable_udn"
        const val CHANNEL_ID = "dlna_renderer"
        const val NOTIFICATION_ID = 4107
        const val NETWORK_RETRY_MS = 5_000L
        const val NETWORK_CHANGE_DEBOUNCE_MS = 750L
        const val PLAYER_COMMAND_TIMEOUT_MS = 2_500L
        const val HTTP_READ_TIMEOUT_MS = 5_000
        const val MAX_HTTP_LINE = 16 * 1024
        const val MAX_HTTP_HEADER_BYTES = 64 * 1024
        const val MAX_HTTP_HEADER_COUNT = 128
        const val MAX_SOAP_BYTES = 256 * 1024
        const val MAX_URI_LENGTH = 4_096
        const val SUBSCRIPTION_TTL_MS = 30 * 60 * 1000L
        const val SSDP_PORT = 1900
        val SSDP_GROUP: InetAddress = InetAddress.getByName("239.255.255.250")
        const val DEVICE_TYPE = "urn:schemas-upnp-org:device:MediaRenderer:1"
        const val AVT_TYPE = "urn:schemas-upnp-org:service:AVTransport:1"
        const val CONNECTION_TYPE = "urn:schemas-upnp-org:service:ConnectionManager:1"
        const val RENDERING_TYPE = "urn:schemas-upnp-org:service:RenderingControl:1"
        val AVTRANSPORT_SCPD = scpd(
            listOf(
                action("SetAVTransportURI", "InstanceID CurrentURI CurrentURIMetaData"), action("SetNextAVTransportURI", "InstanceID NextURI NextURIMetaData"),
                action("Play", "InstanceID Speed"), action("Pause", "InstanceID"), action("Stop", "InstanceID"), action("Next", "InstanceID"),
                action("Previous", "InstanceID"), action("Seek", "InstanceID Unit Target"), action("GetTransportInfo", "InstanceID", "CurrentTransportState CurrentTransportStatus CurrentSpeed"),
                action("GetPositionInfo", "InstanceID", "Track TrackDuration TrackMetaData TrackURI RelTime AbsTime RelCount AbsCount"),
                action("GetMediaInfo", "InstanceID", "NrTracks MediaDuration CurrentURI CurrentURIMetaData NextURI NextURIMetaData PlayMedium RecordMedium WriteStatus"),
                action("GetDeviceCapabilities", "InstanceID", "PlayMedia RecMedia RecQualityModes"), action("GetTransportSettings", "InstanceID", "PlayMode RecQualityMode"),
                action("GetCurrentTransportActions", "InstanceID", "Actions"),
            ),
            listOf(
                "InstanceID", "CurrentURI", "CurrentURIMetaData", "NextURI", "NextURIMetaData", "Speed", "Unit", "Target",
                "CurrentTransportState", "CurrentTransportStatus", "CurrentSpeed", "Track", "TrackDuration", "TrackMetaData",
                "TrackURI", "RelTime", "AbsTime", "RelCount", "AbsCount", "NrTracks", "MediaDuration", "PlayMedium",
                "RecordMedium", "WriteStatus", "PlayMedia", "RecMedia", "RecQualityModes", "PlayMode", "RecQualityMode",
                "Actions", "TransportState", "TransportStatus", "CurrentTrackURI", "RelativeTimePosition",
            ),
        )
        val CONNECTION_MANAGER_SCPD = scpd(
            listOf(action("GetProtocolInfo", "", "Source Sink"), action("GetCurrentConnectionIDs", "", "ConnectionIDs"), action("GetCurrentConnectionInfo", "ConnectionID", "RcsID AVTransportID ProtocolInfo PeerConnectionManager PeerConnectionID Direction Status"), action("PrepareForConnection", "RemoteProtocolInfo PeerConnectionManager PeerConnectionID Direction", "ConnectionID AVTransportID RcsID")),
            listOf(
                "RemoteProtocolInfo", "PeerConnectionManager", "PeerConnectionID", "Direction", "ConnectionID", "RcsID",
                "AVTransportID", "ProtocolInfo", "Status", "Source", "Sink", "ConnectionIDs", "SourceProtocolInfo",
                "SinkProtocolInfo", "CurrentConnectionIDs",
            ),
        )
        val RENDERING_CONTROL_SCPD = scpd(
            listOf(action("GetVolume", "InstanceID Channel", "CurrentVolume"), action("SetVolume", "InstanceID Channel DesiredVolume"), action("GetMute", "InstanceID Channel", "CurrentMute"), action("SetMute", "InstanceID Channel DesiredMute")),
            listOf("InstanceID", "Channel", "DesiredVolume", "CurrentVolume", "DesiredMute", "CurrentMute", "Mute", "Volume"),
        )

        fun action(name: String, inputs: String, outputs: String = ""): String {
            val args = buildString {
                inputs.split(' ').filter(String::isNotBlank).forEach { append("<argument><name>$it</name><direction>in</direction><relatedStateVariable>$it</relatedStateVariable></argument>") }
                outputs.split(' ').filter(String::isNotBlank).forEach { append("<argument><name>$it</name><direction>out</direction><relatedStateVariable>$it</relatedStateVariable></argument>") }
            }
            return "<action><name>$name</name><argumentList>$args</argumentList></action>"
        }

        fun scpd(actions: List<String>, variables: List<String>): String {
            val state = variables.distinct().joinToString("") { name -> "<stateVariable sendEvents=\"yes\"><name>$name</name><dataType>string</dataType></stateVariable>" }
            return "<?xml version=\"1.0\"?><scpd xmlns=\"urn:schemas-upnp-org:service-1-0\"><specVersion><major>1</major><minor>0</minor></specVersion><actionList>${actions.joinToString("")}</actionList><serviceStateTable>$state</serviceStateTable></scpd>"
        }

        fun xmlEscape(value: String): String = value
            .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            .replace("\"", "&quot;").replace("'", "&apos;")
    }
}
