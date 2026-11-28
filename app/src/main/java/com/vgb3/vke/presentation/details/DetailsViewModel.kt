package com.vgb3.vke.presentation.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vgb3.vke.domain.model.SimilarApp
import com.vgb3.vke.domain.usecase.GetAppDetailsUseCase
import com.vgb3.vke.domain.usecase.GetSimilarAppsUseCase
import com.vgb3.vke.domain.usecase.ObserveAppDetailsUseCase
import com.vgb3.vke.domain.usecase.ToggleWishlistUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel(assistedFactory = DetailsViewModel.Factory::class)
class DetailsViewModel @AssistedInject constructor(
    @Assisted private val appId: String,
    private val getAppDetails: GetAppDetailsUseCase,
    private val getSimilarApps: GetSimilarAppsUseCase,
    private val observeAppDetails: ObserveAppDetailsUseCase,
    private val toggleWishlistUseCase: ToggleWishlistUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow<DetailsUiState>(DetailsUiState.Loading)
    val state: StateFlow<DetailsUiState> = _state.asStateFlow()

    private var loadJob: Job? = null
    private var installJob: Job? = null
    private var observeJob: Job? = null
    private var similarApps: List<SimilarApp> = emptyList()

    init {
        loadDetails()
    }

    fun loadDetails() {
        if (loadJob?.isActive == true) return
        installJob?.cancel()
        installJob = null
        similarApps = emptyList()
        _state.value = DetailsUiState.Loading
        observeDetails()
        loadJob = viewModelScope.launch {
            try {
                getAppDetails(appId)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                _state.value = DetailsUiState.Error
                return@launch
            }

            // Дополнительный каталог не задерживает показ карточки и не скрывает её при ошибке.
            try {
                similarApps = getSimilarApps(appId)
                _state.update { current ->
                    if (current is DetailsUiState.Content) {
                        current.copy(similarApps = similarApps)
                    } else {
                        current
                    }
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                // Карточка остаётся доступной без блока других приложений.
            }
        }
    }

    private fun observeDetails() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            observeAppDetails(appId)
                .catch { _state.value = DetailsUiState.Error }
                .collect { details ->
                    _state.update { current ->
                        if (current is DetailsUiState.Content) {
                            current.copy(details = details, isInWishlist = details.isInWishlist)
                        } else {
                            DetailsUiState.Content(details, similarApps)
                        }
                    }
                }
        }
    }

    fun toggleWishlist() {
        if (_state.value !is DetailsUiState.Content) return
        viewModelScope.launch {
            try {
                toggleWishlistUseCase(appId)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                _state.value = DetailsUiState.Error
            }
        }
    }

    fun onInstallClick() {
        val current = _state.value
        if (current !is DetailsUiState.Content) return

        when (current.installState) {
            is InstallState.Installing -> {
                installJob?.cancel()
                installJob = null
                updateInstallState(InstallState.NotInstalled)
            }
            InstallState.NotInstalled -> {
                // Сразу меняем состояние: повторный тап отменяет даже ещё не запущенную корутину.
                updateInstallState(InstallState.Installing(0))
                installJob = viewModelScope.launch { emulateInstall() }
            }
            InstallState.Installed -> Unit
        }
    }

    private suspend fun emulateInstall() {
        for (progress in 5..100 step 5) {
            delay(150)
            updateInstallState(InstallState.Installing(progress))
        }
        updateInstallState(InstallState.Installed)
    }

    private fun updateInstallState(installState: InstallState) {
        _state.update { current ->
            if (current is DetailsUiState.Content) current.copy(installState = installState) else current
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(appId: String): DetailsViewModel
    }
}
