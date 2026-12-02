package com.example.conectividad

import android.Manifest
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pInfo
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

// Android 13+: NEARBY_WIFI_DEVICES; Android 12 o inferior: ubicación
fun wifiDirectPermissions(): List<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        listOf(Manifest.permission.NEARBY_WIFI_DEVICES)
    } else {
        listOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }

@Composable
fun WifiDirectScreen() {
    PermissionsGate( // reutilizamos la puerta de permisos de la Fase 2
        permissions = wifiDirectPermissions(),
        rationale = "Para buscar y conectar dispositivos por Wi-Fi Direct necesitamos tu permiso."
    ) {
        WifiDirectContent()
    }
}

@Composable
private fun WifiDirectContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val peers = remember { mutableStateListOf<WifiP2pDevice>() }
    var connection by remember { mutableStateOf<WifiP2pInfo?>(null) }
    var status by remember { mutableStateOf("") }

    val controller = remember {
        WifiDirectController(
            context = context,
            onPeersChanged = { list -> peers.clear(); peers.addAll(list) },
            onConnectionChanged = { connection = it },
            onStatus = { status = it }
        )
    }
    // Registrar el receptor al entrar y liberarlo (y salir del grupo) al salir
    DisposableEffect(Unit) {
        controller.start()
        onDispose { controller.stop() }
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        if (!controller.isAvailable) {
            Text("Este dispositivo no soporta Wi-Fi Direct.")
            return@Column
        }

        Button(onClick = { controller.discoverPeers() }, modifier = Modifier.fillMaxWidth()) {
            Text("Buscar dispositivos")
        }
        Spacer(Modifier.height(8.dp))

        // Si hay grupo formado: quién soy y qué puedo hacer
        val info = connection
        if (info != null) {
            Text(if (info.isGroupOwner) "Conectado · soy el servidor (group owner)" else "Conectado · soy el cliente")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (info.isGroupOwner) {
                    // El group owner escucha en el ServerSocket
                    Button(onClick = {
                        status = "Esperando mensaje (60 s)…"
                        scope.launch {
                            status = controller.listenForMessage().fold(
                                onSuccess = { "Recibido: $it" },
                                onFailure = { "Error: ${it.message}" }
                            )
                        }
                    }) { Text("Escuchar") }
                } else {
                    // El cliente se conecta a la IP del group owner
                    Button(onClick = {
                        val host = info.groupOwnerAddress?.hostAddress
                        if (host == null) {
                            status = "Sin dirección del servidor"
                        } else {
                            status = "Enviando…"
                            scope.launch {
                                status = controller.sendMessage(host, "Hola desde Wi-Fi Direct").fold(
                                    onSuccess = { "Mensaje enviado" },
                                    onFailure = { "Error: ${it.message}" }
                                )
                            }
                        }
                    }) { Text("Enviar") }
                }
                OutlinedButton(onClick = { controller.disconnect() }) { Text("Desconectar") }
            }
            Spacer(Modifier.height(8.dp))
        }

        LazyColumn(Modifier.weight(1f)) {
            items(peers, key = { it.deviceAddress }) { device ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(device.deviceName.ifBlank { "(sin nombre)" })
                        Text(peerStatusLabel(device.status))
                    }
                    OutlinedButton(
                        onClick = { controller.connect(device) },
                        enabled = device.status == WifiP2pDevice.AVAILABLE
                    ) { Text("Conectar") }
                }
            }
        }
        Text(status)
    }
}

private fun peerStatusLabel(status: Int) = when (status) {
    WifiP2pDevice.CONNECTED -> "Conectado"
    WifiP2pDevice.INVITED -> "Invitado…"
    WifiP2pDevice.FAILED -> "Fallo"
    WifiP2pDevice.AVAILABLE -> "Disponible"
    else -> "No disponible"
}