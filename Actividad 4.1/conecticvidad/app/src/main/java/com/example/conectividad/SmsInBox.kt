package com.example.conectividad

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

// RETO 6: un DataStore propio, distinto al de la caché del Reto 3
private val Context.smsDataStore by preferencesDataStore(name = "sms_inbox")

/** Una fila del buzón: emisor, cuerpo (ya concatenado) y fecha en milisegundos. */
@Serializable
data class StoredSms(val sender: String, val body: String, val timestamp: Long)

class SmsInbox(context: Context) {
    private val store = context.applicationContext.smsDataStore
    private val key = stringPreferencesKey("messages_json")
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(StoredSms.serializer())

    private fun decode(text: String?): List<StoredSms> =
        if (text == null) emptyList()
        else try { json.decodeFromString(serializer, text) } catch (e: SerializationException) { emptyList() }

    /** Flujo que se vuelve a emitir cada vez que cambia el buzón: la UI se actualiza sola. */
    val messages: Flow<List<StoredSms>> = store.data.map { decode(it[key]) }

    /** Añade el SMS al principio, así la lista queda del más reciente al más antiguo. */
    suspend fun add(sms: StoredSms) {
        store.edit { prefs ->
            prefs[key] = json.encodeToString(serializer, listOf(sms) + decode(prefs[key]))
        }
    }
}