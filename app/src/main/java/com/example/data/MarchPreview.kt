package com.example.data

import android.content.Context

/**
 * Part 235: admin preview of a new march army. When on, the admin's own marches on the realm map walk as the
 * chosen squad (Sprite Forge 16-direction bakes). Only this phone changes; no one else sees it.
 * Part 238: a choice of armies to preview: Oathguard (Sprite Forge's own builder) or the Royal Knight (a Tripo
 * model animated, armed and baked by Sprite Forge).
 */
object MarchPreview {
    /** The armies that can be previewed: sheet name to the name shown in the Admin panel. */
    val ARMIES = listOf("march_oathguard" to "Oathguard", "march_royalknight" to "Royal Knight")
    private const val FILE = "crownfall_preview"
    private const val KEY = "march_oathguard"
    private const val KEY_SHEET = "march_preview_sheet"
    private val state = androidx.compose.runtime.mutableStateOf(false)
    private val sheet = androidx.compose.runtime.mutableStateOf(ARMIES.first().first)
    val on: Boolean get() = state.value
    /** The sheet the preview walks as. */
    val SHEET: String get() = sheet.value

    fun init(ctx: Context) {
        val prefs = ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        state.value = prefs.getBoolean(KEY, false)
        sheet.value = prefs.getString(KEY_SHEET, null)?.takeIf { s -> ARMIES.any { it.first == s } } ?: ARMIES.first().first
    }

    fun set(ctx: Context, value: Boolean) {
        state.value = value
        ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY, value).apply()
    }

    fun choose(ctx: Context, sheetName: String) {
        if (ARMIES.none { it.first == sheetName }) return
        sheet.value = sheetName
        ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY_SHEET, sheetName).apply()
    }

    /** Tests only. */
    fun setForTest(value: Boolean, sheetName: String = ARMIES.first().first) { state.value = value; sheet.value = sheetName }
}
