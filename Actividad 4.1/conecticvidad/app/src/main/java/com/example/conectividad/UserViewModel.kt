package com.example.conectividad

import android.app.Application // RETO 3
import androidx.lifecycle.AndroidViewModel // RETO 3
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface UiState {
    data object Loading : UiState
    // RETO 3: stale = true → son datos de la caché, no recién descargados
    data class Success(val users: List<User>, val stale: Boolean = false) : UiState
    data class Error(val message: String) : UiState
}

// RETO 3: AndroidViewModel nos da el contexto que necesita DataStore
// (viewModel() en NetworkScreen lo crea igual, no hay que tocar nada más)
class UserViewModel(application: Application) : AndroidViewModel(application) {
    private val cache = UserCache(application) // RETO 3

    private val _uiState = MutableStateFlow<UiState>(UiState.Loading)
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    init { fetchUsers() }

    fun fetchUsers() {
        viewModelScope.launch {
            _uiState.value = UiState.Loading
            when (val result = safeApiCall { RetrofitClient.api.getUsers() }) {
                is NetworkResult.Success -> {
                    cache.save(result.data) // RETO 3: guardar cada descarga correcta
                    _uiState.value = UiState.Success(result.data)
                }
                is NetworkResult.HttpError -> _uiState.value = UiState.Error("Error del servidor: ${result.code}")
                is NetworkResult.NetworkError -> {
                    // RETO 3: antes de mostrar el error, probamos con la caché
                    val cached = cache.load()
                    _uiState.value = if (cached != null) UiState.Success(cached, stale = true)
                    else UiState.Error("Sin conexión. Revisa tu red.")
                }
                is NetworkResult.SerializationError -> _uiState.value = UiState.Error("Respuesta inesperada del servidor.")
                is NetworkResult.SecurityError -> _uiState.value =
                    UiState.Error("Conexión no segura: el certificado del servidor no es el esperado.") // RETO 4
            }
        }
    }
}