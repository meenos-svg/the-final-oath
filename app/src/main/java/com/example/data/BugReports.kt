package com.example.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.ByteArrayOutputStream

/**
 * Part 233: Settings → Report a bug. The message (and an optional screenshot the player picks) goes to the
 * bug_reports table; the developer reads and answers them in the Oath Command app.
 */
object BugReports {
    const val MIN_CHARS = 5
    const val MAX_CHARS = 2000
    /** Longest side of an uploaded screenshot, and its JPEG quality. Keeps uploads well under the 3 MB limit. */
    const val SHOT_MAX_SIDE = 1600
    const val SHOT_QUALITY = 80

    /** "OnePlus CPH2747 · Android 16 (API 36)". */
    fun device(): String =
        "${android.os.Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${android.os.Build.MODEL} · Android ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})"

    /** Scale so the longest side is at most [maxSide] (never up). */
    fun scaledSize(w: Int, h: Int, maxSide: Int = SHOT_MAX_SIDE): Pair<Int, Int> {
        val longest = maxOf(w, h)
        if (longest <= maxSide || longest <= 0) return w to h
        val k = maxSide.toDouble() / longest
        return maxOf(1, (w * k).toInt()) to maxOf(1, (h * k).toInt())
    }

    /** Picked image bytes → a smaller JPEG, or null if it can't be read. */
    fun shrink(bytes: ByteArray): ByteArray? {
        val src = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
        val (w, h) = scaledSize(src.width, src.height)
        val bmp = if (w == src.width && h == src.height) src else Bitmap.createScaledBitmap(src, w, h, true)
        return ByteArrayOutputStream().use { out -> bmp.compress(Bitmap.CompressFormat.JPEG, SHOT_QUALITY, out); out.toByteArray() }
    }
}

class BugReportRepository {
    private val client get() = SupabaseProvider.client

    /** Sends a report; uploads the screenshot first (into the player's own folder). Returns the report number. */
    suspend fun submit(message: String, version: String, screen: String, shotJpeg: ByteArray?): Result<Long> = supabaseResult {
        val uid = client.auth.currentUserOrNull()?.id ?: error("Not signed in")
        val shot = shotJpeg?.let { bytes ->
            val path = "$uid/bug-${System.currentTimeMillis()}.jpg"
            client.storage.from("bug-reports").upload(path, bytes) { contentType = ContentType.Image.JPEG }
            path
        }
        val r = client.postgrest.rpc("submit_bug_report", buildJsonObject {
            put("p_message", message.trim()); put("p_version", version); put("p_device", BugReports.device()); put("p_screen", screen)
            if (shot != null) put("p_shot", shot)
        }).decodeAs<kotlinx.serialization.json.JsonElement>()
        (r as? JsonPrimitive)?.longOrNull ?: 0L
    }
}
