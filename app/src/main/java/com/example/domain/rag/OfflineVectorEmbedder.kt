package com.example.domain.rag

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.Normalizer
import kotlin.math.sqrt

/**
 * Deterministic, pure-Kotlin offline vector embedder using:
 * 1. Word unigrams & bigrams (with multilingual stopword filtering)
 * 2. Character 3-grams and 4-grams (handles Dutch compound archival terminology)
 * 3. Domain-specific archival standards expansion (OAIS, ISAD(G), RiC, MDTO, PREMIS, AVG/GDPR, OAI-PMH, PID)
 * 4. Dual signed FNV-1a feature hashing into a 192-dimensional L2-normalized FloatArray.
 */
object OfflineVectorEmbedder {

    const val VECTOR_DIM = 192

    private val STOPWORDS = setOf(
        "de", "het", "een", "van", "en", "in", "op", "te", "dat", "die", "voor", "met",
        "aan", "is", "zijn", "wordt", "worden", "bij", "als", "ook", "om", "naar", "uit",
        "the", "and", "of", "to", "in", "for", "with", "on", "is", "are", "that", "this",
        "der", "die", "das", "und", "mit", "für", "von", "zu", "les", "des", "une", "pour",
        "los", "las", "del", "con", "por", "para", "wat", "hoe", "welke", "kan", "over"
    )

    private val DOMAIN_EXPANSIONS: Map<String, List<String>> = mapOf(
        "oais" to listOf("iso14721", "sip", "aip", "dip", "edepot", "preservering", "fixity"),
        "14721" to listOf("oais", "sip", "aip", "dip", "ingest", "preservation"),
        "edepot" to listOf("oais", "iso14721", "preservering", "mdto", "premis", "checksum"),
        "isad" to listOf("isadg", "ica", "herkomstbeginsel", "archiefbeschrijving", "fonds", "inventaris"),
        "isaar" to listOf("ica", "autoriteit", "vervaardiger", "isad"),
        "ric" to listOf("records", "contexts", "ica", "ontologie", "linkeddata"),
        "mdto" to listOf("metagegevens", "nationaalarchief", "informatieobject", "bestand", "archiefwet"),
        "archiefwet" to listOf("overbrengingstermijn", "overbrenging", "openbaarheid", "nationaalarchief", "bewaartermijn"),
        "overbrenging" to listOf("archiefwet", "overbrengingstermijn", "openbaarheid", "avg"),
        "avg" to listOf("gdpr", "artikel89", "persoonsgegevens", "openbaarheid", "privacy"),
        "gdpr" to listOf("avg", "artikel89", "persoonsgegevens", "privacy"),
        "premis" to listOf("preservatie", "events", "fixity", "rights", "oais"),
        "edm" to listOf("europeana", "dublincore", "interoperabiliteit", "oai_dc"),
        "oaipmh" to listOf("listrecords", "identify", "resumptiontoken", "harvester", "metadata"),
        "pid" to listOf("ark", "handle", "doi", "persistent", "identifier", "n2t"),
        "ark" to listOf("pid", "persistent", "n2t", "identifier"),
        "doi" to listOf("pid", "persistent", "identifier"),
        "handle" to listOf("pid", "hdl", "persistent", "identifier"),
        "htr" to listOf("ocr", "transcriptie", "loghi", "transkribus", "provenance", "kvan"),
        "nde" to listOf("linkeddata", "termennetwerk", "uri", "erfgoed"),
        "pronom" to listOf("droid", "bestandsformaat", "tna", "preservering")
    )

    fun normalizeText(raw: String): String {
        val decomposed = Normalizer.normalize(raw.lowercase(), Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace("e-depot", "edepot")
            .replace("oai-pmh", "oaipmh")
            .replace("isad(g)", "isadg")
            .replace("isaar(cpf)", "isaar")
            .replace("iso 14721", "iso14721")
            .replace("artikel 89", "artikel89")
            .replace("article 89", "artikel89")
            .replace("art. 89", "artikel89")
            .replace("records in contexts", "ric")
    }

    fun embed(rawText: String): FloatArray {
        val vector = FloatArray(VECTOR_DIM)
        val normalized = normalizeText(rawText)
        val tokens = normalized
            .split(Regex("[^a-z0-9_]+"))
            .filter { it.length >= 2 && it !in STOPWORDS }

        if (tokens.isEmpty()) return vector

        for (i in tokens.indices) {
            val token = tokens[i]
            projectFeature("w:$token", 1.8f, vector)

            // Domain synonym boost
            DOMAIN_EXPANSIONS[token]?.forEach { expanded ->
                projectFeature("syn:$expanded", 0.9f, vector)
            }

            // Word bigrams
            if (i + 1 < tokens.size) {
                projectFeature("bg:${token}_${tokens[i + 1]}", 1.35f, vector)
            }

            // Character 3-grams and 4-grams for compound archival terms (e.g. archiefbeschrijving)
            if (token.length >= 4) {
                val padded = "^$token$"
                for (j in 0..padded.length - 3) {
                    projectFeature("c3:${padded.substring(j, j + 3)}", 0.55f, vector)
                }
                for (j in 0..padded.length - 4) {
                    projectFeature("c4:${padded.substring(j, j + 4)}", 0.70f, vector)
                }
            }
        }

        normalizeInPlace(vector)
        return vector
    }

    fun l2Norm(vector: FloatArray): Float {
        var sumSq = 0.0
        for (v in vector) {
            sumSq += v * v
        }
        return sqrt(sumSq).toFloat()
    }

    fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
        if (a.isEmpty() || b.isEmpty() || a.size != b.size) return 0f
        var dot = 0f
        var normA = 0f
        var normB = 0f
        for (i in a.indices) {
            val va = a[i]
            val vb = b[i]
            dot += va * vb
            normA += va * va
            normB += vb * vb
        }
        if (normA <= 1e-8f || normB <= 1e-8f) return 0f
        return (dot / (sqrt(normA) * sqrt(normB))).coerceIn(-1f, 1f)
    }

    fun toByteArray(vector: FloatArray): ByteArray {
        val buffer = ByteBuffer.allocate(vector.size * 4).order(ByteOrder.BIG_ENDIAN)
        for (v in vector) {
            buffer.putFloat(v)
        }
        return buffer.array()
    }

    fun fromByteArray(bytes: ByteArray): FloatArray {
        if (bytes.size < 4 || bytes.size % 4 != 0) return FloatArray(0)
        val count = bytes.size / 4
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        return FloatArray(count) { buffer.getFloat() }
    }

    private fun normalizeInPlace(vector: FloatArray) {
        val norm = l2Norm(vector)
        if (norm > 1e-6f) {
            for (i in vector.indices) {
                vector[i] /= norm
            }
        }
    }

    private fun projectFeature(feature: String, weight: Float, target: FloatArray) {
        val h1 = fnv1aHash(feature, seed = 0x811c9dc5.toInt())
        val h2 = fnv1aHash(feature, seed = 0x9e3779b9.toInt())
        val idx1 = (h1 and 0x7FFFFFFF) % VECTOR_DIM
        val sign1 = if ((h1 ushr 31) == 0) 1f else -1f
        target[idx1] += sign1 * weight

        val idx2 = (h2 and 0x7FFFFFFF) % VECTOR_DIM
        val sign2 = if ((h2 ushr 31) == 0) 1f else -1f
        target[idx2] += sign2 * (weight * 0.6f)
    }

    private fun fnv1aHash(input: String, seed: Int): Int {
        var hash = seed
        for (i in input.indices) {
            hash = hash xor input[i].code
            hash *= 0x01000193
        }
        return hash
    }
}
