package com.example.conectividad

import android.util.Log // RETO 4
import java.io.IOException
import javax.net.ssl.SSLPeerUnverifiedException // RETO 4
import kotlinx.serialization.SerializationException
import retrofit2.HttpException

sealed interface NetworkResult<out T> {
    data class Success<T>(val data: T) : NetworkResult<T>
    data class HttpError(val code: Int, val message: String) : NetworkResult<Nothing>
    data class NetworkError(val cause: Exception) : NetworkResult<Nothing>
    data class SerializationError(val cause: Exception) : NetworkResult<Nothing>
    data class SecurityError(val cause: Exception) : NetworkResult<Nothing> // RETO 4
}

suspend fun <T> safeApiCall(block: suspend () -> T): NetworkResult<T> {
    return try {
        NetworkResult.Success(block())
    } catch (e: HttpException) {          // El servidor respondió 4xx / 5xx
        NetworkResult.HttpError(e.code(), e.message())
    } catch (e: SSLPeerUnverifiedException) { // RETO 4: el certificado no coincide con los pines.
        // Va ANTES de IOException (es su subclase); si no, nunca se alcanzaría.
        // El mensaje lista los hashes reales de la cadena: lo sacamos a Logcat.
        Log.e("Pinning", e.message ?: "Certificate pinning failure")
        NetworkResult.SecurityError(e)
    } catch (e: IOException) {            // Sin red, DNS, timeout...
        NetworkResult.NetworkError(e)
    } catch (e: SerializationException) { // El JSON no encaja con el DTO
        NetworkResult.SerializationError(e)
    }
}