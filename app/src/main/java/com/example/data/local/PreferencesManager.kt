package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppLanguage
import com.example.data.model.Country
import com.example.data.model.UserPreferences
import com.example.domain.compliance.TermsOfServicePolicy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "archiefhub_prefs")

class PreferencesManager(private val context: Context) {

    object Keys {
        val COUNTRY = stringPreferencesKey("selected_country")
        val LOCATION = stringPreferencesKey("selected_location")
        val LANGUAGE = stringPreferencesKey("selected_language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val QUIET_HOURS = booleanPreferencesKey("quiet_hours")
        val RULES_ACCEPTED = booleanPreferencesKey("rules_accepted")
        val TERMS_ACCEPTED_VERSION = stringPreferencesKey("terms_accepted_version")
        val TERMS_ACCEPTED_AT_EPOCH = longPreferencesKey("terms_accepted_at_epoch")
        val GOOGLE_SIGNED_IN = booleanPreferencesKey("google_signed_in")
        val USER_EMAIL = stringPreferencesKey("user_email")
        val USER_NAME = stringPreferencesKey("user_name")
        val LOCATION_PERMISSION_REQUESTED = booleanPreferencesKey("location_permission_requested")
        val FOCUS_MODE_ENABLED = booleanPreferencesKey("focus_mode_enabled")
        val FOCUS_TOPICS = stringSetPreferencesKey("focus_topics")
    }

    val userPreferencesFlow: Flow<UserPreferences> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val themeModeStr = prefs[Keys.THEME_MODE] ?: "SYSTEM"
            val isDark = when (themeModeStr) {
                "LIGHT" -> false
                "DARK" -> true
                else -> null
            }
            val rawCountry = (prefs[Keys.COUNTRY] ?: prefs[Keys.LOCATION] ?: "NL").uppercase()
            val country = if (Country.ALL.any { it.code == rawCountry }) rawCountry else "NL"
            val rawLang = (prefs[Keys.LANGUAGE] ?: "nl").lowercase()
            val lang = if (AppLanguage.ALL.any { it.code == rawLang }) rawLang else "nl"
            UserPreferences(
                selectedCountryCode = country,
                selectedLanguageCode = lang,
                isDarkMode = isDark,
                quietHoursEnabled = prefs[Keys.QUIET_HOURS] ?: true,
                communityRulesAccepted = prefs[Keys.RULES_ACCEPTED] ?: false,
                acceptedTermsVersion = prefs[Keys.TERMS_ACCEPTED_VERSION],
                acceptedTermsAtEpochMillis = prefs[Keys.TERMS_ACCEPTED_AT_EPOCH],
                isGoogleSignedIn = prefs[Keys.GOOGLE_SIGNED_IN] ?: false,
                userEmail = prefs[Keys.USER_EMAIL],
                userName = prefs[Keys.USER_NAME],
                location = country.lowercase(),
                language = lang,
                hasRequestedLocationPermission = prefs[Keys.LOCATION_PERMISSION_REQUESTED] ?: false,
                focusModeEnabled = prefs[Keys.FOCUS_MODE_ENABLED] ?: false,
                focusTopics = prefs[Keys.FOCUS_TOPICS] ?: emptySet()
            )
        }

    suspend fun setCountry(countryCode: String) {
        val codeUpper = countryCode.uppercase()
        val codeLower = countryCode.lowercase()
        context.dataStore.edit {
            it[Keys.COUNTRY] = codeUpper
            it[Keys.LOCATION] = codeLower
        }
    }

    suspend fun setLanguage(languageCode: String) {
        val lang = languageCode.lowercase()
        context.dataStore.edit {
            it[Keys.LANGUAGE] = lang
        }
    }

    suspend fun setThemeMode(mode: String) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode }
    }

    suspend fun setQuietHours(enabled: Boolean) {
        context.dataStore.edit { it[Keys.QUIET_HOURS] = enabled }
    }

    suspend fun setCommunityRulesAccepted(
        accepted: Boolean,
        version: String = TermsOfServicePolicy.CURRENT_VERSION,
        acceptedAtEpochMillis: Long = System.currentTimeMillis()
    ) {
        context.dataStore.edit {
            it[Keys.RULES_ACCEPTED] = accepted
            if (accepted) {
                it[Keys.TERMS_ACCEPTED_VERSION] = version
                it[Keys.TERMS_ACCEPTED_AT_EPOCH] = acceptedAtEpochMillis
            } else {
                it.remove(Keys.TERMS_ACCEPTED_VERSION)
                it.remove(Keys.TERMS_ACCEPTED_AT_EPOCH)
            }
        }
    }

    suspend fun setGoogleSignedIn(signedIn: Boolean, email: String? = null, name: String? = null) {
        context.dataStore.edit {
            it[Keys.GOOGLE_SIGNED_IN] = signedIn
            if (email != null) it[Keys.USER_EMAIL] = email else it.remove(Keys.USER_EMAIL)
            if (name != null) it[Keys.USER_NAME] = name else it.remove(Keys.USER_NAME)
        }
    }

    suspend fun setLocationPermissionRequested(requested: Boolean) {
        context.dataStore.edit { it[Keys.LOCATION_PERMISSION_REQUESTED] = requested }
    }

    suspend fun setFocusModeEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.FOCUS_MODE_ENABLED] = enabled }
    }

    suspend fun setFocusTopics(topics: Set<String>) {
        context.dataStore.edit { it[Keys.FOCUS_TOPICS] = topics }
    }

    suspend fun toggleFocusTopic(topic: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.FOCUS_TOPICS]?.toMutableSet() ?: mutableSetOf()
            if (!current.add(topic)) {
                current.remove(topic)
            }
            prefs[Keys.FOCUS_TOPICS] = current
        }
    }

    suspend fun clearAllData() {
        context.dataStore.edit { it.clear() }
    }
}
