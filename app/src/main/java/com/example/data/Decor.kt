package com.example.data

import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put

/** The four Decorate slots (part 142). */
enum class DecorKind(val key: String, val title: String, val icon: String, val shows: String) {
    FRAME("FRAME", "Frames", "◎", "Around your portrait in chat"),
    MARCH("MARCH", "March", "🐎", "Your armies on the realm map"),
    CASTLE("CASTLE", "Castle", "🏰", "Your castle on the realm map"),
    WINGS("WINGS", "Wings", "🪽", "Behind your castle on the realm map"),
    BUBBLE("BUBBLE", "Bubbles", "💬", "Your messages in chat"),
    TELEPORT("TELEPORT", "Teleport", "☄", "When your castle lands after a teleport");

    companion object {
        fun of(key: String): DecorKind? = entries.firstOrNull { it.key == key }
    }
}

data class DecorItem(
    val key: String,
    val kind: DecorKind,
    val title: String,
    val blurb: String,
    val ownStat: String?,
    val ownPct: Int,
    val useStat: String?,
    val usePct: Int,
    val use2Stat: String?,
    val use2Pct: Int,
    val score: Int,
    val source: String,
    val isDefault: Boolean,
    val owned: Boolean,
    val permanent: Boolean,
    val untilMs: Long?,
    val shards: Int,
    val equipped: Boolean
) {
    val ownText: String? get() = if (ownStat != null && ownPct != 0) Decor.bonusText(ownStat, ownPct) else null
    val useTexts: List<String> get() = listOfNotNull(
        if (useStat != null && usePct != 0) Decor.bonusText(useStat, usePct) else null,
        if (use2Stat != null && use2Pct != 0) Decor.bonusText(use2Stat, use2Pct) else null
    )
}

/**
 * A teleport landing effect (part 202). [anim] is a one-shot sheet in decoranim (null = drawn in code); it is [scale]
 * castle widths wide, its impact point sits [impactY] down the cell, and the castle appears [impactAt] of the way in.
 */
data class LandingSpec(val anim: String?, val durationMs: Long, val impactAt: Float, val scale: Float = 2.2f, val impactY: Float = 0.66f)

/** A sheet of animation frames, [cols] per row. Ping-pong plays forward then back, so it never jumps to the start. */
data class AnimSpec(
    val cols: Int, val frames: Int, val fps: Float, val pingPong: Boolean,
    /** Part 235: a direction sheet from Sprite Forge has one row per facing (16), each row one full walk cycle. */
    val dirs: Int = 1,
) {
    val rows: Int get() = if (dirs > 1) dirs else (frames + cols - 1) / cols
    fun index(ms: Long): Int {
        if (frames <= 1) return 0
        val cycle = if (pingPong) frames * 2 - 2 else frames
        // whole-number maths: clock times are epoch milliseconds, far too big for a Float to step frame by frame
        val milliFps = kotlin.math.round(fps * 1000f).toLong()
        val i = ((ms.coerceAtLeast(0L) * milliFps / 1_000_000L) % cycle).toInt()
        return if (i < frames) i else cycle - i
    }
}

data class DecorState(
    val items: List<DecorItem> = emptyList(),
    val score: Long = 0,
    val bonus: Map<String, Int> = emptyMap(),
    val freeTesting: Boolean = false,
    val isAdmin: Boolean = false
) {
    fun of(kind: DecorKind): List<DecorItem> = items.filter { it.kind == kind }
    fun equipped(kind: DecorKind): DecorItem? = of(kind).firstOrNull { it.equipped } ?: of(kind).firstOrNull { it.isDefault }
    fun ownedCount(kind: DecorKind): Int = of(kind).count { it.owned }
}

object Decor {
    /** Stats a decoration can raise, in the order the window lists them. */
    val STATS = listOf("atk", "def", "hp", "march", "gather", "heal", "rally_cap")

    fun statName(stat: String): String = when (stat) {
        "atk" -> "Troop attack"
        "def" -> "Troop defense"
        "hp" -> "Troop HP"
        "march" -> "March speed"
        "gather" -> "Gathering speed"
        "heal" -> "Healing speed"
        "rally_cap" -> "Rally capacity"
        else -> stat
    }

    /** The realm map sprite (assets/mapsprites) for a castle skin, or null for the usual castle. */
    fun castleSprite(key: String?): String? = when (key) {
        "RISE_CITADEL" -> "skin_rise"
        "OBSIDIAN_BASTION" -> "skin_obsidian"
        "FROST_CITADEL" -> "skin_frost"
        "BULL_KEEP" -> "skin_bull"
        "HEART_KEEP" -> "skin_heart"
        "FAIRY_KEEP" -> "skin_fairy"
        "JADE_KEEP" -> "skin_jade"
        "ZOMBIE_KEEP" -> "skin_zombie"
        "OATH_KEEP" -> "skin_oath"   // part 224
        else -> null
    }

    /** The realm map sprite for wings, or null for none. */
    fun wingsSprite(key: String?): String? = when (key) {
        "EMBER_WINGS" -> "wings_ember"
        "SILVER_SERAPH" -> "wings_seraph"
        "BULL_WINGS" -> "wings_bull"
        "HEART_WINGS" -> "wings_heart"
        "FAIRY_WINGS" -> "wings_fairy"
        "JADE_WINGS" -> "wings_jade"
        "ZOMBIE_WINGS" -> "wings_zombie"
        else -> null
    }

    /** The glow ring under a skinned castle (ARGB), or null. */
    fun skinAura(key: String?): Long? = when (key) {
        "RISE_CITADEL" -> 0xFFF2C14E
        "OBSIDIAN_BASTION" -> 0xFFE0402A
        "FROST_CITADEL" -> 0xFF6FE3FF
        "BULL_KEEP" -> 0xFFFF6A1E
        "HEART_KEEP" -> 0xFFFF4D6D
        "FAIRY_KEEP" -> 0xFF5FE0C0
        "JADE_KEEP" -> 0xFF7FE8C8
        "ZOMBIE_KEEP" -> 0xFF7CFF4A
        "OATH_KEEP" -> 0xFFFFB347
        else -> null
    }

    /**
     * Part 204: the walking army a march skin shows on the realm map (decoranim, walking right in place; the map flips
     * it for armies heading left). Part 248: everything without its own art, the default Standard Host included,
     * marches as the Royal squad (hero in front, rows by the troops sent, war rhino at the back).
     */
    fun marchSprite(key: String?): String = when (key) {
        "ZOMBIE_HORDE" -> "march_zombie"
        "INFERNAL_LEGION" -> "march_infernal"
        "ROYAL_VANGUARD" -> "march_vanguard"
        "ROYAL_ARMY" -> "march_royalknight"   // part 242: the Royal Knight squad, for every lord
        else -> "march_royalknight"   // part 248: the default march for everyone (was march_standard)
    }

    /**
     * Part 227: which walking-army sheet to draw for a march heading (dx, dy) on screen (y down), and whether to mirror
     * it. A skin may add two 3/4-view clips: <sheet>_front walks toward the viewer and to the right (down-right) and
     * <sheet>_back walks away and to the left (up-left); mirrored they cover down-left and up-right. Marches running
     * mostly sideways, and skins without those clips, use the side-view sheet (walking right). [has] says which sheets exist.
     */
    fun marchFacing(side: String, dx: Float, dy: Float, has: (String) -> Boolean): Pair<String, Boolean> {
        // part 235: a skin with a 16-direction sheet uses it for every heading, never mirrored
        if (has(side + "_dirs")) return (side + "_dirs") to false
        if (kotlin.math.abs(dy) >= 0.3f * kotlin.math.abs(dx)) {
            if (dy > 0f && has(side + "_front")) return (side + "_front") to (dx < 0f)
            if (dy < 0f && has(side + "_back")) return (side + "_back") to (dx > 0f)
        }
        return side to (dx < 0f)
    }

    /** Every sheet a march skin may draw with (part 227: the side view plus any 3/4 clips). */
    fun marchSheetsOf(side: String): List<String> = listOf(side, side + "_front", side + "_back", side + "_dirs", side + "_leader_dirs")

    /**
     * Part 239: an army's sheet for each troop kind, for armies that have them (each with _dirs, _front, _back).
     * Kinds without their own art walk as the army's main unit.
     */
    val TROOP_SHEETS: Map<String, Map<MarchSquad.Troop, String>> = mapOf(
        "march_royalknight" to mapOf(
            MarchSquad.Troop.INFANTRY to "march_royalknight",
            MarchSquad.Troop.ARCHERS to "march_royalarcher",
            MarchSquad.Troop.CAVALRY to "march_royalcavalry",   // part 241: a knight on horseback
            MarchSquad.Troop.SIEGE to "march_royalcatapult",    // part 241
        ),
    )

    /** Part 241: the beast that walks behind an army's rows, for armies that have one. */
    val BEAST_SHEETS: Map<String, String> = mapOf("march_royalknight" to "march_warrhino")

    fun troopSheet(army: String, troop: MarchSquad.Troop): String = TROOP_SHEETS[army]?.get(troop) ?: army

    /** Every sheet an army may draw: its own, plus each troop kind's. */
    fun armySheetsOf(army: String): List<String> = (listOf(army) + TROOP_SHEETS[army]?.values.orEmpty() + listOfNotNull(BEAST_SHEETS[army])).distinct().flatMap { marchSheetsOf(it) }

    /** Part 235: the optional leader / banner-bearer sheet that goes with a 16-direction sheet. */
    fun marchLeaderSheet(dirsSheet: String): String = dirsSheet.removeSuffix("_dirs") + "_leader_dirs"

    /**
     * Part 235: which row of a [dirs]-direction sheet faces the screen heading (dx, dy) (y down). Sprite Forge's rows
     * start facing right and go clockwise on screen, so this is just the heading angle rounded to the nearest row.
     */
    fun marchDirIndex(dx: Float, dy: Float, dirs: Int = 16): Int {
        if (dx == 0f && dy == 0f) return 0
        val deg = Math.toDegrees(kotlin.math.atan2(dy.toDouble(), dx.toDouble()))   // clockwise from right, because y points down
        val step = 360.0 / dirs
        return (((kotlin.math.round(deg / step).toInt()) % dirs) + dirs) % dirs
    }

    /** Part 235: the walking-army sheet for a march, or the admin's preview army on their own marches. */
    fun marchSpriteFor(key: String?, mine: Boolean): String = if (mine && MarchPreview.on) MarchPreview.SHEET else marchSprite(key)

    /** Teleport landing effects (part 202): the equipped TELEPORT key, "" = the default Arcane Landing. */
    val ARCANE_LANDING = LandingSpec(anim = null, durationMs = 1600L, impactAt = 0.25f)
    val LANDINGS: Map<String, LandingSpec> = mapOf(
        "ARCANE_LANDING" to ARCANE_LANDING,
        // part 203: the meteor hits at frame 6 of 36; the crater sits 66% down the sheet, the shockwave ~2 castles wide
        "METEOR_LANDING" to LandingSpec(anim = "fx_meteor", durationMs = 3000L, impactAt = 6f / 36f, scale = 3.8f, impactY = 0.658f)
    )
    fun landing(key: String?): LandingSpec = LANDINGS[key.orEmpty()] ?: ARCANE_LANDING
    /** A castle that landed this long ago or less still plays its landing when a map first sees it. */
    const val LANDING_WINDOW_MS = 30_000L

    val MAP_SPRITES = listOf("skin_rise", "skin_obsidian", "skin_frost", "wings_ember", "wings_seraph")

    /** Animated art (assets/decoranim/<name>.webp): a grid of frames, loaded only when someone shows it. */
    val ANIMS = mapOf(
        "skin_bull" to AnimSpec(cols = 8, frames = 64, fps = 12f, pingPong = false),
        "wings_bull" to AnimSpec(cols = 6, frames = 18, fps = 12f, pingPong = true),
        "frame_bull" to AnimSpec(cols = 8, frames = 65, fps = 12f, pingPong = false),
        "bubble_bull" to AnimSpec(cols = 5, frames = 50, fps = 12f, pingPong = false),
        // part 177: Crowned Heart, 2.5 s loops
        "skin_heart" to AnimSpec(cols = 6, frames = 30, fps = 12f, pingPong = false),
        "wings_heart" to AnimSpec(cols = 6, frames = 30, fps = 12f, pingPong = false),
        "frame_heart" to AnimSpec(cols = 6, frames = 30, fps = 12f, pingPong = false),
        "bubble_heart" to AnimSpec(cols = 5, frames = 30, fps = 12f, pingPong = false),
        // part 178: Glimmerwood, 2.5 s loops
        "skin_fairy" to AnimSpec(cols = 6, frames = 30, fps = 12f, pingPong = false),
        "wings_fairy" to AnimSpec(cols = 6, frames = 30, fps = 12f, pingPong = false),
        "frame_fairy" to AnimSpec(cols = 6, frames = 30, fps = 12f, pingPong = false),
        "bubble_fairy" to AnimSpec(cols = 5, frames = 30, fps = 12f, pingPong = false),
        // part 179: Jade Sky dragon, a 3.3 s loop
        "skin_jade" to AnimSpec(cols = 8, frames = 40, fps = 12f, pingPong = false),
        // part 200: Zombie Golem, a 2.75 s loop (tools/art/black_anim.py)
        "skin_zombie" to AnimSpec(cols = 6, frames = 33, fps = 12f, pingPong = false),
        "skin_oath" to AnimSpec(cols = 6, frames = 31, fps = 9f, pingPong = false),   // part 224
        // part 204: walking armies (march skins)
        "march_standard" to AnimSpec(cols = 6, frames = 32, fps = 12f, pingPong = false),
        // part 235: Oathguard (Sprite Forge test bake): side + 3/4 clips, and all 16 directions in one sheet
        // part 236: game-ready re-bake (192 px cells, 16-frame walk)
        "march_oathguard" to AnimSpec(cols = 4, frames = 16, fps = 12f, pingPong = false),
        "march_oathguard_front" to AnimSpec(cols = 4, frames = 16, fps = 12f, pingPong = false),
        "march_oathguard_back" to AnimSpec(cols = 4, frames = 16, fps = 12f, pingPong = false),
        "march_oathguard_dirs" to AnimSpec(cols = 16, frames = 16, fps = 12f, pingPong = false, dirs = 16),
        // part 238: Royal Knight (a Tripo model, animated, armed and baked by Sprite Forge's 3D Model tab)
        "march_royalknight" to AnimSpec(cols = 8, frames = 16, fps = 12f, pingPong = false),
        "march_royalknight_front" to AnimSpec(cols = 8, frames = 16, fps = 12f, pingPong = false),
        "march_royalknight_back" to AnimSpec(cols = 8, frames = 16, fps = 12f, pingPong = false),
        "march_royalknight_dirs" to AnimSpec(cols = 16, frames = 16, fps = 12f, pingPong = false, dirs = 16),
        // part 239: the Royal Knight army's archers and spearmen (the same Tripo model with a bow, or spear and shield)
        "march_royalarcher" to AnimSpec(cols = 8, frames = 16, fps = 12f, pingPong = false),
        "march_royalarcher_front" to AnimSpec(cols = 8, frames = 16, fps = 12f, pingPong = false),
        "march_royalarcher_back" to AnimSpec(cols = 8, frames = 16, fps = 12f, pingPong = false),
        "march_royalarcher_dirs" to AnimSpec(cols = 16, frames = 16, fps = 12f, pingPong = false, dirs = 16),
        "march_royalspear" to AnimSpec(cols = 8, frames = 16, fps = 12f, pingPong = false),
        "march_royalspear_front" to AnimSpec(cols = 8, frames = 16, fps = 12f, pingPong = false),
        "march_royalspear_back" to AnimSpec(cols = 8, frames = 16, fps = 12f, pingPong = false),
        "march_royalspear_dirs" to AnimSpec(cols = 16, frames = 16, fps = 12f, pingPong = false, dirs = 16),
        "march_royalcavalry" to AnimSpec(cols = 1, frames = 1, fps = 12f, pingPong = false),   // part 241: a still
        "march_royalcavalry_front" to AnimSpec(cols = 1, frames = 1, fps = 12f, pingPong = false),   // part 241: a still
        "march_royalcavalry_back" to AnimSpec(cols = 1, frames = 1, fps = 12f, pingPong = false),   // part 241: a still
        "march_royalcavalry_dirs" to AnimSpec(cols = 1, frames = 1, fps = 12f, pingPong = false, dirs = 16),
        "march_royalcatapult" to AnimSpec(cols = 1, frames = 1, fps = 12f, pingPong = false),   // part 241: a still
        "march_royalcatapult_front" to AnimSpec(cols = 1, frames = 1, fps = 12f, pingPong = false),   // part 241: a still
        "march_royalcatapult_back" to AnimSpec(cols = 1, frames = 1, fps = 12f, pingPong = false),   // part 241: a still
        "march_royalcatapult_dirs" to AnimSpec(cols = 1, frames = 1, fps = 12f, pingPong = false, dirs = 16),
        // part 247: the war rhino walks (Sprite Forge's own four-legged moves, 16 frames)
        "march_warrhino" to AnimSpec(cols = 8, frames = 16, fps = 12f, pingPong = false),
        "march_warrhino_front" to AnimSpec(cols = 8, frames = 16, fps = 12f, pingPong = false),
        "march_warrhino_back" to AnimSpec(cols = 8, frames = 16, fps = 12f, pingPong = false),
        "march_warrhino_dirs" to AnimSpec(cols = 16, frames = 16, fps = 12f, pingPong = false, dirs = 16),
        // part 227: 3/4 views (tools/art/walk_cycle.py, KEY_T=4 HOLE_MAX=60): toward the viewer 1.4 s, away 1.9 s per stride
        "march_standard_front" to AnimSpec(cols = 8, frames = 16, fps = 11.6f, pingPong = false),
        "march_standard_back" to AnimSpec(cols = 8, frames = 16, fps = 8.3f, pingPong = false),
        "march_zombie" to AnimSpec(cols = 5, frames = 24, fps = 12f, pingPong = false),
        "march_infernal" to AnimSpec(cols = 5, frames = 23, fps = 12f, pingPong = false),
        "march_vanguard" to AnimSpec(cols = 5, frames = 24, fps = 12f, pingPong = false),
        "march_vanguard_front" to AnimSpec(cols = 8, frames = 16, fps = 14.8f, pingPong = false),   // part 227b: Gemini clips
        "march_vanguard_back" to AnimSpec(cols = 8, frames = 16, fps = 8.5f, pingPong = false),
        // part 203: Meteor Strike teleport landing (plays once)
        "fx_meteor" to AnimSpec(cols = 6, frames = 36, fps = 12f, pingPong = false),
        // part 201: the rest of the set; the wings play forward and back (one 3 s clip, so the flap never jumps)
        "wings_zombie" to AnimSpec(cols = 6, frames = 37, fps = 12f, pingPong = true),
        "frame_zombie" to AnimSpec(cols = 6, frames = 22, fps = 12f, pingPong = false),
        "bubble_zombie" to AnimSpec(cols = 5, frames = 22, fps = 12f, pingPong = false),
        "wings_jade" to AnimSpec(cols = 6, frames = 30, fps = 12f, pingPong = false),
        "frame_jade" to AnimSpec(cols = 6, frames = 30, fps = 12f, pingPong = false),
        "bubble_jade" to AnimSpec(cols = 5, frames = 30, fps = 12f, pingPong = false)
    )

    /** Animated chat frame art for a frame key, or null for the drawn rings. */
    fun frameArt(key: String?): String? = when (key) { "BULL_FRAME" -> "frame_bull"; "HEART_FRAME" -> "frame_heart"; "FAIRY_FRAME" -> "frame_fairy"; "JADE_FRAME" -> "frame_jade"; "ZOMBIE_FRAME" -> "frame_zombie"; else -> null }

    /** Animated chat bubble art for a bubble key, or null. */
    fun bubbleArt(key: String?): String? = when (key) { "BULL_BUBBLE" -> "bubble_bull"; "HEART_BUBBLE" -> "bubble_heart"; "FAIRY_BUBBLE" -> "bubble_fairy"; "JADE_BUBBLE" -> "bubble_jade"; "ZOMBIE_BUBBLE" -> "bubble_zombie"; else -> null }

    /** The Bullishness set, given out from the Admin panel (part 144). */
    val BULLISHNESS = listOf("BULL_KEEP", "BULL_WINGS", "BULL_FRAME", "BULL_BUBBLE")

    /** The Crowned Heart set, given out from the Admin panel (part 177). */
    val CROWNED_HEART = listOf("HEART_KEEP", "HEART_WINGS", "HEART_FRAME", "HEART_BUBBLE")

    /** The Glimmerwood set (keys FAIRY_*), given out from the Admin panel (part 178). */
    val FAIRY_QUEEN = listOf("FAIRY_KEEP", "FAIRY_WINGS", "FAIRY_FRAME", "FAIRY_BUBBLE")

    /** The Jade Sky set, given out from the Admin panel (parts 179-180). */
    val JADE_SKY = listOf("JADE_KEEP", "JADE_WINGS", "JADE_FRAME", "JADE_BUBBLE")
    val ZOMBIE_GOLEM = listOf("ZOMBIE_KEEP", "ZOMBIE_WINGS", "ZOMBIE_FRAME", "ZOMBIE_BUBBLE")

    /** Gift sets by name, as Decorate titles their preview. */
    val SETS = mapOf("Bullishness" to BULLISHNESS, "Crowned Heart" to CROWNED_HEART, "Glimmerwood" to FAIRY_QUEEN, "Jade Sky" to JADE_SKY, "Zombie Golem" to ZOMBIE_GOLEM)

    /** The set a piece belongs to (previewed together in Decorate), or null. */
    fun setOf(key: String?): List<String>? = SETS.values.firstOrNull { key in it }

    /** The name of the set a piece belongs to, or null. */
    fun setName(key: String?): String? = SETS.entries.firstOrNull { key in it.value }?.key

    fun bonusText(stat: String, pct: Int): String = "${statName(stat)} ${if (pct >= 0) "+" else ""}$pct%"

    // ------------------------------------------------------------ parsing
    private fun JsonElement?.str(): String = (this as? JsonPrimitive)?.takeUnless { it is JsonNull }?.contentOrNull.orEmpty()
    private fun JsonElement?.num(): Double = (this as? JsonPrimitive)?.doubleOrNull ?: 0.0
    private fun JsonElement?.bool(): Boolean = (this as? JsonPrimitive)?.booleanOrNull ?: false

    fun parse(o: JsonObject): DecorState = DecorState(
        items = (o["items"] as? JsonArray).orEmpty().mapNotNull { el ->
            val i = el as? JsonObject ?: return@mapNotNull null
            val kind = DecorKind.of(i["kind"].str()) ?: return@mapNotNull null
            DecorItem(
                key = i["key"].str(), kind = kind, title = i["title"].str(), blurb = i["blurb"].str(),
                ownStat = i["own_stat"].str().ifBlank { null }, ownPct = i["own_pct"].num().toInt(),
                useStat = i["use_stat"].str().ifBlank { null }, usePct = i["use_pct"].num().toInt(),
                use2Stat = i["use2_stat"].str().ifBlank { null }, use2Pct = i["use2_pct"].num().toInt(),
                score = i["score"].num().toInt(), source = i["source"].str(), isDefault = i["is_default"].bool(),
                owned = i["owned"].bool(), permanent = i["permanent"].bool(),
                untilMs = i["until"].str().takeIf { it.isNotBlank() }?.toEpochMs()?.takeIf { it > 0 },
                shards = i["shards"].num().toInt(), equipped = i["equipped"].bool()
            )
        },
        score = o["score"].num().toLong(),
        bonus = (o["bonus"] as? JsonObject)?.mapValues { it.value.num().toInt() }.orEmpty(),
        freeTesting = o["free_testing"].bool(),
        isAdmin = o["is_admin"].bool()
    )
}

class DecorRepository {
    private val client get() = SupabaseProvider.client

    suspend fun load(): Result<DecorState> = supabaseResult {
        Decor.parse(client.postgrest.rpc("my_decor").decodeAs<JsonObject>())
    }

    suspend fun equip(kind: DecorKind, key: String?): Result<DecorState> = supabaseResult {
        val r = Decor.parse(client.postgrest.rpc("decor_equip", buildJsonObject { put("p_kind", kind.key); put("p_key", key) }).decodeAs<JsonObject>())
        GameSignals.poke()
        r
    }
}
