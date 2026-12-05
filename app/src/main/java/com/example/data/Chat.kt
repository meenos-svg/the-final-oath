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
enum class ChatTab(val label: String) { WORLD("World"), KINGDOM("Kingdom"), ALLIANCE("Alliance"), ROOMS("Rooms") }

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
    @SerialName("created_at") val createdAt: String? = null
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
    val announce: Boolean = false
)

fun ChatMessageRow.toLine() = ChatLine(id, senderId, senderName, senderTag, senderAvatar ?: "crest:1", senderVip, body, kind == "SYSTEM", createdAt.toEpochMs(), senderFrame,
    bubble = senderBubble, announce = kind == "ANNOUNCE")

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
        Regex("""\(\s*(\d{1,3})\s*,\s*(\d{1,3})\s*\)""")
    )

    /** Coordinates written in [text], in order, never overlapping. */
    fun find(text: String, max: Long = 999): List<CoordMention> {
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

/** Map jump requests from outside the map (chat coordinate chips, part 151). The map takes and clears them. */
object MapJump {
    val request = kotlinx.coroutines.flow.MutableStateFlow<Pair<Long, Long>?>(null)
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
                    else -> { eq("channel", "ROOM"); eq("room_id", roomId ?: "") }
                }
            }
            order("created_at", Order.DESCENDING)
            limit(80)
        }.decodeList<ChatMessageRow>().reversed().map { it.toLine() }
    }

    suspend fun send(tab: ChatTab, body: String, roomId: String?): Result<Unit> = supabaseResult {
        client.postgrest.rpc("send_chat", buildJsonObject {
            put("p_channel", when (tab) { ChatTab.WORLD -> "WORLD"; ChatTab.KINGDOM -> "REALM"; else -> "ROOM" })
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
