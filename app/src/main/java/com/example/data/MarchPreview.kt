package com.example.data

import android.content.Context

/**
 * Part 235: admin preview of a new march army. When on, the admin's own marches on the realm map walk as the
 * Oathguard squad (Sprite Forge's 16-direction test bake). Only this phone changes; no one else sees it.
 */
object MarchPreview {
    const val SHEET = "march_oathguard"
    private const val FILE = "crownfall_preview"
    private const val KEY = "march_oathguard"
    private val state = androidx.compose.runtime.mutableStateOf(false)
    val on: Boolean get() = state.value

    fun init(ctx: Context) {
        state.value = ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY, false)
    }

    fun set(ctx: Context, value: Boolean) {
        state.value = value
        ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY, value).apply()
    }

    /** Tests only. */
    fun setForTest(value: Boolean) { state.value = value }
}
