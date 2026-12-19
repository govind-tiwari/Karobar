package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "lekhabill_prefs")

class UserPreferences(context: Context) {
  private val appContext = context.applicationContext

  private fun activeBusinessKey(userId: String) = stringPreferencesKey("active_business_$userId")
  private fun lastSyncKey(userId: String) = longPreferencesKey("last_sync_$userId")
  private val themeModeKey = stringPreferencesKey("theme_mode")

  fun activeBusinessId(userId: String): Flow<String?> =
    appContext.dataStore.data.map { prefs -> prefs[activeBusinessKey(userId)] }

  suspend fun setActiveBusinessId(userId: String, businessId: String) {
    appContext.dataStore.edit { prefs -> prefs[activeBusinessKey(userId)] = businessId }
  }

  fun lastSyncMs(userId: String): Flow<Long> =
    appContext.dataStore.data.map { prefs -> prefs[lastSyncKey(userId)] ?: 0L }

  suspend fun setLastSyncMs(userId: String, timestampMs: Long) {
    appContext.dataStore.edit { prefs -> prefs[lastSyncKey(userId)] = timestampMs }
  }

  val themeMode: Flow<String> =
    appContext.dataStore.data.map { prefs -> prefs[themeModeKey] ?: "SYSTEM" }

  suspend fun setThemeMode(mode: String) {
    appContext.dataStore.edit { prefs -> prefs[themeModeKey] = mode }
  }
}
