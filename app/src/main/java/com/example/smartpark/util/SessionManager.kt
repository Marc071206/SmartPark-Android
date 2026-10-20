package com.example.smartpark.util

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "smart_parking_prefs")
private val KEY_USER_ID = stringPreferencesKey("logged_in_user_id")

/**
 * Since we are NOT using supabase.auth, there is no session token to
 * manage — we simply remember which local "users" row the person logged
 * in as.
 */
class SessionManager(private val context: Context) {

    val userIdFlow: Flow<String?> = context.dataStore.data.map { it[KEY_USER_ID] }

    suspend fun saveLoggedInUser(userId: String) {
        context.dataStore.edit { it[KEY_USER_ID] = userId }
    }

    suspend fun logout() {
        context.dataStore.edit { it.remove(KEY_USER_ID) }
    }
}
