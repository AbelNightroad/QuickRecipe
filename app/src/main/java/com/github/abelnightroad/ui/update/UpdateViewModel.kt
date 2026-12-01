package com.github.abelnightroad.ui.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.abelnightroad.data.net.downloadFile
import com.github.abelnightroad.data.settings.UserPreferencesRepository
import com.github.abelnightroad.data.update.UpdateCheckResult
import com.github.abelnightroad.data.update.UpdateChecker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class Available(val version: String, val apkUrl: String, val notes: String) : UpdateState
    data object Downloading : UpdateState
    data object Dismissed : UpdateState

    /** Transient: a forced check found nothing newer (manual-check toast). */
    data object UpToDate : UpdateState
}

class UpdateViewModel(
    private val prefs: UserPreferencesRepository,
    private val currentVersion: String,
    private val cacheDir: File,
    private val install: (File) -> Unit,
    private val checker: UpdateChecker = UpdateChecker(),
    private val download: suspend (String, File) -> Unit = { url, file -> downloadFile(url, file) },
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    /** Startup path passes `force = false` (15-day throttle); the About button passes `true`. */
    fun checkForUpdates(force: Boolean) {
        if (_state.value == UpdateState.Checking || _state.value == UpdateState.Downloading) return
        viewModelScope.launch {
            val lastCheck = prefs.userPreferences.first().lastUpdateCheck
            if (!force && now() - lastCheck < CHECK_INTERVAL_MS) return@launch
            _state.value = UpdateState.Checking
            prefs.recordUpdateCheck(now())
            _state.value = when (val result = checker.check(currentVersion)) {
                UpdateCheckResult.Failed -> UpdateState.Idle
                UpdateCheckResult.UpToDate ->
                    if (force) UpdateState.UpToDate else UpdateState.Idle
                is UpdateCheckResult.UpdateAvailable ->
                    UpdateState.Available(result.version, result.apkUrl, result.notes)
            }
        }
    }

    fun dismiss() {
        _state.value = UpdateState.Dismissed
    }

    fun clearUpToDate() {
        if (_state.value == UpdateState.UpToDate) _state.value = UpdateState.Idle
    }

    fun downloadAndInstall() {
        val available = _state.value as? UpdateState.Available ?: return
        _state.value = UpdateState.Downloading
        viewModelScope.launch {
            val ok = runCatching {
                val target = File(File(cacheDir, "updates"), "quickcook-${available.version}.apk")
                target.parentFile?.mkdirs()
                download(available.apkUrl, target)
                install(target)
            }.isSuccess
            _state.value = if (ok) UpdateState.Dismissed else UpdateState.Idle
        }
    }

    companion object {
        const val CHECK_INTERVAL_MS = 15L * 24 * 60 * 60 * 1000
    }
}
