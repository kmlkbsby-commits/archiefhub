package com.example.domain.map

import kotlinx.coroutines.flow.Flow

interface ArchiveMapRepository {
    fun observeArchivePins(
        filter: ArchiveMapFilter,
        userCoordinate: GeoCoordinate?
    ): Flow<List<ArchiveMapPin>>

    fun resolveInstitutionCoordinate(organizationId: String): GeoCoordinate?

    suspend fun getCollectionSummary(organizationId: String): InstitutionCollectionSummary?
}
