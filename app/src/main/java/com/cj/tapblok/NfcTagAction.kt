package com.cj.tapblok

import android.content.Context
import androidx.core.content.edit
import java.util.UUID

internal enum class NfcTagAction(val label: String, val pauseMinutes: Int = 0) {
    PAUSE_5("Pause for 5 minutes", 5),
    PAUSE_10("Pause for 10 minutes", 10),
    PAUSE_15("Pause for 15 minutes", 15),
    STOP("Turn blocking off"),
    TOGGLE("Standard tag");

    fun payload(context: Context): String {
        if (this == TOGGLE) return LEGACY_PAYLOAD
        val prefs = AppSettings.prefs(context)
        val token = prefs.getString(KEY_TAG_TOKEN, null) ?: UUID.randomUUID().toString().also {
            prefs.edit { putString(KEY_TAG_TOKEN, it) }
        }
        return "$name:$token"
    }

    companion object {
        private const val KEY_TAG_TOKEN = "nfc_action_token"
        private const val LEGACY_PAYLOAD = "work"

        fun fromPayload(context: Context, payload: String): NfcTagAction? {
            if (payload == LEGACY_PAYLOAD) return TOGGLE
            val token = AppSettings.prefs(context).getString(KEY_TAG_TOKEN, null) ?: return null
            return entries.firstOrNull { it != TOGGLE && payload == "${it.name}:$token" }
        }
    }
}
