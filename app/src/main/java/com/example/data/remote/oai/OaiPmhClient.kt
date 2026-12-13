package com.example.data.remote.oai

import com.example.data.model.ArchiveRecord
import com.example.data.remote.api.ArchiefRetrofitFactory
import com.example.data.remote.api.OaiPmhApiService
import com.example.domain.oai.OaiMetadataFormat
import com.example.domain.oai.OaiPmhException
import com.example.domain.oai.OaiPmhIdentifierItem
import com.example.domain.oai.OaiPmhPageResult
import com.example.domain.oai.OaiRepositoryIdentity
import com.example.domain.oai.OaiResumptionToken
import com.example.domain.oai.OaiSet
import com.example.domain.pid.PidSchemeParser
import com.example.domain.pid.PidVerificationStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.StringReader
import javax.inject.Inject
import javax.inject.Singleton
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Live OAI-PMH 2.0 client powered by Retrofit ([OaiPmhApiService]) + XXE-safe DOM XML parsing.
 */
@Singleton
class OaiPmhClient(
    private val apiService: OaiPmhApiService,
    private val allowLoopbackHttp: Boolean = false
) {
    @Inject
    constructor(apiService: OaiPmhApiService) : this(apiService, allowLoopbackHttp = false)

    constructor(allowLoopbackHttp: Boolean = false) : this(
        apiService = ArchiefRetrofitFactory.createOaiPmhApi(),
        allowLoopbackHttp = allowLoopbackHttp
    )

    suspend fun identify(baseUrl: String): Result<OaiRepositoryIdentity> = withContext(Dispatchers.IO) {
        runCatching {
            val xml = executeRequest(baseUrl, mapOf("verb" to "Identify"))
            parseIdentifyXml(xml)
        }
    }

    suspend fun listMetadataFormats(
        baseUrl: String,
        identifier: String? = null
    ): Result<List<OaiMetadataFormat>> = withContext(Dispatchers.IO) {
        runCatching {
            val params = buildMap {
                put("verb", "ListMetadataFormats")
                if (!identifier.isNullOrBlank()) put("identifier", identifier)
            }
            val xml = executeRequest(baseUrl, params)
            parseMetadataFormatsXml(xml)
        }
    }

    suspend fun listSets(
        baseUrl: String,
        resumptionToken: String? = null
    ): Result<Pair<List<OaiSet>, OaiResumptionToken?>> = withContext(Dispatchers.IO) {
        runCatching {
            val params = if (!resumptionToken.isNullOrBlank()) {
                mapOf("verb" to "ListSets", "resumptionToken" to resumptionToken)
            } else {
                mapOf("verb" to "ListSets")
            }
            val xml = executeRequest(baseUrl, params)
            parseSetsXml(xml)
        }
    }

    suspend fun listRecords(
        baseUrl: String,
        metadataPrefix: String = "oai_dc",
        setSpec: String? = null,
        from: String? = null,
        until: String? = null,
        resumptionToken: String? = null,
        endpointDisplayName: String = "OAI-PMH Repository"
    ): Result<OaiPmhPageResult> = withContext(Dispatchers.IO) {
        runCatching {
            val params = if (!resumptionToken.isNullOrBlank()) {
                mapOf("verb" to "ListRecords", "resumptionToken" to resumptionToken)
            } else {
                buildMap {
                    put("verb", "ListRecords")
                    put("metadataPrefix", metadataPrefix)
                    if (!setSpec.isNullOrBlank()) put("set", setSpec)
                    if (!from.isNullOrBlank()) put("from", from)
                    if (!until.isNullOrBlank()) put("until", until)
                }
            }
            val xml = executeRequest(baseUrl, params)
            parseListRecordsXml(xml, endpointDisplayName, metadataPrefix)
        }
    }

    suspend fun listIdentifiers(
        baseUrl: String,
        metadataPrefix: String = "oai_dc",
        setSpec: String? = null,
        from: String? = null,
        until: String? = null,
        resumptionToken: String? = null
    ): Result<Pair<List<OaiPmhIdentifierItem>, OaiResumptionToken?>> = withContext(Dispatchers.IO) {
        runCatching {
            val params = if (!resumptionToken.isNullOrBlank()) {
                mapOf("verb" to "ListIdentifiers", "resumptionToken" to resumptionToken)
            } else {
                buildMap {
                    put("verb", "ListIdentifiers")
                    put("metadataPrefix", metadataPrefix)
                    if (!setSpec.isNullOrBlank()) put("set", setSpec)
                    if (!from.isNullOrBlank()) put("from", from)
                    if (!until.isNullOrBlank()) put("until", until)
                }
            }
            val xml = executeRequest(baseUrl, params)
            parseListIdentifiersXml(xml)
        }
    }

    suspend fun getRecord(
        baseUrl: String,
        identifier: String,
        metadataPrefix: String = "oai_dc",
        endpointDisplayName: String = "OAI-PMH Repository"
    ): Result<ArchiveRecord> = withContext(Dispatchers.IO) {
        runCatching {
            val xml = executeRequest(
                baseUrl,
                mapOf(
                    "verb" to "GetRecord",
                    "identifier" to identifier,
                    "metadataPrefix" to metadataPrefix
                )
            )
            val page = parseListRecordsXml(xml, endpointDisplayName, metadataPrefix)
            page.records.firstOrNull()
                ?: throw OaiPmhException("idDoesNotExist", "Record $identifier not found in GetRecord response.")
        }
    }

    fun validateEndpointBaseUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        val lower = trimmed.lowercase()
        val isLoopback = lower.startsWith("http://127.0.0.1") || lower.startsWith("http://localhost")
        val normalized = when {
            lower.startsWith("https://") -> trimmed
            lower.startsWith("http://") && allowLoopbackHttp && isLoopback -> trimmed
            lower.startsWith("http://") -> "https://" + trimmed.substring(7)
            else -> "https://$trimmed"
        }
        val parsed = normalized.toHttpUrlOrNull()
            ?: throw IllegalArgumentException("Invalid OAI-PMH endpoint URL: $rawUrl")
        if (!allowLoopbackHttp && !parsed.host.contains('.')) {
            throw IllegalArgumentException("Invalid OAI-PMH host: ${parsed.host}")
        }
        return normalized
    }

    private suspend fun executeRequest(baseUrl: String, params: Map<String, String>): String {
        val cleanBase = validateEndpointBaseUrl(baseUrl)
        val resp = apiService.fetchOaiXml(cleanBase, params)
        if (!resp.isSuccessful) {
            resp.errorBody()?.close()
            throw OaiPmhException(null, "HTTP ${resp.code()} from OAI-PMH endpoint")
        }
        val body = resp.body()?.use { it.string() }.orEmpty()
        if (body.isBlank()) {
            throw OaiPmhException(null, "Empty XML response from OAI-PMH endpoint")
        }
        return body
    }

    private fun parseDocumentAndCheckOaiError(xml: String): Document {
        val trimmed = xml.trim()
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        }
        val doc = factory.newDocumentBuilder().parse(InputSource(StringReader(trimmed)))
        val errorEl = findElementsByLocalName(doc.documentElement, "error").firstOrNull()
        if (errorEl != null) {
            val code = errorEl.getAttribute("code").takeIf { it.isNotBlank() }
            val msg = errorEl.textContent?.trim().orEmpty().ifBlank { "OAI-PMH error: $code" }
            throw OaiPmhException(code, msg)
        }
        return doc
    }

    private fun localName(rawName: String?): String {
        val name = rawName.orEmpty()
        val idx = name.indexOf(':')
        return if (idx >= 0) name.substring(idx + 1) else name
    }

    private fun findElementsByLocalName(root: Node?, targetLocalName: String): List<Element> {
        if (root == null) return emptyList()
        val matches = mutableListOf<Element>()
        fun walk(node: Node) {
            if (node.nodeType == Node.ELEMENT_NODE) {
                val el = node as Element
                if (localName(el.tagName).equals(targetLocalName, ignoreCase = true)) {
                    matches.add(el)
                }
            }
            val children = node.childNodes
            for (i in 0 until children.length) {
                walk(children.item(i))
            }
        }
        walk(root)
        return matches
    }

    private fun extractResumptionToken(root: Element?): OaiResumptionToken? {
        val el = findElementsByLocalName(root, "resumptionToken").firstOrNull() ?: return null
        val token = el.textContent?.trim().orEmpty()
        if (token.isEmpty()) return null
        return OaiResumptionToken(
            token = token,
            completeListSize = el.getAttribute("completeListSize").toIntOrNull(),
            cursor = el.getAttribute("cursor").toIntOrNull(),
            expirationDate = el.getAttribute("expirationDate").takeIf { it.isNotBlank() }
        )
    }

    fun parseIdentifyXml(xml: String): OaiRepositoryIdentity {
        val doc = parseDocumentAndCheckOaiError(xml)
        val identifyEl = findElementsByLocalName(doc.documentElement, "Identify").firstOrNull() ?: doc.documentElement

        val repoName = findElementsByLocalName(identifyEl, "repositoryName").firstOrNull()?.textContent?.trim().orEmpty()
        val baseUrl = findElementsByLocalName(identifyEl, "baseURL").firstOrNull()?.textContent?.trim().orEmpty()
        val protocolVersion = findElementsByLocalName(identifyEl, "protocolVersion").firstOrNull()?.textContent?.trim().orEmpty().ifBlank { "2.0" }
        val adminEmails = findElementsByLocalName(identifyEl, "adminEmail").mapNotNull { it.textContent?.trim()?.takeIf { s -> s.isNotBlank() } }
        val earliestDatestamp = findElementsByLocalName(identifyEl, "earliestDatestamp").firstOrNull()?.textContent?.trim()?.takeIf { it.isNotBlank() }
        val deletedRecord = findElementsByLocalName(identifyEl, "deletedRecord").firstOrNull()?.textContent?.trim()?.takeIf { it.isNotBlank() }
        val granularity = findElementsByLocalName(identifyEl, "granularity").firstOrNull()?.textContent?.trim()?.takeIf { it.isNotBlank() }

        if (repoName.isBlank() && baseUrl.isBlank()) {
            throw OaiPmhException(null, "Invalid Identify response: missing repositoryName/baseURL")
        }
        return OaiRepositoryIdentity(
            repositoryName = repoName,
            baseUrl = baseUrl,
            protocolVersion = protocolVersion,
            adminEmails = adminEmails,
            earliestDatestamp = earliestDatestamp,
            deletedRecord = deletedRecord,
            granularity = granularity
        )
    }

    fun parseMetadataFormatsXml(xml: String): List<OaiMetadataFormat> {
        val doc = parseDocumentAndCheckOaiError(xml)
        return findElementsByLocalName(doc.documentElement, "metadataFormat").mapNotNull { fmtEl ->
            val prefix = findElementsByLocalName(fmtEl, "metadataPrefix").firstOrNull()?.textContent?.trim().orEmpty()
            if (prefix.isBlank()) return@mapNotNull null
            val schema = findElementsByLocalName(fmtEl, "schema").firstOrNull()?.textContent?.trim().orEmpty()
            val ns = findElementsByLocalName(fmtEl, "metadataNamespace").firstOrNull()?.textContent?.trim().orEmpty()
            OaiMetadataFormat(prefix, schema, ns)
        }
    }

    fun parseSetsXml(xml: String): Pair<List<OaiSet>, OaiResumptionToken?> {
        val doc = parseDocumentAndCheckOaiError(xml)
        val sets = findElementsByLocalName(doc.documentElement, "set").mapNotNull { setEl ->
            val spec = findElementsByLocalName(setEl, "setSpec").firstOrNull()?.textContent?.trim().orEmpty()
            if (spec.isBlank()) return@mapNotNull null
            val name = findElementsByLocalName(setEl, "setName").firstOrNull()?.textContent?.trim().orEmpty().ifBlank { spec }
            OaiSet(spec, name)
        }
        return sets to extractResumptionToken(doc.documentElement)
    }

    fun parseListIdentifiersXml(xml: String): Pair<List<OaiPmhIdentifierItem>, OaiResumptionToken?> {
        val doc = parseDocumentAndCheckOaiError(xml)
        val items = findElementsByLocalName(doc.documentElement, "header").mapNotNull { headerEl ->
            val id = findElementsByLocalName(headerEl, "identifier").firstOrNull()?.textContent?.trim().orEmpty()
            if (id.isBlank()) return@mapNotNull null
            val datestamp = findElementsByLocalName(headerEl, "datestamp").firstOrNull()?.textContent?.trim().orEmpty()
            val setSpecs = findElementsByLocalName(headerEl, "setSpec").mapNotNull { it.textContent?.trim()?.takeIf { s -> s.isNotBlank() } }
            val isDeleted = headerEl.getAttribute("status").equals("deleted", ignoreCase = true)
            OaiPmhIdentifierItem(
                identifier = id,
                datestamp = datestamp,
                setSpecs = setSpecs,
                isDeleted = isDeleted
            )
        }
        return items to extractResumptionToken(doc.documentElement)
    }

    fun parseListRecordsXml(
        xml: String,
        endpointDisplayName: String,
        metadataPrefix: String
    ): OaiPmhPageResult {
        val doc = parseDocumentAndCheckOaiError(xml)
        val responseDate = findElementsByLocalName(doc.documentElement, "responseDate").firstOrNull()?.textContent?.trim()
        val resumption = extractResumptionToken(doc.documentElement)
        val records = mutableListOf<ArchiveRecord>()

        for (recordEl in findElementsByLocalName(doc.documentElement, "record")) {
            val headerEl = findElementsByLocalName(recordEl, "header").firstOrNull() ?: continue
            val isDeleted = headerEl.getAttribute("status").equals("deleted", ignoreCase = true)
            val headerId = findElementsByLocalName(headerEl, "identifier").firstOrNull()?.textContent?.trim().orEmpty()
            if (isDeleted || headerId.isBlank()) continue

            val headerDatestamp = findElementsByLocalName(headerEl, "datestamp").firstOrNull()?.textContent?.trim().orEmpty()
            val headerSets = findElementsByLocalName(headerEl, "setSpec").mapNotNull { it.textContent?.trim()?.takeIf { s -> s.isNotBlank() } }

            val metadataEl = findElementsByLocalName(recordEl, "metadata").firstOrNull()
            val titles = mutableListOf<String>()
            val creators = mutableListOf<String>()
            val dates = mutableListOf<String>()
            val descriptions = mutableListOf<String>()
            val identifiers = mutableListOf<String>()
            val rightsList = mutableListOf<String>()
            val publishers = mutableListOf<String>()
            val subjects = mutableListOf<String>()

            fun walkMetadata(node: Node) {
                if (node.nodeType == Node.ELEMENT_NODE) {
                    val el = node as Element
                    val tag = localName(el.tagName).lowercase()
                    if (tag == "extref" || tag == "dao" || tag == "isshownat") {
                        val href = el.getAttribute("href")
                            .ifBlank { el.getAttribute("xlink:href") }
                            .ifBlank { el.getAttribute("rdf:resource") }
                        if (href.isNotBlank()) identifiers.add(href.trim())
                    }

                    val hasElementChild = (0 until el.childNodes.length).any { el.childNodes.item(it).nodeType == Node.ELEMENT_NODE }
                    if (!hasElementChild) {
                        val value = el.textContent?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
                        if (value.isNotBlank()) {
                            when (tag) {
                                "title", "unittitle", "eventtitle" -> titles.add(value)
                                "creator", "origination", "personname" -> creators.add(value)
                                "publisher", "dataprovider", "provider", "repository", "corpname" -> publishers.add(value)
                                "date", "unitdate", "eventdate", "issued" -> dates.add(value)
                                "description", "scopecontent", "abstract", "sourcereference" -> descriptions.add(value)
                                "identifier", "unitid", "shownat", "isshownat", "uri" -> identifiers.add(value)
                                "rights", "accessrestrict" -> rightsList.add(value)
                                "subject", "type" -> subjects.add(value)
                            }
                        }
                    }
                }
                val children = node.childNodes
                for (i in 0 until children.length) {
                    walkMetadata(children.item(i))
                }
            }
            if (metadataEl != null) {
                walkMetadata(metadataEl)
            }

            val title = titles.firstOrNull()?.take(220) ?: headerId
            val institution = publishers.firstOrNull()
                ?: creators.firstOrNull()
                ?: endpointDisplayName
            val datePeriod = dates.firstOrNull()
                ?: headerDatestamp.take(10).ifBlank { "—" }
            val collectionName = headerSets.firstOrNull()
                ?: subjects.firstOrNull()
                ?: metadataPrefix
            val description = descriptions.joinToString(" — ")
                .ifBlank { subjects.joinToString(", ") }
                .ifBlank { "$endpointDisplayName ($metadataPrefix): $headerId" }
                .take(1000)

            val pidCandidate = pickBestPidIdentifier(identifiers, headerId)
            val (_, resolvedUrl) = PidSchemeParser.parse(pidCandidate, allowLoopbackHttp)
            val finalUrl = resolvedUrl ?: pidCandidate

            val rights = rightsList.firstOrNull() ?: endpointDisplayName
            val rightsUrl = rightsList.firstOrNull { it.startsWith("http") }
                ?: "https://creativecommons.org/publicdomain/zero/1.0/"

            records.add(
                ArchiveRecord(
                    id = "oai_${(headerId + endpointDisplayName).hashCode()}",
                    title = title,
                    institution = institution,
                    persistentUrl = finalUrl,
                    datePeriod = datePeriod,
                    collectionName = collectionName,
                    description = description,
                    rightsStatement = rights,
                    rightsUrl = rightsUrl,
                    catalogType = endpointDisplayName,
                    pidIdentifier = pidCandidate,
                    oaiIdentifier = headerId,
                    sourceEndpointName = endpointDisplayName,
                    pidStatus = PidVerificationStatus.UNKNOWN
                )
            )
        }

        return OaiPmhPageResult(
            records = records,
            resumptionToken = resumption,
            responseDate = responseDate?.takeIf { it.isNotBlank() }
        )
    }

    private fun pickBestPidIdentifier(candidates: List<String>, oaiHeaderId: String): String {
        val cleaned = candidates.map { it.trim() }.filter { it.isNotBlank() }
        cleaned.firstOrNull {
            it.startsWith("https://", ignoreCase = true) ||
                it.startsWith("http://", ignoreCase = true)
        }?.let { return it }

        cleaned.firstOrNull {
            val l = it.lowercase()
            l.startsWith("ark:") || l.startsWith("hdl:") || l.startsWith("doi:") || Regex("^10\\.\\d{4,9}/\\S+$").matches(it)
        }?.let { return it }

        return cleaned.firstOrNull() ?: oaiHeaderId
    }
}
