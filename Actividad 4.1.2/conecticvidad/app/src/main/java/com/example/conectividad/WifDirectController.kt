package com.example.conectividad

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pInfo
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import java.io.IOException
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@SuppressLint("MissingPermission") // canUse() comprueba el permiso antes de cada llamada
class WifiDirectController(
    private val context: Context,
    private val onPeersChanged: (List<WifiP2pDevice>) -> Unit,   // lista de dispositivos cercanos
    private val onConnectionChanged: (WifiP2pInfo?) -> Unit,     // null = sin conexión
    private val onStatus: (String) -> Unit                       // mensajes para la UI
) {
    // El servicio del sistema que gestiona Wi-Fi Direct (null si el móvil no lo soporta)
    private val manager = context.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    // "Canal" de comunicación con el framework: todas las llamadas lo necesitan
    private var channel: WifiP2pManager.Channel? = null
    private var receiverRegistered = false

    val isAvailable: Boolean get() = manager != null

    // ---------- Receptor: Wi-Fi Direct avisa de todo por broadcasts ----------
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            val mgr = manager ?: return
            val ch = channel ?: return
            when (intent.action) {
                // Wi-Fi Direct se activa o desactiva
                WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION -> {
                    val state = intent.getIntExtra(WifiP2pManager.EXTRA_WIFI_STATE, -1)
                    if (state != WifiP2pManager.WIFI_P2P_STATE_ENABLED) {
                        onStatus("Wi-Fi Direct desactivado: activa el Wi-Fi")
                    }
                }
                // Cambió la lista de dispositivos: la pedimos (el broadcast no la trae)
                WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION ->
                    if (canUse()) mgr.requestPeers(ch) { list -> onPeersChanged(list.deviceList.toList()) }
                // Cambió la conexión: preguntamos si hay grupo formado y quién es el group owner
                WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION ->
                    mgr.requestConnectionInfo(ch) { info ->
                        onConnectionChanged(if (info != null && info.groupFormed) info else null)
                    }
            }
        }
    }

    // ---------- Permisos ----------
    private fun canUse(): Boolean {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
            Manifest.permission.NEARBY_WIFI_DEVICES else Manifest.permission.ACCESS_FINE_LOCATION
        return ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }

    // ---------- Ciclo de vida ----------
    fun start() {
        val mgr = manager ?: return
        if (channel == null) channel = mgr.initialize(context, Looper.getMainLooper(), null)
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
            }
            // Son broadcasts del sistema: basta NOT_EXPORTED
            ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            receiverRegistered = true
        }
    }

    fun stop() {
        if (receiverRegistered) {
            context.unregisterReceiver(receiver)
            receiverRegistered = false
        }
        val mgr = manager
        val ch = channel
        if (mgr != null && ch != null && canUse()) {
            mgr.stopPeerDiscovery(ch, null)
            mgr.removeGroup(ch, null) // salir del grupo al cerrar la pantalla
        }
        channel = null
    }

    // ---------- 1. DESCUBRIR ----------
    fun discoverPeers() {
        val mgr = manager
        val ch = channel
        if (mgr == null || ch == null || !canUse()) {
            onStatus("Falta el permiso o Wi-Fi Direct no está disponible")
            return
        }
        mgr.discoverPeers(ch, actionListener("Buscando dispositivos…", "No se pudo buscar"))
    }

    // ---------- 2. CONECTAR ----------
    fun connect(device: WifiP2pDevice) {
        val mgr = manager
        val ch = channel
        if (mgr == null || ch == null || !canUse()) return
        val config = WifiP2pConfig().apply { deviceAddress = device.deviceAddress }
        // El otro móvil verá un diálogo del sistema para aceptar la invitación
        mgr.connect(ch, config, actionListener("Invitación enviada a ${device.deviceName}", "No se pudo conectar"))
    }

    fun disconnect() {
        val mgr = manager
        val ch = channel
        if (mgr != null && ch != null) {
            mgr.removeGroup(ch, actionListener("Desconectado", "No se pudo desconectar"))
        }
    }

    // ---------- 3. ENVIAR (sockets TCP normales) ----------
    /** El group owner abre un ServerSocket y espera. Debe ejecutarse ANTES de que el cliente envíe. */
    suspend fun listenForMessage(): Result<String> = withContext(Dispatchers.IO) { // accept() bloquea
        var server: ServerSocket? = null
        try {
            server = ServerSocket(PORT)
            server.soTimeout = 60_000 // sin esto, accept() esperaría para siempre
            server.accept().use { socket ->
                Result.success(socket.getInputStream().bufferedReader().readText())
            }
        } catch (e: IOException) {
            Result.failure(e)
        } finally {
            server?.close()
        }
    }

    /** El cliente se conecta a la IP del group owner y escribe el mensaje. */
    suspend fun sendMessage(host: String, message: String): Result<Unit> =
        withContext(Dispatchers.IO) { // connect() también bloquea
            try {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(host, PORT), 5_000)
                    socket.getOutputStream().apply {
                        write(message.toByteArray())
                        flush()
                    }
                }
                Result.success(Unit)
            } catch (e: IOException) {
                Result.failure(e)
            }
        }

    // ---------- Utilidades ----------
    private fun actionListener(okMsg: String, failMsg: String) = object : WifiP2pManager.ActionListener {
        override fun onSuccess() = onStatus(okMsg)
        override fun onFailure(reason: Int) = onStatus("$failMsg: ${reasonText(reason)}")
    }

    private fun reasonText(reason: Int) = when (reason) {
        WifiP2pManager.P2P_UNSUPPORTED -> "Wi-Fi Direct no soportado"
        WifiP2pManager.BUSY -> "sistema ocupado, reintenta"
        else -> "error interno"
    }

    companion object {
        const val PORT = 8888
    }
}