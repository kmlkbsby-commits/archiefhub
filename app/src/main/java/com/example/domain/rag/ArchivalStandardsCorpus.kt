package com.example.domain.rag

/**
 * Authoritative pre-indexed archival science, Dutch archive legislation, and preservation standards corpus
 * for the local Room vector RAG store. Every document carries real institutional provenance and official URLs.
 */
object ArchivalStandardsCorpus {

    const val CORPUS_VERSION = 1

    val ALL_DOCUMENTS: List<RagSourceDocument> = listOf(
        RagSourceDocument(
            documentId = "std_oais_iso14721",
            documentTitle = "OAIS Referentiemodel (ISO 14721) & E-Depot Preservering",
            institution = "Digital Preservation Coalition (DPC)",
            sourceUrl = "https://www.dpconline.org/digipres/guidance-and-good-practice",
            languageCode = "nl",
            sections = listOf(
                RagSection(
                    heading = "Informatiepakketten SIP, AIP en DIP",
                    body = "Het Open Archival Information System (OAIS, ISO 14721) definieert drie kernpakketten: " +
                        "Submission Information Package (SIP) voor overbrenging of aanlevering aan het e-depot, " +
                        "Archival Information Package (AIP) voor duurzame opslag inclusief fixity-checksums en representatie-informatie, " +
                        "en Dissemination Information Package (DIP) voor raadpleging door onderzoekers."
                ),
                RagSection(
                    heading = "Zes functionele OAIS-entiteiten & Fixity",
                    body = "De zes functionele eenheden van OAIS zijn Ingest, Archival Storage, Data Management, " +
                        "Administration, Preservation Planning en Access. Fixity-informatie (zoals SHA-256 of MD5 checksums) " +
                        "verifieert dat digitale bestanden in het e-depot zonder bitverlies bewaard blijven."
                )
            )
        ),
        RagSourceDocument(
            documentId = "std_archiefwet_nl",
            documentTitle = "Archiefwet 1995 & Modernisering Archiefwet (Overbrenging)",
            institution = "Nationaal Archief (Den Haag)",
            sourceUrl = "https://www.nationaalarchief.nl/",
            languageCode = "nl",
            sections = listOf(
                RagSection(
                    heading = "Overbrengingstermijn en Archiving by Design",
                    body = "De Archiefwet 1995 verplicht overheidsorganen om blijvend te bewaren archiefbescheiden na 20 jaar " +
                        "over te brengen naar een openbare archiefbewaarplaats. Het wetsvoorstel Modernisering Archiefwet " +
                        "beoogt deze overbrengingstermijn te verkorten naar 10 jaar, met nadruk op digitale duurzaamheid " +
                        "en archivering bij de bron (archiving by design)."
                ),
                RagSection(
                    heading = "Selectielijsten, Bewaartermijnen en Openbaarheid",
                    body = "Archiefvormers stellen selectielijsten vast om te bepalen welke informatie wordt vernietigd " +
                        "en welke voor blijvende bewaring in aanmerking komt. Bij overbrenging worden eventuele " +
                        "openbaarheidsbeperkingen gemotiveerd vastgelegd wegens eerbiediging van de persoonlijke levenssfeer, " +
                        "staatsveiligheid of onevenredige benadeling."
                )
            )
        ),
        RagSourceDocument(
            documentId = "std_mdto_metadata",
            documentTitle = "MDTO (Metagegevens voor Duurzaam Toegankelijke Overheidsinformatie)",
            institution = "Nationaal Archief (Den Haag)",
            sourceUrl = "https://www.nationaalarchief.nl/",
            languageCode = "nl",
            sections = listOf(
                RagSection(
                    heading = "Informatieobject en Bestand in MDTO",
                    body = "MDTO is de Nederlandse metadatastandaard voor overheidsinformatie en vervangt de oudere TMLO-specificatie. " +
                        "MDTO maakt onderscheid tussen het intellectuele Informatieobject (context, classificatie, bewaartermijn, openbaarheid, PID) " +
                        "en het fysieke digitale Bestand (formaat volgens PRONOM, bestandsgrootte en SHA-256 checksum)."
                ),
                RagSection(
                    heading = "Persistente Identifiers en Provenance in MDTO",
                    body = "Elke MDTO-uitwisseling borgt identificatie via blijvende identifiers en legt de volledige provenance-keten vast, " +
                        "inclusief beheerder, aggregatieniveau, waardering en gebeurtenissen zoals migratie of conversie."
                )
            )
        ),
        RagSourceDocument(
            documentId = "std_ica_isad_ric",
            documentTitle = "ICA Standaarden: ISAD(G), ISAAR(CPF) & Records in Contexts (RiC)",
            institution = "International Council on Archives (ICA)",
            sourceUrl = "https://www.ica.org/",
            languageCode = "nl",
            sections = listOf(
                RagSection(
                    heading = "ISAD(G) Hiërarchische Archiefbeschrijving en Herkomstbeginsel",
                    body = "ISAD(G) (General International Standard Archival Description) hanteert het herkomstbeginsel " +
                        "(respect des fonds / provenance) en meerlagige beschrijving van hoog naar laag: " +
                        "archief (fonds), rubriek (series), dossier (file) en archiefstuk (item). ISAAR(CPF) beschrijft archiefvormers."
                ),
                RagSection(
                    heading = "Records in Contexts (RiC-CM & RiC-O)",
                    body = "Records in Contexts (RiC) van de ICA vervangt op termijn de losse oudere standaarden door één " +
                        "conceptueel model en OWL-ontologie (RiC-O) voor multidimensionale en Linked Data archiefbeschrijving."
                )
            )
        ),
        RagSourceDocument(
            documentId = "std_premis_edm_oaipmh",
            documentTitle = "PREMIS, Europeana Data Model (EDM) & OAI-PMH 2.0",
            institution = "Europeana Pro",
            sourceUrl = "https://pro.europeana.eu/page/edm-documentation",
            languageCode = "nl",
            sections = listOf(
                RagSection(
                    heading = "OAI-PMH 2.0 Harvesting Protocol",
                    body = "Open Archives Initiative Protocol for Metadata Harvesting (OAI-PMH 2.0) ondersteunt zes kernoperaties: " +
                        "Identify, ListMetadataFormats (zoals oai_dc en oai_ead), ListSets, ListIdentifiers, ListRecords en GetRecord. " +
                        "Voor omvangrijke collecties gebruikt het protocol resumptionToken voor cursorgebaseerde paginering."
                ),
                RagSection(
                    heading = "Europeana Data Model (EDM) & PREMIS",
                    body = "Het Europeana Data Model (EDM) integreert Dublin Core en Linked Data voor Europese erfgoedportalen " +
                        "met verplichte rechtenverklaringen (RightsStatements.org). PREMIS vult dit aan met preserveringsmetadata " +
                        "voor objecten, events (ingest, fixity check, format migration), agents en rechten."
                )
            )
        ),
        RagSourceDocument(
            documentId = "std_nde_pid_linked_data",
            documentTitle = "Netwerk Digitaal Erfgoed (NDE), Linked Data & Persistente Identifiers (PID)",
            institution = "Netwerk Digitaal Erfgoed (NDE)",
            sourceUrl = "https://netwerkdigitaalerfgoed.nl/",
            languageCode = "nl",
            sections = listOf(
                RagSection(
                    heading = "NDE Referentiearchitectuur en Termennetwerk",
                    body = "De NDE-referentiearchitectuur verbindt erfgoedcollecties als Linked Open Data zonder centrale kopie. " +
                        "Via het NDE Termennetwerk kunnen archieven gestandaardiseerde begrippen uit thesauri zoals Adamlink, GTAA en GeoNames gebruiken."
                ),
                RagSection(
                    heading = "Persistente Identifiers (ARK, Handle, DOI)",
                    body = "Een Persistent Identifier (PID) zoals ARK (via n2t.net), Handle (hdl.handle.net) of DOI (doi.org) " +
                        "blijft duurzaam verwijzen naar een archiefobject wanneer domeinen of beheersystemen wijzigen, " +
                        "mits de instelling de resolver-redirects en HTTP-status actief onderhoudt."
                )
            )
        ),
        RagSourceDocument(
            documentId = "std_avg_htr_kvan",
            documentTitle = "AVG / GDPR Artikel 89 & Verantwoorde HTR / AI in Archieven",
            institution = "KVAN / KIA",
            sourceUrl = "https://www.kvan.nl/",
            languageCode = "nl",
            sections = listOf(
                RagSection(
                    heading = "AVG Artikel 89 Waarborgen voor Archiefonderzoek",
                    body = "Artikel 89 van de Algemene Verordening Gegevensbescherming (AVG / GDPR) biedt juridische ruimte " +
                        "voor archivering in het algemeen belang, wetenschappelijk en historisch onderzoek, mits passende " +
                        "waarborgen voor dataminimalisatie, pseudonimisering en openbaarheidsbeperkingen worden nageleefd."
                ),
                RagSection(
                    heading = "Handgeschreven Tekstherkenning (HTR) en AI-Provenance",
                    body = "Bij de inzet van HTR (zoals Loghi of Transkribus) en AI-samenvattingen in archieven geldt het " +
                        "transparantieprincipe: de automatische transcriptie moet altijd herleidbaar blijven naar het originele " +
                        "archiefstuk, met expliciete bronvermelding en weigering bij ontbrekende bewijsvoering."
                )
            )
        ),
        RagSourceDocument(
            documentId = "std_tna_pronom_droid",
            documentTitle = "PRONOM, DROID & Bestandsformaatpreservering",
            institution = "The National Archives (UK)",
            sourceUrl = "https://www.nationalarchives.gov.uk/",
            languageCode = "en",
            sections = listOf(
                RagSection(
                    heading = "Format Identification and Archival File Formats",
                    body = "PRONOM is the technical registry of file formats managed by The National Archives (UK), paired with DROID " +
                        "for automated format identification prior to ingest. Sustainable archival preservation favors open, " +
                        "unencrypted, well-documented formats such as PDF/A, uncompressed TIFF, XML, and UTF-8 text."
                )
            )
        )
    )
}
