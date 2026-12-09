package com.example.data.local

import android.content.Context
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.uchqurDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "uchqur_prefs"
)

data class UserSettings(
    val deviceName: String = defaultDeviceName(),
    val groupRoomName: String = "ئۇچقۇر گۇرۇپپىسى",
    val darkMode: Boolean = false,
    val shakeToConnect: Boolean = true,
    val serverPort: Int = 8787,
    val updateManifestUrl: String = com.example.BuildConfig.UPDATE_MANIFEST_URL,
    val autoCheckUpdates: Boolean = true
) {
    companion object {
        fun defaultDeviceName(): String {
            val model = Build.MODEL?.takeIf { it.isNotBlank() } ?: "Android"
            return "ئۇچقۇر-$model"
        }
    }
}

class UserPreferencesStore(private val context: Context) {

    private object Keys {
        val DEVICE_NAME = stringPreferencesKey("device_name")
        val GROUP_ROOM = stringPreferencesKey("group_room")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val SHAKE_ENABLED = booleanPreferencesKey("shake_enabled")
        val SERVER_PORT = intPreferencesKey("server_port")
        val UPDATE_MANIFEST_URL = stringPreferencesKey("update_manifest_url")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
    }

    val settingsFlow: Flow<UserSettings> = context.uchqurDataStore.data.map { prefs ->
        UserSettings(
            deviceName = prefs[Keys.DEVICE_NAME] ?: UserSettings.defaultDeviceName(),
            groupRoomName = prefs[Keys.GROUP_ROOM] ?: "ئۇچقۇر گۇرۇپپىسى",
            darkMode = prefs[Keys.DARK_MODE] ?: false,
            shakeToConnect = prefs[Keys.SHAKE_ENABLED] ?: true,
            serverPort = prefs[Keys.SERVER_PORT] ?: 8787,
            updateManifestUrl = com.example.BuildConfig.UPDATE_MANIFEST_URL,
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true
        )
    }

    suspend fun updateDeviceName(name: String) {
        val cleaned = name.trim().take(40)
        if (cleaned.isNotEmpty()) {
            context.uchqurDataStore.edit { it[Keys.DEVICE_NAME] = cleaned }
        }
    }

    suspend fun updateGroupRoom(room: String) {
        val cleaned = room.trim().take(40)
        if (cleaned.isNotEmpty()) {
            context.uchqurDataStore.edit { it[Keys.GROUP_ROOM] = cleaned }
        }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.uchqurDataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setShakeToConnect(enabled: Boolean) {
        context.uchqurDataStore.edit { it[Keys.SHAKE_ENABLED] = enabled }
    }

    suspend fun updateManifestUrl(url: String) {
        context.uchqurDataStore.edit { it[Keys.UPDATE_MANIFEST_URL] = url.trim().take(300) }
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        context.uchqurDataStore.edit { it[Keys.AUTO_CHECK_UPDATES] = enabled }
    }

    suspend fun clearAll() {
        context.uchqurDataStore.edit { it.clear() }
    }
}
