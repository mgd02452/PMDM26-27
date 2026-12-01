package com.example.conectividad

import android.Manifest
import android.app.Activity // RETO 2
import android.content.BroadcastReceiver // RETO 2
import android.content.Context // RETO 2
import android.content.Intent // RETO 2
import android.content.IntentFilter // RETO 2
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect // RETO 2
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf // RETO 2
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat // RETO 2
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun SmsScreen() {
    val context = LocalContext.current
    val smsPermission = rememberPermissionState(Manifest.permission.SEND_SMS)
    val receivePermission = rememberPermissionState(Manifest.permission.RECEIVE_SMS)
    val hasTelephony = context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)

    var phone by remember { mutableStateOf("5554") } // 5554 = puerto de consola del primer emulador (= su número por defecto)
    var message by remember { mutableStateOf("Hola desde Android") }
    var status by remember { mutableStateOf("") }
    // RETO 2: partes del SMS que aún esperan confirmación del sistema
    var pendingParts by remember { mutableIntStateOf(0) }

    // RETO 2: receptor del resultado de envío, vivo solo mientras la pantalla está visible
    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                if (resultCode == Activity.RESULT_OK) {
                    pendingParts--
                    // Solo confirmamos cuando han salido TODAS las partes
                    if (pendingParts <= 0) status = smsResultText(Activity.RESULT_OK)
                } else {
                    pendingParts = 0
                    status = smsResultText(resultCode) // el error concreto
                }
            }
        }
        // NOT_EXPORTED: el aviso es interno de nuestra app (el PendingIntent lleva setPackage)
        ContextCompat.registerReceiver(
            context, receiver, IntentFilter(SMS_SENT_ACTION), ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose { context.unregisterReceiver(receiver) } // liberar al salir
    }

    // --- SMS entrantes --------------------------------------------------
    // El receptor publica en SmsBus; aquí nos suscribimos y lo mostramos.
    val incoming by SmsBus.received.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(incoming) {
        val sms = incoming ?: return@LaunchedEffect
        snackbarHostState.showSnackbar("SMS de ${sms.sender}: ${sms.body}")
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = phone, onValueChange = { phone = it },
                label = { Text("Teléfono") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = message, onValueChange = { message = it },
                label = { Text("Mensaje") },
                modifier = Modifier.fillMaxWidth()
            )

            // Opción A: Intent → la app de mensajería, sin permiso
            OutlinedButton(
                onClick = {
                    status = if (sendSmsViaIntent(context, phone, message)) "Abierta la app de mensajería"
                    else "No hay ninguna app de SMS instalada"
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Enviar con Intent (sin permiso)") }

            // Opción B: SmsManager → envío directo, con permiso
            if (smsPermission.status.isGranted) {
                Button(
                    onClick = {
                        // RETO 2: guardamos cuántas confirmaciones esperamos
                        pendingParts = sendSms(context, phone, message)
                        status = "Enviando…" // antes: "en cola"; ahora el receptor lo actualizará
                    },
                    enabled = hasTelephony,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Enviar con SmsManager") }
            } else {
                Button(
                    onClick = { smsPermission.launchPermissionRequest() },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Conceder permiso SEND_SMS") }
            }
            if (!hasTelephony) Text("Este dispositivo no tiene telefonía.")

            // Opción C: recibir los SMS que entran
            if (receivePermission.status.isGranted) {
                Text("Permiso RECEIVE_SMS concedido: tu app ya recibe los SMS entrantes.")
            } else {
                Button(
                    onClick = { receivePermission.launchPermissionRequest() },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Conceder permiso RECEIVE_SMS") }
            }

            Text(status)

            SmsInboxList(Modifier.weight(1f)) // RETO 6: buzón de SMS recibidos
        }
    }
}