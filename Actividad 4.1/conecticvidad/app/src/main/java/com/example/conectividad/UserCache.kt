package com.example.conectividad

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

// RETO 3: crea el DataStore (debe ser top-level y único por nombre)
private val Context.dataStore by preferencesDataStore(name = "user_cache")

class UserCache(private val context: Context) {
    private val key = stringPreferencesKey("users_json") // la lista entera vive en un único String
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(User.serializer())

    /** Serializa la lista (objetos → texto JSON) y la guarda. */
    suspend fun save(users: List<User>) {
        context.dataStore.edit { prefs -> prefs[key] = json.encodeToString(serializer, users) }
    }

    /** Lee el texto y lo deserializa. Devuelve null si no hay caché o está corrupta. */
    suspend fun load(): List<User>? {
        val text = context.dataStore.data.first()[key] ?: return null
        return try {
            json.decodeFromString(serializer, text)
        } catch (e: SerializationException) {
            null
        }
    }
}