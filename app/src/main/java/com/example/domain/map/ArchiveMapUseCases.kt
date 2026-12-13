package com.example.domain.map

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ObserveArchiveMapUseCase @Inject constructor(
    private val archiveMapRepository: ArchiveMapRepository
) {
    operator fun invoke(
        filter: ArchiveMapFilter,
        selectedOrganizationId: String?,
        userCoordinate: GeoCoordinate?,
        locationPermissionGranted: Boolean
    ): Flow<ArchiveMapUiState> {
        return archiveMapRepository.observeArchivePins(filter, userCoordinate).map { pins ->
            if (pins.isEmpty()) {
                ArchiveMapUiState.Empty(
                    filter = filter,
                    userCoordinate = userCoordinate,
                    locationPermissionGranted = locationPermissionGranted
                )
            } else {
                val selectedPin = pins.firstOrNull { it.organization.id == selectedOrganizationId }
                    ?: pins.first()
                val summary = archiveMapRepository.getCollectionSummary(selectedPin.organization.id)
                ArchiveMapUiState.Success(
                    pins = pins,
                    selectedPin = selectedPin,
                    selectedSummary = summary,
                    userCoordinate = userCoordinate,
                    locationPermissionGranted = locationPermissionGranted,
                    filter = filter
                )
            }
        }
    }
}
