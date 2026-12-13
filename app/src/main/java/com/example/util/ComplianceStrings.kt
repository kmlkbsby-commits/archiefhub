package com.example.util

import com.example.domain.compliance.TermsOfServicePolicy

data class ComplianceStrings(
    val termsVersionPrefix: String,
    val termsStatusRowTitle: String,
    val termsAcceptedStatusPrefix: String,
    val termsNotAcceptedStatus: String,
    val termsReviewAcceptBtn: String,
    val termsGatedNotice: String,
    val termsFullBody: String,
    val reportReplyAction: String,
    val blockedUsersRowTitle: String,
    val blockedUsersDialogTitle: String,
    val blockedUsersEmpty: String,
    val unblockUserBtn: String,
    val userUnblockedNotice: String,
    val gdprExportDialogTitle: String,
    val gdprExportSubtitle: String,
    val gdprFormatLabel: String,
    val gdprGenerateBtn: String,
    val gdprGeneratingLabel: String,
    val gdprEmptyMessage: String,
    val gdprReadyTitle: String,
    val gdprRecordsCountPrefix: String,
    val gdprSaveToDeviceBtn: String,
    val gdprShareFileBtn: String,
    val gdprFileSavedNotice: String,
    val gdprFileSaveErrorNotice: String,
    val gdprScopeNote: String,
    val deleteScopeHeader: String,
    val deleteScopeBullets: List<String>,
    val deleteRetentionNote: String,
    val deleteConfirmCheckboxLabel: String,
    val deleteInProgressLabel: String,
    val deleteReauthTitle: String,
    val deleteReauthBody: String,
    val deleteReauthBtn: String
) {
    fun blockedUsersSubtitle(count: Int): String = "$blockedUsersRowTitle ($count)"
}

object ComplianceStringsRegistry {
    private val nl = ComplianceStrings(
        termsVersionPrefix = "Versie ${TermsOfServicePolicy.CURRENT_VERSION} • Van kracht: ${TermsOfServicePolicy.EFFECTIVE_DATE_ISO}",
        termsStatusRowTitle = "Gebruiksvoorwaarden & Gedragscode (UGC)",
        termsAcceptedStatusPrefix = "Geaccepteerd (v${TermsOfServicePolicy.CURRENT_VERSION}) op",
        termsNotAcceptedStatus = "Nog niet geaccepteerd voor v${TermsOfServicePolicy.CURRENT_VERSION}",
        termsReviewAcceptBtn = "Bekijken / Accepteren",
        termsGatedNotice = "Accepteer eerst de Gebruiksvoorwaarden (v${TermsOfServicePolicy.CURRENT_VERSION}) voordat u berichten, reacties of notities opslaat.",
        termsFullBody = "ArchiefHub Gebruiksvoorwaarden & Gedragscode (v${TermsOfServicePolicy.CURRENT_VERSION})\n\n" +
            "Door deel te nemen aan het vakforum, reacties te plaatsen of professionele notities op te slaan, gaat u akkoord met onderstaande bindende regels:\n\n" +
            "1. Verboden en aanstootgevende inhoud:\n" +
            "• Onrechtmatige, lasterlijke, bedreigende of aanstootgevende inhoud.\n" +
            "• Intimidatie, pesterijen of persoonlijke aanvallen op vakgenoten.\n" +
            "• Haatzaaiende uitingen, discriminatie of het aanzetten tot geweld.\n" +
            "• Schending van auteursrechten of intellectueel eigendom (plaats geen volledige beschermde scans of teksten zonder licentie).\n" +
            "• Schending van privacy en de AVG/GDPR (deel nooit vertrouwelijke persoonsgegevens uit beperkt openbare archieven).\n" +
            "• Ongevraagde reclame, spam of misleidende links.\n\n" +
            "2. Moderatie & Handhaving:\n" +
            "Gebruikers kunnen berichten en reacties direct rapporteren en auteurs blokkeren. Meldingen worden binnen ${TermsOfServicePolicy.MODERATION_SLA_HOURS} uur beoordeeld; bij overtreding wordt inhoud verwijderd en kan het account worden opgeschort.",
        reportReplyAction = "Reactie rapporteren",
        blockedUsersRowTitle = "Geblokkeerde gebruikers beheren",
        blockedUsersDialogTitle = "Geblokkeerde gebruikers",
        blockedUsersEmpty = "U heeft momenteel geen gebruikers geblokkeerd.",
        unblockUserBtn = "Deblokkeren",
        userUnblockedNotice = "Gebruiker gedeblokkeerd.",
        gdprExportDialogTitle = "Gegevens exporteren (AVG Art. 20)",
        gdprExportSubtitle = "Download of deel uw eigen ArchiefHub-gegevens in een gestandaardiseerd, machineleesbaar open formaat (JSON of CSV). Gegevens van andere gebruikers of systeemgeheimen worden nooit opgenomen.",
        gdprFormatLabel = "Kies exportformaat",
        gdprGenerateBtn = "Exportbestand voorbereiden",
        gdprGeneratingLabel = "Persoonlijke gegevens verzamelen en serialiseren…",
        gdprEmptyMessage = "Er zijn nog geen opgeslagen gegevens, notities, forumbijdragen of voorkeuren gevonden om te exporteren.",
        gdprReadyTitle = "Exportbestand gereed",
        gdprRecordsCountPrefix = "Aantal geëxporteerde records:",
        gdprSaveToDeviceBtn = "Opslaan op apparaat",
        gdprShareFileBtn = "Bestand delen",
        gdprFileSavedNotice = "AVG-exportbestand succesvol opgeslagen.",
        gdprFileSaveErrorNotice = "Kon het exportbestand niet opslaan.",
        gdprScopeNote = "Inhoud: profiel & toestemmingsversie, voorkeuren, leeslijst, recente weergaven, mesleki/evenementenlogboek, eigen forumberichten/reacties, AI-gesprekshistorie, geblokkeerde gebruikers en eigen meldingen.",
        deleteScopeHeader = "De volgende gegevens worden onherroepelijk gewist:",
        deleteScopeBullets = listOf(
            "Uw Firebase Authentication-account en cloudprofiel (/users/{uid})",
            "Uw leeslijst en opgeslagen archiefitems (cloud en Room)",
            "Uw professionele evenementenlogboek (cloud en lokaal)",
            "Al uw eigen forumonderwerpen en reacties",
            "Uw lokale voorkeuren, toestemmingshistorie, AI-chat, caches en blokkeerlijst"
        ),
        deleteRetentionNote = "Bewaarnorm: eventuele door u ingediende misbruikmeldingen kunnen voor wettelijke en moderatiecontrole geanonimiseerd bewaard blijven zonder koppeling aan uw account.",
        deleteConfirmCheckboxLabel = "Ik begrijp dat deze verwijdering permanent en onomkeerbaar is.",
        deleteInProgressLabel = "Account en gegevens permanent verwijderen…",
        deleteReauthTitle = "Opnieuw aanmelden vereist",
        deleteReauthBody = "Om veiligheidsredenen vereist Firebase een recente Google-aanmelding voordat uw account definitief mag worden verwijderd. Meld u opnieuw aan en bevestig nogmaals.",
        deleteReauthBtn = "Opnieuw aanmelden met Google"
    )

    private val en = ComplianceStrings(
        termsVersionPrefix = "Version ${TermsOfServicePolicy.CURRENT_VERSION} • Effective: ${TermsOfServicePolicy.EFFECTIVE_DATE_ISO}",
        termsStatusRowTitle = "Terms of Service & Conduct (UGC)",
        termsAcceptedStatusPrefix = "Accepted (v${TermsOfServicePolicy.CURRENT_VERSION}) on",
        termsNotAcceptedStatus = "Not yet accepted for v${TermsOfServicePolicy.CURRENT_VERSION}",
        termsReviewAcceptBtn = "Review / Accept",
        termsGatedNotice = "Please accept the Terms of Service (v${TermsOfServicePolicy.CURRENT_VERSION}) before posting topics, replies, or saving professional logs.",
        termsFullBody = "ArchiefHub Terms of Service & Community Guidelines (v${TermsOfServicePolicy.CURRENT_VERSION})\n\n" +
            "By creating topics, posting replies, or saving professional logs on ArchiefHub, you agree to these binding terms:\n\n" +
            "1. Prohibited & Objectionable Content:\n" +
            "• Unlawful, defamatory, fraudulent, or otherwise objectionable content.\n" +
            "• Harassment, intimidation, bullying, or personal attacks.\n" +
            "• Hate speech, discrimination, or incitement to violence.\n" +
            "• Copyright or intellectual property infringement (do not share unauthorized scans or protected texts).\n" +
            "• Privacy & GDPR violations (never expose personal data from restricted archival holdings).\n" +
            "• Unsolicited advertising, spam, or deceptive links.\n\n" +
            "2. Moderation & Enforcement:\n" +
            "Users can report content and block authors at any time. Moderators review reports within ${TermsOfServicePolicy.MODERATION_SLA_HOURS} hours, remove violating content, and suspend non-compliant accounts.",
        reportReplyAction = "Report reply",
        blockedUsersRowTitle = "Manage blocked users",
        blockedUsersDialogTitle = "Blocked users",
        blockedUsersEmpty = "You have not blocked any users.",
        unblockUserBtn = "Unblock",
        userUnblockedNotice = "User unblocked.",
        gdprExportDialogTitle = "Export my data (GDPR Art. 20)",
        gdprExportSubtitle = "Download or share your personal ArchiefHub data in a structured, machine-readable open format (JSON or CSV). Other users' private data and system secrets are strictly excluded.",
        gdprFormatLabel = "Choose export format",
        gdprGenerateBtn = "Prepare export file",
        gdprGeneratingLabel = "Collecting and serializing your personal data…",
        gdprEmptyMessage = "No saved items, notes, forum posts, or profile data found to export yet.",
        gdprReadyTitle = "Export file ready",
        gdprRecordsCountPrefix = "Exported records:",
        gdprSaveToDeviceBtn = "Save to device",
        gdprShareFileBtn = "Share file",
        gdprFileSavedNotice = "GDPR export file saved successfully.",
        gdprFileSaveErrorNotice = "Unable to save the export file.",
        gdprScopeNote = "Included: profile & consent metadata, preferences, reading list, recently viewed, professional event logs, your forum topics & replies, assistant history, blocked users, and your own submitted reports.",
        deleteScopeHeader = "The following data will be permanently erased:",
        deleteScopeBullets = listOf(
            "Your Firebase Authentication account and cloud profile (/users/{uid})",
            "Your saved reading list in cloud and local Room storage",
            "Your professional event logs in cloud and local storage",
            "All forum topics and replies authored by you",
            "Local preferences, consent record, assistant history, caches, and blocklist"
        ),
        deleteRetentionNote = "Retention notice: submitted abuse reports may be retained in anonymized audit logs where required for platform safety without remaining linked to your identity.",
        deleteConfirmCheckboxLabel = "I understand this deletion is permanent and cannot be undone.",
        deleteInProgressLabel = "Permanently deleting account and data…",
        deleteReauthTitle = "Recent sign-in required",
        deleteReauthBody = "For security, Firebase requires a fresh Google sign-in before permanently deleting your account. Please sign in again and retry.",
        deleteReauthBtn = "Re-authenticate with Google"
    )

    private val de = ComplianceStrings(
        termsVersionPrefix = "Version ${TermsOfServicePolicy.CURRENT_VERSION} • Gültig ab: ${TermsOfServicePolicy.EFFECTIVE_DATE_ISO}",
        termsStatusRowTitle = "Nutzungsbedingungen & Verhaltenskodex (UGC)",
        termsAcceptedStatusPrefix = "Akzeptiert (v${TermsOfServicePolicy.CURRENT_VERSION}) am",
        termsNotAcceptedStatus = "Noch nicht akzeptiert für v${TermsOfServicePolicy.CURRENT_VERSION}",
        termsReviewAcceptBtn = "Prüfen / Akzeptieren",
        termsGatedNotice = "Bitte akzeptieren Sie zuerst die Nutzungsbedingungen (v${TermsOfServicePolicy.CURRENT_VERSION}), bevor Sie Beiträge, Antworten oder Notizen speichern.",
        termsFullBody = "ArchiefHub Nutzungsbedingungen & Verhaltenskodex (v${TermsOfServicePolicy.CURRENT_VERSION})\n\n" +
            "Mit dem Veröffentlichen von Themen, Antworten oder Fachnotizen stimmen Sie diesen Regeln zu:\n\n" +
            "1. Verbotene und anstößige Inhalte:\n" +
            "• Rechtswidrige, verleumderische oder anstößige Inhalte.\n" +
            "• Belästigung, Einschüchterung oder persönliche Angriffe.\n" +
            "• Hassrede, Diskriminierung oder Aufruf zu Gewalt.\n" +
            "• Urheberrechts- und Schutzrechtsverletzungen.\n" +
            "• Verstöße gegen den Datenschutz / DSGVO (keine geschützten Personendaten veröffentlichen).\n" +
            "• Spam und unerlaubte Werbung.\n\n" +
            "2. Moderation & Durchsetzung:\n" +
            "Inhalte können gemeldet und Autoren blockiert werden. Meldungen werden innerhalb von ${TermsOfServicePolicy.MODERATION_SLA_HOURS} Stunden geprüft; bei Verstößen werden Inhalte entfernt und Konten gesperrt.",
        reportReplyAction = "Antwort melden",
        blockedUsersRowTitle = "Blockierte Nutzer verwalten",
        blockedUsersDialogTitle = "Blockierte Nutzer",
        blockedUsersEmpty = "Sie haben derzeit keine Nutzer blockiert.",
        unblockUserBtn = "Entsperren",
        userUnblockedNotice = "Blockierung aufgehoben.",
        gdprExportDialogTitle = "Daten exportieren (DSGVO Art. 20)",
        gdprExportSubtitle = "Laden oder teilen Sie Ihre eigenen ArchiefHub-Daten in einem maschinenlesbaren offenen Format (JSON oder CSV). Daten anderer Nutzer oder Systemgeheimnisse sind ausgeschlossen.",
        gdprFormatLabel = "Exportformat wählen",
        gdprGenerateBtn = "Exportdatei erstellen",
        gdprGeneratingLabel = "Persönliche Daten werden gesammelt und serialisiert…",
        gdprEmptyMessage = "Noch keine gespeicherten Elemente, Notizen oder Forenbeiträge zum Export vorhanden.",
        gdprReadyTitle = "Exportdatei bereit",
        gdprRecordsCountPrefix = "Exportierte Datensätze:",
        gdprSaveToDeviceBtn = "Auf Gerät speichern",
        gdprShareFileBtn = "Datei teilen",
        gdprFileSavedNotice = "DSGVO-Exportdatei erfolgreich gespeichert.",
        gdprFileSaveErrorNotice = "Exportdatei konnte nicht gespeichert werden.",
        gdprScopeNote = "Umfang: Profil & Zustimmungsversion, Einstellungen, Merkliste, zuletzt angesehen, Veranstaltungsprotokolle, eigene Forenthemen & Antworten, Assistentenverlauf, blockierte Nutzer und eigene Meldungen.",
        deleteScopeHeader = "Folgende Daten werden unwiderruflich gelöscht:",
        deleteScopeBullets = listOf(
            "Ihr Firebase-Auth-Konto und Cloud-Profil (/users/{uid})",
            "Ihre Merkliste in Cloud und lokalem Room-Speicher",
            "Ihre beruflichen Veranstaltungsprotokolle",
            "Alle von Ihnen erstellten Forenthemen und Antworten",
            "Lokale Einstellungen, Einwilligungsdaten, Chatverlauf, Caches und Sperrliste"
        ),
        deleteRetentionNote = "Hinweis zur Aufbewahrung: Gemeldete Sicherheitsvorfälle können aus rechtlichen Gründen anonymisiert aufbewahrt werden.",
        deleteConfirmCheckboxLabel = "Ich verstehe, dass diese Löschung endgültig und unwiderruflich ist.",
        deleteInProgressLabel = "Konto und Daten werden dauerhaft gelöscht…",
        deleteReauthTitle = "Erneute Anmeldung erforderlich",
        deleteReauthBody = "Aus Sicherheitsgründen verlangt Firebase vor der Kontolöschung eine aktuelle Google-Anmeldung. Bitte melden Sie sich erneut an.",
        deleteReauthBtn = "Erneut mit Google anmelden"
    )

    private val fr = ComplianceStrings(
        termsVersionPrefix = "Version ${TermsOfServicePolicy.CURRENT_VERSION} • En vigueur : ${TermsOfServicePolicy.EFFECTIVE_DATE_ISO}",
        termsStatusRowTitle = "Conditions d'utilisation & Charte (UGC)",
        termsAcceptedStatusPrefix = "Acceptée (v${TermsOfServicePolicy.CURRENT_VERSION}) le",
        termsNotAcceptedStatus = "Non encore acceptée pour v${TermsOfServicePolicy.CURRENT_VERSION}",
        termsReviewAcceptBtn = "Consulter / Accepter",
        termsGatedNotice = "Veuillez accepter les Conditions d'utilisation (v${TermsOfServicePolicy.CURRENT_VERSION}) avant de publier ou d'enregistrer des notes.",
        termsFullBody = "Conditions d'utilisation et Charte ArchiefHub (v${TermsOfServicePolicy.CURRENT_VERSION})\n\n" +
            "En publiant sur le forum, en répondant ou en enregistrant des notes professionnelles, vous acceptez ces règles :\n\n" +
            "1. Contenus interdits :\n" +
            "• Contenus illicites, diffamatoires ou répréhensibles.\n" +
            "• Harcèlement, intimidation ou attaques personnelles.\n" +
            "• Discours haineux, discrimination ou incitation à la violence.\n" +
            "• Atteintes au droit d'auteur ou à la propriété intellectuelle.\n" +
            "• Violations de la vie privée et du RGPD (ne divulguez aucune donnée personnelle protégée).\n" +
            "• Spam et publicité non sollicitée.\n\n" +
            "2. Modération et sanctions :\n" +
            "Les utilisateurs peuvent signaler des contenus et bloquer des auteurs. Les signalements sont traités sous ${TermsOfServicePolicy.MODERATION_SLA_HOURS} heures avec suppression et suspension possible.",
        reportReplyAction = "Signaler la réponse",
        blockedUsersRowTitle = "Gérer les utilisateurs bloqués",
        blockedUsersDialogTitle = "Utilisateurs bloqués",
        blockedUsersEmpty = "Vous n'avez bloqué aucun utilisateur.",
        unblockUserBtn = "Débloquer",
        userUnblockedNotice = "Utilisateur débloqué.",
        gdprExportDialogTitle = "Exporter mes données (RGPD Art. 20)",
        gdprExportSubtitle = "Téléchargez ou partagez vos données ArchiefHub dans un format ouvert structuré (JSON ou CSV). Aucune donnée d'autres utilisateurs ni secret système n'est inclus.",
        gdprFormatLabel = "Choisir le format d'export",
        gdprGenerateBtn = "Préparer l'export",
        gdprGeneratingLabel = "Collecte et sérialisation de vos données personnelles…",
        gdprEmptyMessage = "Aucune donnée enregistrée, note ou publication trouvée pour l'export.",
        gdprReadyTitle = "Fichier d'export prêt",
        gdprRecordsCountPrefix = "Enregistrements exportés :",
        gdprSaveToDeviceBtn = "Enregistrer sur l'appareil",
        gdprShareFileBtn = "Partager le fichier",
        gdprFileSavedNotice = "Export RGPD enregistré avec succès.",
        gdprFileSaveErrorNotice = "Impossible d'enregistrer le fichier d'export.",
        gdprScopeNote = "Contenu : profil et version de consentement, préférences, liste de lecture, historique récent, journal d'événements, sujets et réponses du forum, historique IA, utilisateurs bloqués et vos signalements.",
        deleteScopeHeader = "Les données suivantes seront supprimées définitivement :",
        deleteScopeBullets = listOf(
            "Votre compte Firebase Authentication et profil cloud (/users/{uid})",
            "Votre liste de lecture (cloud et base locale Room)",
            "Votre journal professionnel d'événements",
            "Tous vos sujets et réponses publiés sur le forum",
            "Préférences locales, consentement, historique IA, caches et liste de blocage"
        ),
        deleteRetentionNote = "Note de conservation : les signalements d'abus soumis peuvent être conservés de façon anonymisée à des fins de sécurité légale.",
        deleteConfirmCheckboxLabel = "Je comprends que cette suppression est définitive et irréversible.",
        deleteInProgressLabel = "Suppression définitive du compte et des données…",
        deleteReauthTitle = "Reconnexion requise",
        deleteReauthBody = "Pour votre sécurité, Firebase exige une connexion Google récente avant de supprimer définitivement votre compte. Veuillez vous reconnecter.",
        deleteReauthBtn = "Se reconnecter avec Google"
    )

    private val es = ComplianceStrings(
        termsVersionPrefix = "Versión ${TermsOfServicePolicy.CURRENT_VERSION} • Vigencia: ${TermsOfServicePolicy.EFFECTIVE_DATE_ISO}",
        termsStatusRowTitle = "Términos de Uso y Conducta (UGC)",
        termsAcceptedStatusPrefix = "Aceptado (v${TermsOfServicePolicy.CURRENT_VERSION}) el",
        termsNotAcceptedStatus = "Pendiente de aceptación para v${TermsOfServicePolicy.CURRENT_VERSION}",
        termsReviewAcceptBtn = "Ver / Aceptar",
        termsGatedNotice = "Acepta los Términos de Uso (v${TermsOfServicePolicy.CURRENT_VERSION}) antes de publicar temas, respuestas o guardar notas.",
        termsFullBody = "Términos de Uso y Código de Conducta de ArchiefHub (v${TermsOfServicePolicy.CURRENT_VERSION})\n\n" +
            "Al crear temas, responder en el foro o guardar registros profesionales, aceptas estas normas:\n\n" +
            "1. Contenido prohibido u objetable:\n" +
            "• Contenido ilícito, difamatorio u objetable.\n" +
            "• Acoso, intimidación o ataques personales.\n" +
            "• Discurso de odio, discriminación o incitación a la violencia.\n" +
            "• Infracciones de derechos de autor o propiedad intelectual.\n" +
            "• Violaciones de privacidad y RGPD (no publiques datos personales protegidos).\n" +
            "• Spam y publicidad no autorizada.\n\n" +
            "2. Moderación y cumplimiento:\n" +
            "Los usuarios pueden reportar contenido y bloquear autores. Los reportes se revisan en ${TermsOfServicePolicy.MODERATION_SLA_HOURS} horas, eliminando infracciones y suspendiendo cuentas.",
        reportReplyAction = "Reportar respuesta",
        blockedUsersRowTitle = "Gestionar usuarios bloqueados",
        blockedUsersDialogTitle = "Usuarios bloqueados",
        blockedUsersEmpty = "No has bloqueado a ningún usuario.",
        unblockUserBtn = "Desbloquear",
        userUnblockedNotice = "Usuario desbloqueado.",
        gdprExportDialogTitle = "Exportar mis datos (RGPD Art. 20)",
        gdprExportSubtitle = "Descarga o comparte tus propios datos de ArchiefHub en un formato abierto legible por máquina (JSON o CSV). Nunca se incluyen datos de terceros ni secretos del sistema.",
        gdprFormatLabel = "Elegir formato de exportación",
        gdprGenerateBtn = "Preparar archivo",
        gdprGeneratingLabel = "Recopilando y serializando tus datos personales…",
        gdprEmptyMessage = "Aún no hay elementos guardados, notas ni publicaciones para exportar.",
        gdprReadyTitle = "Archivo de exportación listo",
        gdprRecordsCountPrefix = "Registros exportados:",
        gdprSaveToDeviceBtn = "Guardar en dispositivo",
        gdprShareFileBtn = "Compartir archivo",
        gdprFileSavedNotice = "Archivo RGPD guardado correctamente.",
        gdprFileSaveErrorNotice = "No se pudo guardar el archivo de exportación.",
        gdprScopeNote = "Incluye: perfil y versión de consentimiento, preferencias, lista de lectura, vistos recientemente, registro de eventos, tus temas y respuestas del foro, historial IA, usuarios bloqueados y tus reportes.",
        deleteScopeHeader = "Se eliminarán permanentemente los siguientes datos:",
        deleteScopeBullets = listOf(
            "Tu cuenta de Firebase Authentication y perfil en la nube (/users/{uid})",
            "Tu lista de lectura en la nube y almacenamiento local Room",
            "Tu registro profesional de eventos",
            "Todos los temas y respuestas creados por ti en el foro",
            "Preferencias locales, registro de consentimiento, historial IA, cachés y bloqueos"
        ),
        deleteRetentionNote = "Nota de retención: los reportes de abuso enviados pueden conservarse de forma anonimizada por seguridad y cumplimiento legal.",
        deleteConfirmCheckboxLabel = "Entiendo que esta eliminación es permanente e irreversible.",
        deleteInProgressLabel = "Eliminando cuenta y datos permanentemente…",
        deleteReauthTitle = "Reautenticación requerida",
        deleteReauthBody = "Por seguridad, Firebase requiere un inicio de sesión reciente con Google antes de eliminar tu cuenta permanentemente. Vuelve a iniciar sesión e inténtalo de nuevo.",
        deleteReauthBtn = "Volver a iniciar sesión con Google"
    )

    fun get(languageCode: String): ComplianceStrings = when (languageCode.lowercase()) {
        "en" -> en
        "de" -> de
        "fr" -> fr
        "es" -> es
        else -> nl
    }
}
