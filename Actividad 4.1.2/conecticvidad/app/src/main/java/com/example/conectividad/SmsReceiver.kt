package com.example.conectividad

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import kotlinx.coroutines.CoroutineScope // RETO 6
import kotlinx.coroutines.Dispatchers // RETO 6
import kotlinx.coroutines.launch // RETO 6

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        if (parts.isEmpty()) return

        // Concatenamos las partes: un SMS largo llega troceado y se guarda ENTERO
        val body = parts.joinToString("") { it.messageBody }
        val sender = parts.firstOrNull()?.originatingAddress ?: "(número desconocido)"
        val timestamp = parts.first().timestampMillis // RETO 6: fecha en que llegó

        SmsBus.publish(sender, body) // el Snackbar sigue funcionando igual

        // RETO 6: guardar en el buzón. Escribir en disco es una corrutina, pero un receptor
        // muere al terminar onReceive: goAsync() lo mantiene vivo hasta llamar a finish().
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                SmsInbox(context).add(StoredSms(sender, body, timestamp))
            } finally {
                pending.finish() // imprescindible, aunque falle el guardado
            }
        }
    }
}