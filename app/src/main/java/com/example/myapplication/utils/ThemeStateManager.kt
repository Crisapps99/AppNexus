package com.example.myapplication.utils

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object ThemeStateManager {
    var isDarkTheme by mutableStateOf(false)
        private set

    fun init(context: android.content.Context) {
        isDarkTheme = when (ThemeUtils.getSavedTheme(context)) {
            ThemeUtils.ThemeMode.DARK -> true
            ThemeUtils.ThemeMode.LIGHT -> false
            ThemeUtils.ThemeMode.SYSTEM -> {
                val nightMode = context.resources.configuration.uiMode and
                        android.content.res.Configuration.UI_MODE_NIGHT_MASK
                nightMode == android.content.res.Configuration.UI_MODE_NIGHT_YES
            }
        }
    }

    fun setDarkTheme(context: android.content.Context, dark: Boolean) {
        isDarkTheme = dark
        ThemeUtils.saveThemeNoRecreate(context, if (dark) ThemeUtils.ThemeMode.DARK else ThemeUtils.ThemeMode.LIGHT)
    }

    fun toggle(context: android.content.Context) {
        setDarkTheme(context, !isDarkTheme)
    }
}
