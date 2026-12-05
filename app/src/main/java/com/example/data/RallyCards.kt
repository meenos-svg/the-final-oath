package com.example.data

/** What a live rally card in alliance chat offers right now (part 153). */
enum class RallyAction { JOIN, JOINED, FULL, LEADER, MARCHING, REPORT, ENDED }

data class RallyCardState(
    val action: RallyAction,
    /** "Gathering 04:32", "Marching 01:18", "Battle fought", "Rally disbanded". */
    val pill: String,
    val pvp: Boolean,
    val joiners: Int,
    val maxJoiners: Int,
    val pooled: Long,
    val cap: Long,
    /** "Cavalry only • T3+", or null when anyone may join. */
    val filter: String?
)

object RallyCards {
    /** Castles and the Citadel are war (PvP); bosses, dragons, the Wyrm and bastions are PvE. */
    fun isPvp(targetType: String) = targetType in setOf("KINGDOM", "PLAYER", "CITADEL", "STRONGHOLD", "LANDMARK", "TURRET")

    private val CLASS_NAMES = mapOf("infantry" to "Infantry", "cavalry" to "Cavalry", "archers" to "Ranged", "mages" to "Mage",
        "siege" to "Siege", "pikemen" to "Pikemen")

    fun filterText(classes: List<String>, minTier: Int): String? {
        val parts = buildList {
            if (classes.isNotEmpty()) add(classes.joinToString(" / ") { CLASS_NAMES[it] ?: it } + " only")
            if (minTier >= 2) add("T$minTier+")
        }
        return parts.joinToString(" • ").ifBlank { null }
    }

    private fun clock(ms: Long): String {
        val s = (ms.coerceAtLeast(0) + 999) / 1000
        return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%02d:%02d".format(s / 60, s % 60)
    }

    /** The card for rally [r] (null: it has dropped off the live list, so it's over). */
    fun state(r: AllianceRally?, myUid: String, nowMs: Long): RallyCardState {
        if (r == null) return RallyCardState(RallyAction.ENDED, "Rally over", false, 0, 0, 0, 0, null)
        val joiners = (r.participantUids.size - 1).coerceAtLeast(0)
        val base = RallyCardState(RallyAction.ENDED, "", isPvp(r.targetType), joiners, r.maxJoiners, r.pooledUnits, r.troopCap,
            filterText(r.allowedClasses, r.minTier))
        return when (r.status) {
            "GATHERING" -> {
                val left = r.launchAtEpochMs - nowMs
                val action = when {
                    r.leaderUid == myUid -> RallyAction.LEADER
                    myUid in r.participantUids -> RallyAction.JOINED
                    left <= 0 -> RallyAction.MARCHING
                    (r.maxJoiners > 0 && joiners >= r.maxJoiners) || (r.troopCap > 0 && r.pooledUnits >= r.troopCap) -> RallyAction.FULL
                    else -> RallyAction.JOIN
                }
                base.copy(action = action, pill = if (left > 0) "Gathering ${clock(left)}" else "Marching out")
            }
            "LAUNCHED", "MARCHING" -> base.copy(action = RallyAction.MARCHING,
                pill = (r.launchAtEpochMs - nowMs).let { if (it > 0) "Marching ${clock(it)}" else "Battle!" })
            "RESOLVED", "DONE" -> base.copy(action = RallyAction.REPORT, pill = "Battle fought — tap for report")
            else -> base.copy(action = RallyAction.ENDED, pill = "Rally disbanded")
        }
    }
}
