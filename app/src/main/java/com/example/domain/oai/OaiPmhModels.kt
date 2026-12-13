package com.example.domain.oai

import com.example.data.model.ArchiveRecord

data class OaiEndpointConfig(
    val id: String,
    val name: String,
    val baseUrl: String,
    val defaultMetadataPrefix: String = "oai_dc",
    val isBuiltIn: Boolean = true,
    val repositoryName: String = name,
    val earliestDatestamp: String? = null,
    val adminEmail: String? = null
) {
    companion object {
        val OFFICIAL_ENDPOINTS = listOf(
            OaiEndpointConfig(
                id = "oai_nationaal_archief",
                name = "Nationaal Archief",
                baseUrl = "https://service.archief.nl/gaf/oai/!open_oai.OAIHandler",
                defaultMetadataPrefix = "oai_ead",
                isBuiltIn = true,
                repositoryName = "Nationaal Archief (Den Haag)"
            ),
            OaiEndpointConfig(
                id = "oai_open_archieven",
                name = "Open Archieven",
                baseUrl = "https://api.openarchieven.nl/oai-pmh/",
                defaultMetadataPrefix = "oai_dc",
                isBuiltIn = true,
                repositoryName = "Open Archieven"
            ),
            OaiEndpointConfig(
                id = "oai_europeana",
                name = "Europeana",
                baseUrl = "https://api.europeana.eu/oai/record",
                defaultMetadataPrefix = "oai_dc",
                isBuiltIn = true,
                repositoryName = "Europeana OAI-PMH Repository"
            )
        )
    }
}

data class OaiRepositoryIdentity(
    val repositoryName: String,
    val baseUrl: String,
    val protocolVersion: String,
    val adminEmails: List<String> = emptyList(),
    val earliestDatestamp: String? = null,
    val deletedRecord: String? = null,
    val granularity: String? = null
)

data class OaiMetadataFormat(
    val metadataPrefix: String,
    val schema: String = "",
    val metadataNamespace: String = ""
)

data class OaiSet(
    val setSpec: String,
    val setName: String
)

data class OaiResumptionToken(
    val token: String,
    val completeListSize: Int? = null,
    val cursor: Int? = null,
    val expirationDate: String? = null
)

data class OaiPmhIdentifierItem(
    val identifier: String,
    val datestamp: String,
    val setSpecs: List<String> = emptyList(),
    val isDeleted: Boolean = false
)

data class OaiPmhPageResult(
    val records: List<ArchiveRecord>,
    val resumptionToken: OaiResumptionToken? = null,
    val responseDate: String? = null
)

class OaiPmhException(
    val errorCode: String?,
    override val message: String
) : Exception(message)

sealed interface OaiHarvestUiState {
    data object Idle : OaiHarvestUiState
    data class Loading(val endpoint: OaiEndpointConfig) : OaiHarvestUiState
    data class Success(
        val endpoint: OaiEndpointConfig,
        val identity: OaiRepositoryIdentity?,
        val formats: List<OaiMetadataFormat>,
        val sets: List<OaiSet>,
        val records: List<ArchiveRecord>,
        val activeMetadataPrefix: String,
        val activeSetSpec: String? = null,
        val resumptionToken: OaiResumptionToken? = null,
        val isLoadingMore: Boolean = false
    ) : OaiHarvestUiState
    data class Empty(
        val endpoint: OaiEndpointConfig,
        val message: String
    ) : OaiHarvestUiState
    data class Error(
        val endpoint: OaiEndpointConfig,
        val message: String,
        val errorCode: String? = null
    ) : OaiHarvestUiState
}
