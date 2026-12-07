package com.example.data

import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** The four chat tabs. Rooms are private group chats. */
enum class ChatTab(val label: String) { WORLD("World"), KINGDOM("Kingdom"), DISTRICT("District"), COALITION("Coalition"), ALLIANCE("Alliance"), ROOMS("Rooms") }

@Serializable
data class ChatMessageRow(
    val id: String = "",
    val channel: String = "WORLD",
    @SerialName("realm_id") val realmId: String? = null,
    @SerialName("room_id") val roomId: String? = null,
    @SerialName("sender_id") val senderId: String? = null,
    @SerialName("sender_name") val senderName: String = "",
    @SerialName("sender_tag") val senderTag: String? = null,
    @SerialName("sender_avatar") val senderAvatar: String? = null,
    @SerialName("sender_vip") val senderVip: Int = 0,
    @SerialName("sender_frame") val senderFrame: String? = null,
    @SerialName("sender_bubble") val senderBubble: String? = null,
    val kind: String = "CHAT",
    val body: String = "",
    @SerialName("created_at") val createdAt: String? = null,
    /** A shared card (part 152): battle report, scout report or map spot. */
    val payload: kotlinx.serialization.json.JsonObject? = null
)

/** One line in any chat tab (alliance messages are converted to this too). */
data class ChatLine(
    val id: String,
    val senderId: String?,
    val name: String,
    val tag: String?,
    val avatar: String,
    val vip: Int,
    val body: String,
    val system: Boolean,
    val atMs: Long,
    /** The avatar frame the sender had on when they wrote it (part 142), or null. */
    val frame: String? = null,
    /** The chat bubble decoration the sender had on (part 143), e.g. ADMIN_CROWN, or null. */
    val bubble: String? = null,
    /** An admin announcement (part 143): highlighted, and pinned at the top while it's fresh. */
    val announce: Boolean = false,
    /** A shared report or map spot (part 152), shown as a card. */
    val card: ChatCard? = null
)

/**
 * A card shared into chat (part 152), built by the server from the real report: kind REPORT (battle), SCOUT or COORD.
 * Everything to draw it is in the card, so a chat full of cards needs no extra reads; [ref] opens the full report.
 */
data class ChatCard(
    val kind: String,
    val ref: String? = null,
    val note: String = "",
    val x: Long? = null,
    val y: Long? = null,
    val label: String = "",
    val type: String = "",
    val win: Boolean = false,
    val att: String = "",
    val attTag: String? = null,
    val def: String = "",
    val defTag: String? = null,
    val attLost: Long = 0,
    val defLost: Long = 0,
    val loot: Long = 0,
    val target: String = "",
    val targetTag: String? = null,
    val power: Long = 0,
    val keep: Int = 0,
    val intel: Int = 1
) {
    companion object {
        private fun kotlinx.serialization.json.JsonElement?.s(): String? =
            (this as? kotlinx.serialization.json.JsonPrimitive)?.takeUnless { it is kotlinx.serialization.json.JsonNull }?.content
        private fun kotlinx.serialization.json.JsonElement?.l(): Long? = s()?.toDoubleOrNull()?.toLong()

        fun parse(o: kotlinx.serialization.json.JsonObject?): ChatCard? {
            o ?: return null
            val kind = o["kind"].s() ?: return null
            if (kind !in setOf("REPORT", "SCOUT", "COORD", "RALLY")) return null
            return ChatCard(
                kind = kind, ref = o["ref"].s(), note = o["note"].s().orEmpty(),
                x = o["x"].l(), y = o["y"].l(), label = o["label"].s().orEmpty(), type = o["type"].s().orEmpty(),
                win = o["win"].s() == "true", att = o["att"].s().orEmpty(), attTag = o["att_tag"].s(),
                def = o["def"].s().orEmpty(), defTag = o["def_tag"].s(), attLost = o["att_lost"].l() ?: 0,
                defLost = o["def_lost"].l() ?: 0, loot = o["loot"].l() ?: 0, target = o["target"].s().orEmpty(),
                targetTag = o["target_tag"].s(), power = o["power"].l() ?: 0, keep = (o["keep"].l() ?: 0).toInt(),
                intel = (o["intel"].l() ?: 1).toInt()
            )
        }

        fun parse(json: String?): ChatCard? = json?.takeIf { it.isNotBlank() }?.let {
            runCatching { parse(kotlinx.serialization.json.Json.parseToJsonElement(it) as? kotlinx.serialization.json.JsonObject) }.getOrNull()
        }
    }
}

fun ChatMessageRow.toLine() = ChatLine(id, senderId, senderName, senderTag, senderAvatar ?: "crest:1", senderVip, body, kind == "SYSTEM", createdAt.toEpochMs(), senderFrame,
    bubble = senderBubble, announce = kind == "ANNOUNCE", card = ChatCard.parse(payload))

@Serializable
data class ChatPerson(
    val id: String = "",
    val username: String = "",
    val avatar: String? = null,
    /** Decorate frame and alliance tag (part 151; private chat rows in Mail). */
    val frame: String? = null,
    val tag: String? = null,
    val power: Long = 0,
    @SerialName("last_seen_at") val lastSeenAt: String? = null
)

/** A tappable realm spot inside a chat line, e.g. "X:142 Y:88" or "(142, 88)" (part 151). */
data class CoordMention(val start: Int, val end: Int, val x: Long, val y: Long)

object ChatCoords {
    private val PATTERNS = listOf(
        Regex("""\bX\s*[:=]?\s*(\d{1,3})\s*,?\s*Y\s*[:=]?\s*(\d{1,3})\b""", RegexOption.IGNORE_CASE),
        Regex("""\(\s*(\d{1,3})\s*,\s*(\d{1,3})\s*\)"""),
        Regex("""\[\s*(\d{1,3})\s*,\s*(\d{1,3})\s*\]"""),
        Regex("""(?<![\d:])(\d{1,3}):(\d{1,3})(?![\d:])""")
    )

    /** Coordinates written in [text], in order, never overlapping. */
    /** Only spots on the realm (0..899) count; other numbers stay plain text. */
    fun find(text: String, max: Long = REALM_SQUARES - 1): List<CoordMention> {
        val out = ArrayList<CoordMention>()
        PATTERNS.forEach { re ->
            re.findAll(text).forEach { m ->
                val x = m.groupValues[1].toLong(); val y = m.groupValues[2].toLong()
                if (x <= max && y <= max && out.none { it.start < m.range.last + 1 && m.range.first < it.end })
                    out += CoordMention(m.range.first, m.range.last + 1, x, y)
            }
        }
        return out.sortedBy { it.start }
    }

    /** "X:142 Y:88": what the 📍 button puts in the box. */
    fun format(x: Long, y: Long) = "X:$x Y:$y"
}

/**
 * Part 196: report positions as map squares (the X/Y the map, chat and castles use). Scout reports keep server units
 * (14 per square); battle reports keep tiles (6 per square).
 */
object ReportCoords {
    fun fromUnits(u: Long): Long = (u / SERVER_MAP_SCALE).coerceIn(0L, REALM_SQUARES - 1)
    fun fromTiles(t: Long): Long = (t / TILES_PER_SQUARE_L).coerceIn(0L, REALM_SQUARES - 1)
    private const val TILES_PER_SQUARE_L = 6L
}

/** Map jump requests from outside the map (chat coordinate chips, part 151). The map takes and clears them. */
object MapJump {
    val request = kotlinx.coroutines.flow.MutableStateFlow<Pair<Long, Long>?>(null)
    /** Part 196: asks the app to switch to the realm map (and close what's over it); counts up on each ask. */
    val openMap = kotlinx.coroutines.flow.MutableStateFlow(0)
    /** Show this spot on the realm map from anywhere (report coordinates, part 196). */
    fun go(x: Long, y: Long) { request.value = x to y; openMap.value += 1 }
}

@Serializable
data class ChatRoom(
    val id: String = "",
    val name: String = "",
    @SerialName("owner_id") val ownerId: String? = null,
    /** A private chat between two lords (part 147): named after the other lord, no one else can join. */
    val direct: Boolean = false,
    val members: List<ChatPerson> = emptyList(),
    @SerialName("last_body") val lastBody: String? = null,
    @SerialName("last_at") val lastAt: String? = null,
    val unread: Int = 0
)

@Serializable
data class ChatSocial(
    val friends: List<ChatPerson> = emptyList(),
    val incoming: List<ChatPerson> = emptyList(),
    val outgoing: List<ChatPerson> = emptyList(),
    val blocked: List<ChatPerson> = emptyList()
)

object ChatRules {
    const val MAX_BODY = 300
    const val MAX_ROOM = 30

    /** Names typed as "Ann, Bo,  Cy" → [Ann, Bo, Cy] (no blanks, no repeats, case-insensitive). */
    fun parseNames(text: String): List<String> =
        text.split(',', '\n').map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }

    /** Lines without anything from lords you've blocked. */
    fun visible(lines: List<ChatLine>, blocked: Set<String>): List<ChatLine> =
        if (blocked.isEmpty()) lines else lines.filter { it.senderId == null || it.senderId !in blocked }
}

class ChatRepository {
    private val client get() = SupabaseProvider.client

    /** Newest 80 lines of a channel, oldest first. */
    suspend fun messages(tab: ChatTab, realmId: String, roomId: String?): Result<List<ChatLine>> = supabaseResult {
        client.from("chat_messages").select {
            filter {
                when (tab) {
                    ChatTab.WORLD -> eq("channel", "WORLD")
                    ChatTab.KINGDOM -> { eq("channel", "REALM"); eq("realm_id", realmId) }
                    ChatTab.DISTRICT -> { eq("channel", "DISTRICT"); eq("realm_id", realmId) }   // part 171: the server shows only your district
                    ChatTab.COALITION -> eq("channel", "COALITION")   // part 173: the server shows only your own realm's lords
                    else -> { eq("channel", "ROOM"); eq("room_id", roomId ?: "") }
                }
            }
            order("created_at", Order.DESCENDING)
            limit(80)
        }.decodeList<ChatMessageRow>().reversed().map { it.toLine() }
    }

    suspend fun send(tab: ChatTab, body: String, roomId: String?): Result<Unit> = supabaseResult {
        client.postgrest.rpc("send_chat", buildJsonObject {
            put("p_channel", when (tab) { ChatTab.WORLD -> "WORLD"; ChatTab.KINGDOM -> "REALM"; ChatTab.DISTRICT -> "DISTRICT"; ChatTab.COALITION -> "COALITION"; else -> "ROOM" })
            put("p_body", body.trim())
            if (roomId != null) put("p_room", roomId)
        }); Unit
    }

    suspend fun rooms(): Result<List<ChatRoom>> = supabaseResult { client.postgrest.rpc("my_chat_rooms").decodeAs<List<ChatRoom>>() }

    suspend fun createRoom(name: String, members: List<String>): Result<String> = supabaseResult {
        client.postgrest.rpc("create_chat_room", buildJsonObject {
            put("p_name", name.trim())
            put("p_members", buildJsonArray { members.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } })
        }).decodeAs<String>()
    }

    /** Opens (or reopens) the private chat with another lord; returns its room id (part 147). */
    suspend fun openDirect(otherId: String, subject: String?): Result<String> = supabaseResult {
        client.postgrest.rpc("open_direct_chat", buildJsonObject { put("p_other", otherId); put("p_subject", subject) }).decodeAs<String>()
    }

    /** Opens a private chat with a lord by name (Mail → New private chat, part 151). */
    suspend fun openDirectByName(name: String): Result<String> = supabaseResult {
        client.postgrest.rpc("open_direct_chat_by_name", buildJsonObject { put("p_name", name.trim()) }).decodeAs<String>()
    }

    /** Shares a report or a map spot to a chat (part 152); returns the server's confirmation. */
    suspend fun share(target: String, kind: String, ref: String?, x: Long?, y: Long?, label: String?, note: String?, roomId: String? = null): Result<String> =
        supabaseResult {
            client.postgrest.rpc("share_to_chat", buildJsonObject {
                put("p_target", target); put("p_kind", kind); put("p_ref", ref)
                put("p_x", x?.toInt()); put("p_y", y?.toInt()); put("p_label", label); put("p_note", note); put("p_room", roomId)
            }).decodeAs<String>()
        }

    /** A shared report's full row (read-only, part 152). */
    suspend fun sharedReport(kind: String, ref: String): Result<kotlinx.serialization.json.JsonObject> = supabaseResult {
        client.postgrest.rpc("shared_report", buildJsonObject { put("p_kind", kind); put("p_ref", ref) }).decodeAs<kotlinx.serialization.json.JsonObject>()
    }

    suspend fun addMembers(roomId: String, members: List<String>): Result<Int> = supabaseResult {
        client.postgrest.rpc("add_chat_members", buildJsonObject {
            put("p_room", roomId)
            put("p_members", buildJsonArray { members.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } })
        }).decodeAs<Int>()
    }

    suspend fun leaveRoom(roomId: String): Result<Unit> = supabaseResult {
        client.postgrest.rpc("leave_chat_room", buildJsonObject { put("p_room", roomId) }); Unit
    }

    suspend fun readRoom(roomId: String): Result<Unit> = supabaseResult {
        client.postgrest.rpc("read_chat_room", buildJsonObject { put("p_room", roomId) }); Unit
    }

    suspend fun social(): Result<ChatSocial> = supabaseResult { client.postgrest.rpc("my_social").decodeAs<ChatSocial>() }

    suspend fun friendRequest(name: String): Result<String> = supabaseResult {
        client.postgrest.rpc("friend_request", buildJsonObject { put("p_name", name.trim()) }).decodeAs<String>()
    }

    suspend fun respondFriend(fromId: String, accept: Boolean): Result<Unit> = supabaseResult {
        client.postgrest.rpc("respond_friend", buildJsonObject { put("p_from", fromId); put("p_accept", accept) }); Unit
    }

    suspend fun removeFriend(otherId: String): Result<Unit> = supabaseResult {
        client.postgrest.rpc("remove_friend", buildJsonObject { put("p_other", otherId) }); Unit
    }

    suspend fun block(name: String): Result<String> = supabaseResult {
        client.postgrest.rpc("block_user", buildJsonObject { put("p_name", name.trim()) }).decodeAs<String>()
    }

    suspend fun unblock(otherId: String): Result<Unit> = supabaseResult {
        client.postgrest.rpc("unblock_user", buildJsonObject { put("p_other", otherId) }); Unit
    }
}
