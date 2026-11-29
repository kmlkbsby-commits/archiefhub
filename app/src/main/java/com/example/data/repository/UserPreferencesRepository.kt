package com.example.data.repository

import android.content.Context
import androidx.datastore.preferences.core.edit
import com.example.data.local.PreferencesManager
import com.example.data.local.dataStore
import com.example.data.model.UserPreferences
import kotlinx.coroutines.flow.Flow

class UserPreferencesRepository(private val context: Context) {
    private val manager = PreferencesManager(context)

    val userPreferencesFlow: Flow<UserPreferences> = manager.userPreferencesFlow

    suspend fun updateLocationAndLanguage(location: String, language: String) {
        val upperLoc = location.uppercase()
        val lowerLoc = location.lowercase()
        val lowerLang = language.lowercase()
        context.dataStore.edit { preferences ->
            preferences[PreferencesManager.Keys.LOCATION] = lowerLoc
            preferences[PreferencesManager.Keys.COUNTRY] = upperLoc
            preferences[PreferencesManager.Keys.LANGUAGE] = lowerLang
        }
    }
}
