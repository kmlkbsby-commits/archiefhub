package com.example.data.remote.rss

import com.example.data.model.NewsItem
import com.example.domain.pid.PidSchemeParser
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.StringReader
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

data class ArchivalFeedSource(
    val id: String,
    val sourceName: String,
    val feedUrl: String,
    val countryCode: String,
    val languageCode: String,
    val category: String,
    val rights: String,
    val requireKeywordFilter: Boolean = false
) {
    companion object {
        val OFFICIAL_FEEDS = listOf(
            ArchivalFeedSource(
                id = "ro",
                sourceName = "Rijksoverheid (Live RSS)",
                feedUrl = "https://feeds.rijksoverheid.nl/nieuws.rss",
                countryCode = "NL",
                languageCode = "nl",
                category = "Wetgeving & Beleid",
                rights = "Rijksoverheid Open Data / CC0",
                requireKeywordFilter = true
            ),
            ArchivalFeedSource(
                id = "rce",
                sourceName = "Rijksdienst Cultureel Erfgoed (Live RSS)",
                feedUrl = "https://www.cultureelerfgoed.nl/service/rss",
                countryCode = "NL",
                languageCode = "nl",
                category = "Digitaal Erfgoed",
                rights = "RCE / CC0",
                requireKeywordFilter = false
            ),
            ArchivalFeedSource(
                id = "kvan",
                sourceName = "KVAN (Live RSS)",
                feedUrl = "https://www.kvan.nl/feed/",
                countryCode = "NL",
                languageCode = "nl",
                category = "Vaknieuws",
                rights = "KVAN Nieuwsportaal",
                requireKeywordFilter = false
            )
        )
    }
}

object RssAtomFeedParser {

    private val ARCHIVAL_KEYWORDS = listOf(
        "archief", "erfgoed", "openbaar", "cultuur", "informatie", "digitaal", "wet", "museum", "document"
    )

    private val DISPLAY_DATE_FORMATTER = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.forLanguageTag("nl"))

    fun parse(
        xml: String,
        source: ArchivalFeedSource,
        maxItems: Int = 8,
        allowLoopbackHttp: Boolean = false
    ): List<NewsItem> {
        val trimmedXml = xml.trim()
        if (trimmedXml.isBlank()) return emptyList()
        return try {
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = false
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
                runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            }
            val builder = factory.newDocumentBuilder()
            val doc = builder.parse(InputSource(StringReader(trimmedXml)))

            val entryElements = collectElementsByLocalName(doc.documentElement, setOf("item", "entry"))
            val results = mutableListOf<NewsItem>()

            for (entry in entryElements) {
                if (results.size >= maxItems) break
                val isAtom = localName(entry.tagName).equals("entry", ignoreCase = true)

                var title = ""
                var link = ""
                var desc = ""
                var pubDate = ""

                val children = entry.childNodes
                for (i in 0 until children.length) {
                    val child = children.item(i)
                    if (child.nodeType != Node.ELEMENT_NODE) continue
                    val el = child as Element
                    val tag = localName(el.tagName).lowercase()
                    when (tag) {
                        "title" -> if (title.isBlank()) title = el.textContent.orEmpty()
                        "link" -> {
                            if (isAtom) {
                                val rel = el.getAttribute("rel")
                                val href = el.getAttribute("href")
                                if (href.isNotBlank() && (rel.isBlank() || rel.equals("alternate", ignoreCase = true))) {
                                    link = href.trim()
                                } else if (link.isBlank() && el.textContent.isNotBlank()) {
                                    link = el.textContent.trim()
                                }
                            } else if (link.isBlank()) {
                                link = el.textContent.orEmpty().trim()
                            }
                        }
                        "description", "summary", "content", "encoded" -> {
                            if (desc.isBlank()) desc = el.textContent.orEmpty()
                        }
                        "pubdate", "date", "published", "updated" -> {
                            if (pubDate.isBlank()) pubDate = el.textContent.orEmpty()
                        }
                    }
                }

                val cleanTitle = cleanHtml(title)
                val (_, safeUrl) = PidSchemeParser.parse(link.trim(), allowLoopbackHttp)
                val cleanLink = safeUrl.orEmpty()
                val cleanDesc = cleanHtml(desc)

                val relevant = !source.requireKeywordFilter ||
                    ARCHIVAL_KEYWORDS.any { kw ->
                        cleanTitle.contains(kw, ignoreCase = true) ||
                            cleanDesc.contains(kw, ignoreCase = true)
                    }

                if (cleanTitle.isNotBlank() && cleanLink.isNotBlank() && relevant) {
                    val epoch = parseEpochMillis(pubDate.trim())
                    val displayDate = if (epoch > 0L) {
                        DISPLAY_DATE_FORMATTER.format(
                            Instant.ofEpochMilli(epoch).atZone(java.time.ZoneId.systemDefault())
                        )
                    } else {
                        pubDate.trim().take(16).ifBlank { "Live" }
                    }
                    results.add(
                        NewsItem(
                            id = "rss_${source.id}_${cleanLink.hashCode()}",
                            title = cleanTitle,
                            summary = cleanDesc.ifBlank { cleanTitle }.take(320),
                            fullSummary = cleanDesc.ifBlank { cleanTitle }.take(2500),
                            sourceName = source.sourceName,
                            sourceUrl = cleanLink,
                            publishedDate = displayDate,
                            countryCode = source.countryCode,
                            languageCode = source.languageCode,
                            category = source.category,
                            rights = source.rights,
                            verificationDate = "Live RSS/Atom (${source.sourceName})",
                            readTimeMinutes = maxOf(1, (cleanDesc.length / 450) + 2),
                            publishedEpochMillis = if (epoch > 0L) epoch else System.currentTimeMillis()
                        )
                    )
                }
            }
            results.distinctBy { it.sourceUrl }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun collectElementsByLocalName(root: Element?, targets: Set<String>): List<Element> {
        if (root == null) return emptyList()
        val found = mutableListOf<Element>()
        fun walk(node: Node) {
            if (node.nodeType == Node.ELEMENT_NODE) {
                val el = node as Element
                if (localName(el.tagName).lowercase() in targets) {
                    found.add(el)
                    return
                }
            }
            val children = node.childNodes
            for (i in 0 until children.length) {
                walk(children.item(i))
            }
        }
        walk(root)
        return found
    }

    private fun localName(rawName: String?): String {
        val name = rawName.orEmpty()
        val idx = name.indexOf(':')
        return if (idx >= 0) name.substring(idx + 1) else name
    }

    private fun cleanHtml(raw: String): String {
        return raw
            .replace(Regex("<[^>]*>"), " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun parseEpochMillis(rawDate: String): Long {
        if (rawDate.isBlank()) return 0L
        return try {
            ZonedDateTime.parse(rawDate, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli()
        } catch (_: Exception) {
            try {
                Instant.parse(rawDate).toEpochMilli()
            } catch (_: Exception) {
                try {
                    ZonedDateTime.parse(rawDate, DateTimeFormatter.ISO_DATE_TIME).toInstant().toEpochMilli()
                } catch (_: Exception) {
                    0L
                }
            }
        }
    }
}
