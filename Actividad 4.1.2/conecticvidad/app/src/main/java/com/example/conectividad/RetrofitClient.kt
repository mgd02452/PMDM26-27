package com.example.conectividad

import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import okhttp3.CertificatePinner // RETO 4
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

object RetrofitClient {
    private const val HOST = "jsonplaceholder.typicode.com" // RETO 4
    private const val BASE_URL = "https://$HOST/"

    // RETO 4: solo aceptamos el servidor si la clave pública de alguno de sus
    // certificados coincide con uno de estos hashes (SHA-256 en Base64).
    // PASO 1: con estos pines falsos la app fallará y Logcat te dirá los reales.
    // PASO 2: sustitúyelos (ver "Cómo obtener el hash").
    private val certificatePinner = CertificatePinner.Builder()
        .add(HOST, "sha256/AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=") // principal (certificado del servidor)
        .add(HOST, "sha256/AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=") // respaldo (CA intermedia)
        .build()

    // Si el servidor añade campos nuevos, no rompemos el parseo
    private val json = Json { ignoreUnknownKeys = true }

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BASIC // En producción: NONE
    }

    private val okHttpClient = OkHttpClient.Builder()
        .certificatePinner(certificatePinner) // RETO 4: activa el pinning
        .addInterceptor(loggingInterceptor)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    val api: ApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL) // HTTPS obligatorio en producción
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(ApiService::class.java)
    }
}