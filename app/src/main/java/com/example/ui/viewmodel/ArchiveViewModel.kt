package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ArchiveUiState
import com.example.data.repository.ArchiefRepository
import com.example.data.repository.UserPreferencesRepository
import com.example.util.changeAppLanguage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ArchiveViewModel(
    private val repository: UserPreferencesRepository,
    private val archiefRepository: ArchiefRepository = ArchiefRepository()
) : ViewModel() {

    fun fetchArchiveNews(location: String): Flow<ArchiveUiState> {
        return archiefRepository.fetchArchiveNewsState(location)
    }

    val uiState: StateFlow<ArchiveUiState> = repository.userPreferencesFlow
        .flatMapLatest { prefs ->
            // Konum değiştiği an ilgili arşiv haberlerini ve dili otomatik getir
            fetchArchiveNews(prefs.location)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ArchiveUiState.Loading
        )

    fun onLocationChanged(newLocation: String, newLanguage: String) {
        viewModelScope.launch {
            repository.updateLocationAndLanguage(newLocation, newLanguage)
            // Dil değişimi burada tetiklenebilir
            changeAppLanguage(newLanguage)
        }
    }
}
