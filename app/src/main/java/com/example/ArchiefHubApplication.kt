package com.example

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/**
 * Root Hilt application entry point for ArchiefHub.
 * Firebase & App Check initialization intentionally remain in MainActivity.onCreate()
 * prior to ViewModel access so App Check tokens/intents are always configured first.
 */
@HiltAndroidApp
class ArchiefHubApplication : Application()
