package com.camcore.suite

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Bundle
import android.text.format.Formatter
import android.view.WindowManager
import android.webkit.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import org.java_websocket.WebSocket
import org.java_websocket.handshake.ClientHandshake
import org.java_websocket.server.WebSocketServer
import org.json.JSONArray
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.system.exitProcess

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private var wsServer: CamcoreWsServer? = null
    private var discoverySocket: DatagramSocket? = null
    private var discoveryThread: Thread? = null
    private val discoveryRunning = AtomicBoolean(false)
    private var multicastLock: WifiManager.MulticastLock? = null
    private val wsPort = 8765
    private val discoveryPort = 8766
    private var sessionTerminated = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        webView = WebView(this)
        setContentView(webView)

        setupWebView()
        startWsServer()
        startDiscoveryResponder()
        webView.loadUrl("file:///android_asset/index.html")
    }

    private fun setupWebView() {
        val settings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.mediaPlaybackRequiresUserGesture = false
        settings.allowFileAccess = true

        webView.webChromeClient = object : WebChromeClient() {
            override fun onPermissionRequest(request: PermissionRequest) {
                runOnUiThread { request.grant(request.resources) }
            }
        }

        webView.addJavascriptInterface(AndroidBridge(), "AndroidCamcoreBridge")
    }

    private fun startWsServer() {
        if (sessionTerminated) return
        stopWsServer()
        wsServer = CamcoreWsServer(wsPort)
        wsServer?.isReuseAddr = true
        wsServer?.start()
    }

    private fun stopWsServer() {
        try { wsServer?.stop(100) } catch (_: Exception) {}
        wsServer = null
    }

    private fun startDiscoveryResponder() {
        if (sessionTerminated || discoveryRunning.get()) return
        discoveryRunning.set(true)
        acquireMulticastLock()
        discoveryThread = Thread({
            try {
                DatagramSocket(null).use { socket ->
                    socket.reuseAddress = true
                    socket.broadcast = true
                    socket.bind(InetSocketAddress(discoveryPort))
                    discoverySocket = socket
                    val buf = ByteArray(2048)
                    while (discoveryRunning.get() && !sessionTerminated) {
                        try {
                            val packet = DatagramPacket(buf, buf.size)
                            socket.receive(packet)
                            val msg = String(packet.data, 0, packet.length, Charsets.UTF_8)
                            val json = try { JSONObject(msg) } catch (_: Exception) { null } ?: continue
                            if (json.optString("magic") != "camcore") continue
                            if (json.optString("type") != "discover") continue

                            val localIp = getLocalIpAddress() ?: continue
                            val deviceId = try {
                                android.provider.Settings.Secure.getString(
                                    contentResolver,
                                    android.provider.Settings.Secure.ANDROID_ID
                                )
                            } catch (_: Exception) { null }
                            val offer = JSONObject().apply {
                                put("magic", "camcore")
                                put("type", "offer")
                                put("name", android.os.Build.MODEL ?: "Android")
                                put("deviceId", deviceId ?: android.os.Build.MODEL ?: "android")
                                put("ip", localIp)
                                put("port", wsPort)
                                put("version", 2)
                            }
                            val data = offer.toString().toByteArray(Charsets.UTF_8)
                            val response = DatagramPacket(data, data.size, packet.address, packet.port)
                            try { socket.send(response) } catch (_: Exception) {}
                        } catch (_: Exception) {
                            if (!discoveryRunning.get() || sessionTerminated) break
                        }
                    }
                }
            } catch (_: Exception) {
            } finally {
                discoverySocket = null
                discoveryRunning.set(false)
            }
        }, "camcore-discovery")
        discoveryThread?.isDaemon = true
        discoveryThread?.start()
    }

    private fun stopDiscoveryResponder() {
        discoveryRunning.set(false)
        try { discoverySocket?.close() } catch (_: Exception) {}
        discoverySocket = null
        try { discoveryThread?.interrupt() } catch (_: Exception) {}
        discoveryThread = null
        releaseMulticastLock()
    }

    private fun acquireMulticastLock() {
        try {
            val wm = applicationContext.getSystemService(WIFI_SERVICE) as WifiManager
            if (multicastLock == null) {
                multicastLock = wm.createMulticastLock("camcore-discovery").apply {
                    setReferenceCounted(false)
                }
            }
            multicastLock?.acquire()
        } catch (_: Exception) {}
    }

    private fun releaseMulticastLock() {
        try { multicastLock?.release() } catch (_: Exception) {}
        multicastLock = null
    }

    private fun getLocalIpAddress(): String? {
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
            var fallback: String? = null
            for (iface in interfaces.asSequence()) {
                if (!iface.isUp || iface.isLoopback) continue
                for (addr in iface.inetAddresses.asSequence()) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val host = addr.hostAddress ?: continue
                        if (host == "0.0.0.0") continue
                        // Prioriza a interface Wi-Fi quando existir.
                        if (iface.name.startsWith("wlan")) return host
                        if (fallback == null) fallback = host
                    }
                }
            }
            return fallback
        } catch (_: Exception) {
            return null
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            terminateEverything()
        }
    }

    private fun terminateEverything() {
        sessionTerminated = true
        stopDiscoveryResponder()
        stopWsServer()
        runOnUiThread {
            try {
                webView.loadUrl("about:blank")
                webView.destroy()
            } catch (_: Exception) {}
            finishAffinity()
            exitProcess(0)
        }
    }

    inner class AndroidBridge {
        @JavascriptInterface
        fun requestPermissions() {
            val perms = arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
            val missing = perms.filter {
                ContextCompat.checkSelfPermission(this@MainActivity, it) != PackageManager.PERMISSION_GRANTED
            }
            if (missing.isNotEmpty()) {
                ActivityCompat.requestPermissions(this@MainActivity, missing.toTypedArray(), 101)
            }
        }

        @JavascriptInterface
        fun openExternal(url: String) {
            runOnUiThread {
                try {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    startActivity(intent)
                } catch (_: Exception) {}
            }
        }

        @JavascriptInterface
        fun getServerInfo(): String {
            val wm = applicationContext.getSystemService(WIFI_SERVICE) as WifiManager
            val ip = Formatter.formatIpAddress(wm.connectionInfo.ipAddress)
            val ips = JSONArray().apply { put(ip) }
            return JSONObject().apply {
                put("ips", ips)
                put("port", wsPort)
                put("consumers", wsServer?.consumerCount() ?: 0)
                put("wsRunning", wsServer != null && !sessionTerminated)
                put("deviceName", android.os.Build.MODEL)
            }.toString()
        }

        @JavascriptInterface
        fun setLowBrightness(enable: Boolean) {
            runOnUiThread {
                val lp = window.attributes
                lp.screenBrightness = if (enable) 0.01f else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                window.attributes = lp
            }
        }

        @JavascriptInterface
        fun restartServers() {
            if (!sessionTerminated) {
                startWsServer()
                startDiscoveryResponder()
            }
        }

        @JavascriptInterface
        fun exitAppCompletely() {
            terminateEverything()
        }
    }

    inner class CamcoreWsServer(port: Int) : WebSocketServer(InetSocketAddress(port)) {
        private var producer: WebSocket? = null
        private val consumers = mutableSetOf<WebSocket>()

        fun consumerCount(): Int = synchronized(consumers) { consumers.size }

        override fun onOpen(conn: WebSocket, handshake: ClientHandshake) {
            if (sessionTerminated) { conn.close(); return }
            val uri = handshake.resourceDescriptor ?: ""
            if (uri.contains("role=producer")) {
                producer = conn
                // Re-sincroniza a contagem de consumidores na página do produtor.
                // Necessário quando o cliente conecta antes da página carregar.
                notifyConsumers()
            } else {
                synchronized(consumers) { consumers.add(conn) }
                notifyConsumers()
            }
        }

        override fun onClose(conn: WebSocket, code: Int, reason: String, remote: Boolean) {
            if (conn == producer) producer = null
            synchronized(consumers) { consumers.remove(conn) }
            notifyConsumers()
        }

        override fun onMessage(conn: WebSocket, message: String) {
            if (message.contains("shutdown_session")) {
                synchronized(consumers) { consumers.forEach { try { it.send(message) } catch (_: Exception) {} } }
                terminateEverything()
                return
            }
            if (conn == producer) {
                synchronized(consumers) { consumers.forEach { try { it.send(message) } catch (_: Exception) {} } }
            } else {
                try { producer?.send(message) } catch (_: Exception) {}
            }
        }

        override fun onMessage(conn: WebSocket, message: ByteBuffer) {
            if (conn == producer && !sessionTerminated) {
                synchronized(consumers) {
                    consumers.forEach {
                        try {
                            message.rewind()
                            it.send(message)
                        } catch (_: Exception) {}
                    }
                }
            }
        }

        override fun onError(conn: WebSocket?, ex: Exception) {}
        override fun onStart() {}

        private fun notifyConsumers() {
            val count = consumerCount()
            runOnUiThread {
                if (!sessionTerminated) {
                    webView.evaluateJavascript("window.camcoreConsumersChanged && window.camcoreConsumersChanged($count);", null)
                }
            }
        }
    }
}
