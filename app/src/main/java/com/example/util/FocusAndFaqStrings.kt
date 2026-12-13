package com.example.util

data class FocusAndFaqStrings(
    val focusModeTitle: String,
    val focusModeSubtitle: String,
    val focusModeActiveBadge: String,
    val focusModeOffLabel: String,
    val focusTopicsHeader: String,
    val focusSelectTopicsHint: String,
    val focusClearTopicsBtn: String,
    val focusEmptyNewsTitle: String,
    val focusEmptyNewsSubtitle: String,
    val quietHoursActiveBadge: String,
    val quietHoursScheduleDesc: String,
    val quietHoursSyncDeferredNotice: String,
    val faqSuggestionsTitle: String,
    val faqSuggestionsSubtitle: String,
    val faqAttachBtn: String,
    val faqAttachedBadge: String,
    val faqLinkedRefsHeader: String,
    val faqOpenStandardBtn: String
)

object FocusAndFaqStringsRegistry {
    private val nl = FocusAndFaqStrings(
        focusModeTitle = "Focusmodus",
        focusModeSubtitle = "Toon alleen vaknieuws en dossiers voor uw geselecteerde onderwerpen",
        focusModeActiveBadge = "Focus actief",
        focusModeOffLabel = "Uit",
        focusTopicsHeader = "Focusonderwerpen",
        focusSelectTopicsHint = "Kies een of meer onderwerpen om uw overzicht te filteren",
        focusClearTopicsBtn = "Reset filters",
        focusEmptyNewsTitle = "Geen items binnen gekozen focusonderwerpen",
        focusEmptyNewsSubtitle = "Pas uw onderwerpselectie aan of schakel de focusmodus tijdelijk uit.",
        quietHoursActiveBadge = "Rustige uren actief (22:00–07:00)",
        quietHoursScheduleDesc = "Automatische synchronisatie wordt tussen 22:00 en 07:00 uitgesteld",
        quietHoursSyncDeferredNotice = "Rustige uren actief — automatische synchronisatie gepauzeerd",
        faqSuggestionsTitle = "Gerelateerde kennisbank & standaarden",
        faqSuggestionsSubtitle = "Koppel geverifieerde archiefstandaarden aan uw vraag",
        faqAttachBtn = "Koppelen",
        faqAttachedBadge = "Gekoppeld",
        faqLinkedRefsHeader = "Gekoppelde kennisbankbronnen",
        faqOpenStandardBtn = "Open bron"
    )

    private val en = FocusAndFaqStrings(
        focusModeTitle = "Focus Mode",
        focusModeSubtitle = "Show only professional news and dossiers for your selected topics",
        focusModeActiveBadge = "Focus active",
        focusModeOffLabel = "Off",
        focusTopicsHeader = "Focus topics",
        focusSelectTopicsHint = "Choose one or more topics to filter your feed",
        focusClearTopicsBtn = "Reset filters",
        focusEmptyNewsTitle = "No items match your selected focus topics",
        focusEmptyNewsSubtitle = "Adjust your topic selection or temporarily turn off Focus Mode.",
        quietHoursActiveBadge = "Quiet Hours active (22:00–07:00)",
        quietHoursScheduleDesc = "Automatic background sync is deferred between 22:00 and 07:00",
        quietHoursSyncDeferredNotice = "Quiet Hours active — automatic sync paused",
        faqSuggestionsTitle = "Related Knowledge Base & Standards",
        faqSuggestionsSubtitle = "Attach verified archival standards to your discussion",
        faqAttachBtn = "Attach",
        faqAttachedBadge = "Attached",
        faqLinkedRefsHeader = "Linked knowledge base references",
        faqOpenStandardBtn = "Open source"
    )

    private val de = FocusAndFaqStrings(
        focusModeTitle = "Fokusmodus",
        focusModeSubtitle = "Nur Fachnachrichten und Dossiers für ausgewählte Themen anzeigen",
        focusModeActiveBadge = "Fokus aktiv",
        focusModeOffLabel = "Aus",
        focusTopicsHeader = "Fokusthemen",
        focusSelectTopicsHint = "Wählen Sie ein oder mehrere Themen zum Filtern",
        focusClearTopicsBtn = "Filter zurücksetzen",
        focusEmptyNewsTitle = "Keine Einträge für ausgewählte Fokusthemen",
        focusEmptyNewsSubtitle = "Passen Sie Ihre Themenauswahl an oder deaktivieren Sie den Fokusmodus.",
        quietHoursActiveBadge = "Ruhezeiten aktiv (22:00–07:00)",
        quietHoursScheduleDesc = "Automatische Synchronisierung wird zwischen 22:00 und 07:00 pausiert",
        quietHoursSyncDeferredNotice = "Ruhezeiten aktiv — automatische Synchronisierung pausiert",
        faqSuggestionsTitle = "Verwandte Wissensdatenbank & Standards",
        faqSuggestionsSubtitle = "Verknüpfen Sie geprüfte Archivstandards mit Ihrem Thema",
        faqAttachBtn = "Verknüpfen",
        faqAttachedBadge = "Verknüpft",
        faqLinkedRefsHeader = "Verknüpfte Wissensquellen",
        faqOpenStandardBtn = "Quelle öffnen"
    )

    private val fr = FocusAndFaqStrings(
        focusModeTitle = "Mode Focus",
        focusModeSubtitle = "Afficher uniquement les actualités et dossiers des thèmes sélectionnés",
        focusModeActiveBadge = "Focus actif",
        focusModeOffLabel = "Désactivé",
        focusTopicsHeader = "Thèmes prioritaires",
        focusSelectTopicsHint = "Sélectionnez un ou plusieurs thèmes pour filtrer votre flux",
        focusClearTopicsBtn = "Réinitialiser",
        focusEmptyNewsTitle = "Aucun élément pour les thèmes sélectionnés",
        focusEmptyNewsSubtitle = "Modifiez vos thèmes ou désactivez temporairement le Mode Focus.",
        quietHoursActiveBadge = "Heures calmes actives (22:00–07:00)",
        quietHoursScheduleDesc = "La synchronisation automatique est reportée entre 22:00 et 07:00",
        quietHoursSyncDeferredNotice = "Heures calmes actives — synchronisation automatique en pause",
        faqSuggestionsTitle = "Base de connaissances & normes associées",
        faqSuggestionsSubtitle = "Associez des normes archivistiques vérifiées à votre sujet",
        faqAttachBtn = "Associer",
        faqAttachedBadge = "Associé",
        faqLinkedRefsHeader = "Références de la base de connaissances",
        faqOpenStandardBtn = "Ouvrir la source"
    )

    private val es = FocusAndFaqStrings(
        focusModeTitle = "Modo Enfoque",
        focusModeSubtitle = "Mostrar solo noticias y dosieres de los temas seleccionados",
        focusModeActiveBadge = "Enfoque activo",
        focusModeOffLabel = "Desactivado",
        focusTopicsHeader = "Temas de enfoque",
        focusSelectTopicsHint = "Elija uno o más temas para filtrar su resumen",
        focusClearTopicsBtn = "Restablecer",
        focusEmptyNewsTitle = "No hay elementos para los temas seleccionados",
        focusEmptyNewsSubtitle = "Ajuste su selección de temas o desactive temporalmente el Modo Enfoque.",
        quietHoursActiveBadge = "Horas de silencio activas (22:00–07:00)",
        quietHoursScheduleDesc = "La sincronización automática se pospone entre las 22:00 y las 07:00",
        quietHoursSyncDeferredNotice = "Horas de silencio activas — sincronización automática pausada",
        faqSuggestionsTitle = "Base de conocimientos y normas relacionadas",
        faqSuggestionsSubtitle = "Adjunte normas archivísticas verificadas a su consulta",
        faqAttachBtn = "Adjuntar",
        faqAttachedBadge = "Adjuntado",
        faqLinkedRefsHeader = "Referencias de la base de conocimientos",
        faqOpenStandardBtn = "Abrir fuente"
    )

    fun get(languageCode: String): FocusAndFaqStrings = when (languageCode.lowercase()) {
        "en" -> en
        "de" -> de
        "fr" -> fr
        "es" -> es
        else -> nl
    }
}
