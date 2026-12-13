package com.example.domain.map

import com.example.data.model.HeritageOrganization
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class GeoCoordinate(
    val latitude: Double,
    val longitude: Double
) {
    /**
     * Great-circle Haversine distance in kilometers.
     */
    fun distanceKmTo(other: GeoCoordinate): Double {
        val earthRadiusKm = 6371.0
        val dLat = Math.toRadians(other.latitude - latitude)
        val dLon = Math.toRadians(other.longitude - longitude)
        val lat1 = Math.toRadians(latitude)
        val lat2 = Math.toRadians(other.latitude)
        val a = sin(dLat / 2).pow(2) + cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return earthRadiusKm * c
    }
}

data class ArchiveMapPin(
    val organization: HeritageOrganization,
    val coordinate: GeoCoordinate,
    val distanceKm: Double? = null,
    val linkedOaiEndpointId: String? = null,
    val cachedCollectionRecordCount: Int = 0
)

data class ArchiveMapFilter(
    val query: String = "",
    val province: String = "ALL",
    val sortByProximity: Boolean = false,
    val oaiSupportedOnly: Boolean = false
)

data class InstitutionCollectionSummary(
    val organization: HeritageOrganization,
    val coordinate: GeoCoordinate?,
    val apiProtocols: List<String>,
    val cachedOaiRecordCount: Int,
    val linkedOaiEndpointId: String?,
    val officialCatalogUrl: String
)

sealed interface ArchiveMapUiState {
    data object Loading : ArchiveMapUiState
    data class Empty(
        val filter: ArchiveMapFilter,
        val userCoordinate: GeoCoordinate? = null,
        val locationPermissionGranted: Boolean = false
    ) : ArchiveMapUiState
    data class Success(
        val pins: List<ArchiveMapPin>,
        val selectedPin: ArchiveMapPin?,
        val selectedSummary: InstitutionCollectionSummary?,
        val userCoordinate: GeoCoordinate? = null,
        val locationPermissionGranted: Boolean = false,
        val filter: ArchiveMapFilter = ArchiveMapFilter()
    ) : ArchiveMapUiState
    data class Error(val message: String) : ArchiveMapUiState
}
