package com.example.myapplication.utils

import android.content.Context
import android.content.SharedPreferences

object SettingsManager {

    private const val PREFS_NAME = "nexus_settings_prefs"
    private const val KEY_ORB_SIZE = "orb_size"
    private const val KEY_SENSITIVITY = "sensitivity"
    private const val KEY_LANGUAGE = "language"
    private const val KEY_ALWAYS_LISTEN = "always_listen"
    private const val KEY_DARK_MODE = "dark_mode"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getOrbSize(context: Context): Int {
        return prefs(context).getInt(KEY_ORB_SIZE, 75)
    }

    fun setOrbSize(context: Context, size: Int) {
        prefs(context).edit().putInt(KEY_ORB_SIZE, size.coerceIn(40, 120)).apply()
    }

    fun getSensitivity(context: Context): Int {
        return prefs(context).getInt(KEY_SENSITIVITY, 3)
    }

    fun setSensitivity(context: Context, value: Int) {
        prefs(context).edit().putInt(KEY_SENSITIVITY, value.coerceIn(1, 5)).apply()
    }

    fun getLanguage(context: Context): String {
        return prefs(context).getString(KEY_LANGUAGE, "Español (ES)") ?: "Español (ES)"
    }

    fun setLanguage(context: Context, lang: String) {
        prefs(context).edit().putString(KEY_LANGUAGE, lang).apply()
    }

    fun isAlwaysListening(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_ALWAYS_LISTEN, true)
    }

    fun setAlwaysListening(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ALWAYS_LISTEN, enabled).apply()
    }

    fun getDarkMode(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_DARK_MODE, false)
    }

    fun setDarkMode(context: Context, dark: Boolean) {
        prefs(context).edit().putBoolean(KEY_DARK_MODE, dark).apply()
    }
}
