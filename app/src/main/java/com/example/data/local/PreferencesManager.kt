package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppLanguage
import com.example.data.model.Country
import com.example.data.model.UserPreferences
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
        val GOOGLE_SIGNED_IN = booleanPreferencesKey("google_signed_in")
        val USER_EMAIL = stringPreferencesKey("user_email")
        val USER_NAME = stringPreferencesKey("user_name")
        val LOCATION_PERMISSION_REQUESTED = booleanPreferencesKey("location_permission_requested")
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
                isGoogleSignedIn = prefs[Keys.GOOGLE_SIGNED_IN] ?: false,
                userEmail = prefs[Keys.USER_EMAIL],
                userName = prefs[Keys.USER_NAME],
                location = country.lowercase(),
                language = lang,
                hasRequestedLocationPermission = prefs[Keys.LOCATION_PERMISSION_REQUESTED] ?: false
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

    suspend fun setCommunityRulesAccepted(accepted: Boolean) {
        context.dataStore.edit { it[Keys.RULES_ACCEPTED] = accepted }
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

    suspend fun clearAllData() {
        context.dataStore.edit { it.clear() }
    }
}
