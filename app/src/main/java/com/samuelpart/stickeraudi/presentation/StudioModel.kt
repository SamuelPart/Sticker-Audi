package com.samuelpart.stickeraudi.presentation

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.samuelpart.stickeraudi.core.media.StickerEncoder
import com.samuelpart.stickeraudi.domain.model.*
import com.samuelpart.stickeraudi.domain.repository.PackRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

@HiltViewModel
class StudioModel @Inject constructor(private val repo: PackRepository, private val encoder: StickerEncoder) : ViewModel() {
    val packs = repo.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val status = MutableStateFlow("")
    val error = MutableStateFlow("")
    val selected = MutableStateFlow<Pack?>(null)
    private var job: Job? = null
    fun cancel() = job?.cancel()
    fun save(name: String, kind: Kind, files: List<Uri>, circle: Boolean, seconds: Int) = work {
        val input = encoder.encode(name, kind, files, circle, seconds) { status.value = "Convirtiendo $it de ${files.size}" }
        status.value = "Guardando…"
        selected.value = repo.save(input).getOrThrow()
    }
    fun delete(pack: Pack) = work {
        repo.delete(pack).getOrThrow()
        selected.value = null
    }
    private fun work(action: suspend () -> Unit) {
        if (job?.isActive == true) return
        job = viewModelScope.launch {
            status.value = "Preparando…"
            try { action() }
            catch (e: CancellationException) { throw e }
            catch (e: OutOfMemoryError) { error.value = "Memoria insuficiente. Prueba archivos más pequeños." }
            catch (e: Exception) { error.value = e.message ?: "No se pudo procesar el paquete" }
            finally { status.value = "" }
        }
    }
}
