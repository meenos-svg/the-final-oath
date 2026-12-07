package com.example.data

/**
 * part 186: one Storehouse per district and one in the Crownlands. Held, it pays every few minutes straight
 * into the holding alliance's Stronghold Treasury: its yield in Food and Wood, 75% of it in Stone, 35% in Gold.
 */
object Storehouse {
    const val STONE_SHARE = 0.75
    const val GOLD_SHARE = 0.35

    /** Food, Wood, Stone, Gold an hour for a Storehouse with [yieldPerHour]. */
    fun perHour(yieldPerHour: Long): List<Long> =
        listOf(yieldPerHour, yieldPerHour, (yieldPerHour * STONE_SHARE).toLong(), (yieldPerHour * GOLD_SHARE).toLong())

    fun payoutText(yieldPerHour: Long): String {
        val (f, w, s, g) = perHour(yieldPerHour)
        return "${formatCompact(f)} Food • ${formatCompact(w)} Wood • ${formatCompact(s)} Stone • ${formatCompact(g)} Gold / hour, " +
            "paid into the holding alliance's Stronghold Treasury"
    }
}
