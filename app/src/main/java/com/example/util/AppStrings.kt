package com.example.util

/**
 * Lightweight multi-language UI string helper supporting NL, EN, DE, FR, and ES
 * so switching language in the top bar or profile updates core headers and actions app-wide.
 */
data class LocalizedStrings(
    val searchHintHome: String,
    val topicOfTheDayBadge: String,
    val readDossier: String,
    val internationalNewsHeader: String,
    val askQuestionFab: String,
    val recentlyViewedTitle: String,
    val clearAll: String,
    val offlineNotice: String,
    val onlineNoticePrefix: String,
    val partnerSpotlightBadge: String,
    val skipAd: String,
    val visitPartner: String,
    val dismiss: String,
    val share: String,
    val save: String,
    val saved: String,
    val close: String,
    val viewAtSource: String,
    val reportBugTitle: String,
    val reportBugSubtitle: String,
    val bugSendBtn: String
)

object AppStrings {
    fun get(languageCode: String): LocalizedStrings = when (languageCode.lowercase()) {
        "en" -> LocalizedStrings(
            searchHintHome = "Search archival news, dossiers & records…",
            topicOfTheDayBadge = "TOPIC OF THE DAY",
            readDossier = "Read dossier",
            internationalNewsHeader = "International Developments",
            askQuestionFab = "Ask Archival Question",
            recentlyViewedTitle = "Recently Viewed",
            clearAll = "Clear",
            offlineNotice = "Offline mode — saved articles and records remain available",
            onlineNoticePrefix = "Updated:",
            partnerSpotlightBadge = "PARTNER SPOTLIGHT",
            skipAd = "Skip",
            visitPartner = "Visit Gelders Archief",
            dismiss = "Hide",
            share = "Share",
            save = "Save",
            saved = "Saved",
            close = "Close",
            viewAtSource = "View at source",
            reportBugTitle = "Report Bug or Feedback",
            reportBugSubtitle = "Help us improve ArchiefHub before/after release",
            bugSendBtn = "Submit report"
        )
        "de" -> LocalizedStrings(
            searchHintHome = "Nachrichten, Dossiers & Archivquellen suchen…",
            topicOfTheDayBadge = "THEMA DES TAGES",
            readDossier = "Dossier lesen",
            internationalNewsHeader = "Internationale Entwicklungen",
            askQuestionFab = "Fachfrage stellen",
            recentlyViewedTitle = "Zuletzt angesehen",
            clearAll = "Leeren",
            offlineNotice = "Offline-Modus — gespeicherte Artikel bleiben verfügbar",
            onlineNoticePrefix = "Aktualisiert:",
            partnerSpotlightBadge = "PARTNER-EMPFEHLUNG",
            skipAd = "Überspringen",
            visitPartner = "Gelders Archief besuchen",
            dismiss = "Ausblenden",
            share = "Teilen",
            save = "Speichern",
            saved = "Gespeichert",
            close = "Schließen",
            viewAtSource = "Zur Quelle",
            reportBugTitle = "Fehler oder Feedback melden",
            reportBugSubtitle = "Helfen Sie uns, ArchiefHub zu verbessern",
            bugSendBtn = "Meldung senden"
        )
        "fr" -> LocalizedStrings(
            searchHintHome = "Rechercher actualités, dossiers et archives…",
            topicOfTheDayBadge = "THÈME DU JOUR",
            readDossier = "Lire le dossier",
            internationalNewsHeader = "Développements Internationaux",
            askQuestionFab = "Poser une question",
            recentlyViewedTitle = "Consultés récemment",
            clearAll = "Effacer",
            offlineNotice = "Mode hors ligne — les éléments enregistrés restent accessibles",
            onlineNoticePrefix = "Mis à jour :",
            partnerSpotlightBadge = "PARTENAIRE MIS EN AVANT",
            skipAd = "Ignorer",
            visitPartner = "Visiter Gelders Archief",
            dismiss = "Masquer",
            share = "Partager",
            save = "Enregistrer",
            saved = "Enregistré",
            close = "Fermer",
            viewAtSource = "Voir à la source",
            reportBugTitle = "Signaler un bug ou avis",
            reportBugSubtitle = "Aidez-nous à améliorer ArchiefHub",
            bugSendBtn = "Envoyer"
        )
        "es" -> LocalizedStrings(
            searchHintHome = "Buscar noticias, dosieres y archivos…",
            topicOfTheDayBadge = "TEMA DEL DÍA",
            readDossier = "Leer dosier",
            internationalNewsHeader = "Novedades Internacionales",
            askQuestionFab = "Consultar al asistente",
            recentlyViewedTitle = "Vistos recientemente",
            clearAll = "Limpiar",
            offlineNotice = "Modo sin conexión — los elementos guardados siguen disponibles",
            onlineNoticePrefix = "Actualizado:",
            partnerSpotlightBadge = "INSTITUCIÓN DESTACADA",
            skipAd = "Saltar",
            visitPartner = "Visitar Gelders Archief",
            dismiss = "Ocultar",
            share = "Compartir",
            save = "Guardar",
            saved = "Guardado",
            close = "Cerrar",
            viewAtSource = "Ver en la fuente",
            reportBugTitle = "Informar de un error",
            reportBugSubtitle = "Ayúdanos a mejorar ArchiefHub",
            bugSendBtn = "Enviar informe"
        )
        else -> LocalizedStrings(
            searchHintHome = "Zoek in vaknieuws, dossiers en archiefbronnen…",
            topicOfTheDayBadge = "THEMA VAN DE DAG",
            readDossier = "Lees dossier",
            internationalNewsHeader = "Internationale Ontwikkelingen",
            askQuestionFab = "Stel een vakvraag",
            recentlyViewedTitle = "Recent bekeken",
            clearAll = "Wissen",
            offlineNotice = "Offline stand — bewaarde artikelen en bronnen blijven beschikbaar",
            onlineNoticePrefix = "Bijgewerkt:",
            partnerSpotlightBadge = "PARTNER SPOTLIGHT",
            skipAd = "Overslaan",
            visitPartner = "Bezoek Gelders Archief",
            dismiss = "Verberg",
            share = "Delen",
            save = "Bewaren",
            saved = "Bewaard",
            close = "Sluiten",
            viewAtSource = "Bekijk bij de bron",
            reportBugTitle = "Probleem of Fout Melden",
            reportBugSubtitle = "Meld een bug, verbroken link of suggestie aan beheer",
            bugSendBtn = "Melding versturen"
        )
    }
}
