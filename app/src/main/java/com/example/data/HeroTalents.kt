package com.example.data

import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

/** Part 199: one talent in a hero's tree. [effects] are per rank; the hidden ability ([ability]) has one rank. */
data class TalentNode(
    val key: String, val branch: Int, val branchName: String, val tier: Int, val name: String,
    val max: Int, val cost: Int, val effects: Map<String, Double>, val ability: Boolean, val rank: Int, val needs: Int
) {
    val maxed: Boolean get() = rank >= max
    /** "+1.5% Cav ATK" per rank (or for the ability). */
    fun effectText(times: Int = 1): String = effects.entries.joinToString(", ") { (k, v) -> HeroTalents.effectLabel(k, v * times) }
}

data class HeroTalentState(
    val hero: String = "", val scrolls: Long = 0, val gems: Long = 0, val stars: Int = 0, val cap: Int = 0, val used: Int = 0,
    val branchRanks: Map<Int, Int> = emptyMap(), val resetCost: Int = 0, val effects: Map<String, Double> = emptyMap(),
    val nodes: List<TalentNode> = emptyList(), val refunded: Long = 0
) {
    val branches: List<Pair<Int, String>> get() = nodes.map { it.branch to it.branchName }.distinct().sortedBy { it.first }
    fun inBranch(b: Int): Int = branchRanks[b] ?: 0
    /** Why this talent can't take another rank right now, or null when it can. */
    fun blocker(n: TalentNode): String? = when {
        stars < 1 -> "Summon this hero first"
        n.maxed -> "Top rank"
        inBranch(n.branch) < n.needs -> "Needs ${n.needs} ranks in ${n.branchName}"
        used >= cap -> "All $cap ranks used (more at higher stars)"
        scrolls < n.cost -> "Needs ${n.cost} 🔮"
        else -> null
    }
}

object HeroTalents {
    /** Ranks a hero can hold: 6 + 4 a star (server: cf_hero_talent_cap). */
    fun cap(stars: Int): Int = if (stars < 1) 0 else 6 + 4 * stars.coerceAtMost(5)

    fun effectLabel(key: String, v: Double): String = when (key) {
        "march_cap" -> "+${formatCompact(Math.round(v))} march size"
        else -> "+${if (v % 1.0 == 0.0) "%.0f".format(v) else "%.1f".format(v)}% ${label(key)}"
    }

    private fun label(key: String): String = when {
        key == "red" -> "damage taken ↓"
        key.startsWith("skill_") -> "${Heroes.passiveLabel("atk_" + key.removePrefix("skill_")).removeSuffix(" ATK")} hero-skill damage"
        else -> Heroes.passiveLabel(key)
    }

    private fun JsonObject.s(k: String) = (this[k] as? JsonPrimitive)?.contentOrNull
    private fun JsonObject.d(k: String) = s(k)?.toDoubleOrNull() ?: 0.0
    private fun JsonObject.i(k: String) = d(k).toInt()
    private fun nums(o: Any?): Map<String, Double> = (o as? JsonObject).orEmpty()
        .mapNotNull { (k, v) -> (v as? JsonPrimitive)?.contentOrNull?.toDoubleOrNull()?.let { k to it } }.toMap()

    fun parse(o: JsonObject) = HeroTalentState(
        hero = o.s("hero").orEmpty(), scrolls = o.d("scrolls").toLong(), gems = o.d("gems").toLong(), stars = o.i("stars"),
        cap = o.i("cap"), used = o.i("used"),
        branchRanks = nums(o["branch_ranks"]).mapNotNull { (k, v) -> k.toIntOrNull()?.let { it to v.toInt() } }.toMap(),
        resetCost = o.i("reset_cost"), effects = nums(o["effects"]),
        nodes = (o["nodes"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }.map {
            TalentNode(it.s("key").orEmpty(), it.i("branch"), it.s("branch_name").orEmpty(), it.i("tier"), it.s("name").orEmpty(),
                it.i("max"), it.i("cost"), nums(it["effects"]), it.s("ability") == "true", it.i("rank"), it.i("needs"))
        },
        refunded = o.d("refunded").toLong()
    )
}

class HeroTalentRepository {
    private val client get() = SupabaseProvider.client

    suspend fun load(hero: String): Result<HeroTalentState> = supabaseResult {
        HeroTalents.parse(client.postgrest.rpc("hero_talents", buildJsonObject { put("p_hero", hero) }).decodeAs<JsonObject>())
    }

    suspend fun learn(hero: String, node: String, ranks: Int = 1): Result<HeroTalentState> = supabaseResult {
        HeroTalents.parse(client.postgrest.rpc("learn_hero_talent", buildJsonObject {
            put("p_hero", hero); put("p_node", node); put("p_ranks", ranks)
        }).decodeAs<JsonObject>())
    }

    suspend fun reset(hero: String): Result<HeroTalentState> = supabaseResult {
        HeroTalents.parse(client.postgrest.rpc("reset_hero_talents", buildJsonObject { put("p_hero", hero) }).decodeAs<JsonObject>())
    }
}
