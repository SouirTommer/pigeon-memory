package com.tommer.pigeonmemory.util

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import java.util.Locale

const val APP_LANGUAGE_ZH = "zh"
const val APP_LANGUAGE_EN = "en"

fun normalizeAppLanguage(language: String?): String =
    if (language.equals(APP_LANGUAGE_EN, ignoreCase = true)) APP_LANGUAGE_EN else APP_LANGUAGE_ZH

fun appLocaleFor(language: String?): Locale =
    if (normalizeAppLanguage(language) == APP_LANGUAGE_EN) {
        Locale.ENGLISH
    } else {
        Locale.TRADITIONAL_CHINESE
    }

/**
 * Wraps [context] with the user-selected app UI locale (`zh-TW` or `en`).
 * Uses a delta [Configuration] so non-locale fields (e.g., night mode, font scale) remain dynamic.
 * Suitable for both Activity `attachBaseContext` and non-Activity contexts (services, notifications, widgets).
 */
fun localizedContext(
    context: Context,
    language: String = Prefs(context).appLanguage
): Context {
    val locale = appLocaleFor(language)
    val config = Configuration().apply {
        setLocale(locale)
        setLocales(LocaleList(locale))
    }
    return context.createConfigurationContext(config)
}
