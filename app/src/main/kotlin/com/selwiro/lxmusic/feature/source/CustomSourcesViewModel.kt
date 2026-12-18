package com.selwiro.lxmusic.feature.source

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.selwiro.lxmusic.data.source.CustomSourceException
import com.selwiro.lxmusic.data.source.CustomSourceRepository
import com.selwiro.lxmusic.data.source.CustomSourceStore
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import javax.inject.Inject

@HiltViewModel
class CustomSourcesViewModel @Inject constructor(
    private val repository: CustomSourceRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {
    private val _uiState = MutableStateFlow(CustomSourcesUiState())
    val uiState: StateFlow<CustomSourcesUiState> = _uiState.asStateFlow()

    private var workJob: Job? = null

    init {
        launchWork {}
    }

    fun importFromUri(uri: Uri) {
        launchWork {
            val script = readScriptFromUri(uri)
            importAndActivate(script)
        }
    }

    fun importScript(script: String) {
        launchWork {
            if (script.isBlank()) throw CustomSourceException("Script is empty")
            importAndActivate(script)
        }
    }

    fun useSource(id: String) {
        launchWork { repository.setActive(id) }
    }

    fun removeSource(id: String) {
        launchWork { repository.remove(id) }
    }

    fun retryActive() {
        launchWork { repository.activeState(refresh = true) }
    }

    fun refresh() {
        launchWork { repository.activeState() }
    }

    fun clearActionError() {
        _uiState.update { it.copy(actionError = null) }
    }

    private suspend fun importAndActivate(script: String) {
        val info = repository.importScript(script)
        repository.setActive(info.id)
    }

    private fun launchWork(block: suspend () -> Unit) {
        if (workJob?.isActive == true) return
        workJob = viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, actionError = null) }
            try {
                block()
                _uiState.value = readCurrentState()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isWorking = false,
                        actionError = error.message ?: "Custom source operation failed",
                    )
                }
            }
        }
    }

    private suspend fun readCurrentState(): CustomSourcesUiState {
        val active = repository.activeState()
        return CustomSourcesUiState(
            isLoading = false,
            isWorking = false,
            sources = repository.list(),
            activeId = repository.getActiveId(),
            activeInfo = active.info,
            activeCapabilities = active.capabilities,
            activeError = active.errorMessage,
            actionError = null,
        )
    }

    private fun readScriptFromUri(uri: Uri): String {
        return try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: throw CustomSourceException("Cannot open selected script file")
            stream.use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    output.write(buffer, 0, read)
                    if (output.size() > CustomSourceStore.MAX_SCRIPT_BYTES) {
                        throw CustomSourceException(
                            "Script is too large (max ${CustomSourceStore.MAX_SCRIPT_BYTES} bytes)",
                        )
                    }
                }
                return output.toByteArray().toString(Charsets.UTF_8)
            }
        } catch (error: CustomSourceException) {
            throw error
        } catch (error: Exception) {
            throw CustomSourceException("Failed to read selected script", error)
        }
    }
}
