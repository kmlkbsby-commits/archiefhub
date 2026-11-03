package com.example.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.data.local.dataStore
import com.example.data.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class UserPreferencesRepository(private val context: Context) {
    companion object {
        val SELECTED_LOCATION = stringPreferencesKey("selected_location")
        val SELECTED_LANGUAGE = stringPreferencesKey("selected_language")
    }

    val userPreferencesFlow: Flow<UserPreferences> = context.dataStore.data
        .map { preferences ->
            val location = preferences[SELECTED_LOCATION] 
                ?: preferences[stringPreferencesKey("selected_country")] 
                ?: "nl" // Varsayılan Hollanda
            val language = preferences[SELECTED_LANGUAGE] 
                ?: preferences[stringPreferencesKey("selected_language")] 
                ?: "nl" // Varsayılan Felemenkçe
            val themeModeStr = preferences[stringPreferencesKey("theme_mode")] ?: "SYSTEM"
            val isDark = when (themeModeStr) {
                "LIGHT" -> false
                "DARK" -> true
                else -> null
            }
            UserPreferences(
                selectedCountryCode = location.uppercase(),
                selectedLanguageCode = language.lowercase(),
                isDarkMode = isDark,
                quietHoursEnabled = preferences[booleanPreferencesKey("quiet_hours")] ?: true,
                communityRulesAccepted = preferences[booleanPreferencesKey("rules_accepted")] ?: false,
                isGoogleSignedIn = preferences[booleanPreferencesKey("google_signed_in")] ?: false,
                userEmail = preferences[stringPreferencesKey("user_email")],
                userName = preferences[stringPreferencesKey("user_name")],
                location = location,
                language = language
            )
        }

    suspend fun updateLocationAndLanguage(location: String, language: String) {
        context.dataStore.edit { preferences ->
            preferences[SELECTED_LOCATION] = location
            preferences[SELECTED_LANGUAGE] = language
            preferences[stringPreferencesKey("selected_country")] = location.uppercase()
            preferences[stringPreferencesKey("selected_language")] = language.lowercase()
        }
    }
}
