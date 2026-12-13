package com.example.data.map

import com.example.data.local.CachedOaiRecordDao
import com.example.data.repository.ArchiefRepository
import com.example.domain.map.ArchiveMapFilter
import com.example.domain.map.ArchiveMapPin
import com.example.domain.map.ArchiveMapRepository
import com.example.domain.map.GeoCoordinate
import com.example.domain.map.InstitutionCollectionSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultArchiveMapRepository @Inject constructor(
    private val archiefRepository: ArchiefRepository,
    private val cachedOaiRecordDao: CachedOaiRecordDao
) : ArchiveMapRepository {

    // Verified WGS84 public visitor coordinates for the official Dutch archival institutions in ArchiefRepository.
    private val institutionCoordinates: Map<String, GeoCoordinate> = mapOf(
        "inst_na" to GeoCoordinate(52.0810, 4.3264),      // Nationaal Archief, Den Haag
        "inst_gelders" to GeoCoordinate(51.9765, 5.9154), // Gelders Archief, Arnhem
        "inst_saa" to GeoCoordinate(52.3647, 4.8926),     // Stadsarchief Amsterdam
        "inst_nha" to GeoCoordinate(52.3822, 4.6396),     // Noord-Hollands Archief, Haarlem
        "inst_hua" to GeoCoordinate(52.0879, 5.1213),     // Het Utrechts Archief
        "inst_bhic" to GeoCoordinate(51.6889, 5.3081),    // BHIC, 's-Hertogenbosch
        "inst_za" to GeoCoordinate(51.4997, 3.6137),      // Zeeuws Archief, Middelburg
        "inst_ga" to GeoCoordinate(53.2185, 6.5784),      // Groninger Archieven
        "inst_hni" to GeoCoordinate(51.9110, 4.4717)      // Nieuwe Instituut, Rotterdam
    )

    private val institutionOaiLinks: Map<String, String> = mapOf(
        "inst_na" to "oai_nationaal_archief"
    )

    override fun observeArchivePins(
        filter: ArchiveMapFilter,
        userCoordinate: GeoCoordinate?
    ): Flow<List<ArchiveMapPin>> {
        return cachedOaiRecordDao.observeAllCachedOaiRecords().map { cachedRecords ->
            val countsByEndpoint = cachedRecords.groupingBy { it.endpointId }.eachCount()
            val pins = archiefRepository.heritageOrganizations
                .mapNotNull { org ->
                    val coord = institutionCoordinates[org.id] ?: return@mapNotNull null
                    val endpointId = institutionOaiLinks[org.id]
                    val cachedCount = if (endpointId != null) {
                        countsByEndpoint[endpointId] ?: 0
                    } else {
                        cachedRecords.count { it.institution.contains(org.name, ignoreCase = true) }
                    }
                    ArchiveMapPin(
                        organization = org,
                        coordinate = coord,
                        distanceKm = userCoordinate?.distanceKmTo(coord),
                        linkedOaiEndpointId = endpointId,
                        cachedCollectionRecordCount = cachedCount
                    )
                }
                .filter { pin ->
                    val org = pin.organization
                    val matchesProvince = filter.province == "ALL" || org.province.equals(filter.province, ignoreCase = true)
                    val matchesOai = !filter.oaiSupportedOnly || org.apiPidSupport.contains("OAI-PMH", ignoreCase = true)
                    val q = filter.query.trim()
                    val matchesQuery = q.isBlank() ||
                        org.name.contains(q, ignoreCase = true) ||
                        org.abbreviation.contains(q, ignoreCase = true) ||
                        org.city.contains(q, ignoreCase = true) ||
                        org.province.contains(q, ignoreCase = true) ||
                        org.description.contains(q, ignoreCase = true)
                    matchesProvince && matchesOai && matchesQuery
                }

            if (filter.sortByProximity && userCoordinate != null) {
                pins.sortedBy { it.distanceKm ?: Double.MAX_VALUE }
            } else {
                pins
            }
        }
    }

    override fun resolveInstitutionCoordinate(organizationId: String): GeoCoordinate? =
        institutionCoordinates[organizationId]

    override suspend fun getCollectionSummary(organizationId: String): InstitutionCollectionSummary? {
        val org = archiefRepository.heritageOrganizations.firstOrNull { it.id == organizationId }
            ?: return null
        val endpointId = institutionOaiLinks[org.id]
        val cachedCount = if (endpointId != null) {
            cachedOaiRecordDao.getRecordsOnce(endpointId, "oai_ead", "").size +
                cachedOaiRecordDao.getRecordsOnce(endpointId, "oai_dc", "").size
        } else {
            0
        }
        val protocols = org.apiPidSupport
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }

        return InstitutionCollectionSummary(
            organization = org,
            coordinate = institutionCoordinates[org.id],
            apiProtocols = protocols,
            cachedOaiRecordCount = cachedCount,
            linkedOaiEndpointId = endpointId,
            officialCatalogUrl = org.catalogUrl
        )
    }
}
