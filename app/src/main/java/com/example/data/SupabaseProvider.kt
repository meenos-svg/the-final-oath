@file:OptIn(io.github.jan.supabase.annotations.SupabaseInternal::class)

package com.example.data

import com.example.BuildConfig
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.storage.Storage
import io.github.jan.supabase.serializer.KotlinXSerializer
import io.ktor.client.plugins.HttpRequestRetry
import java.net.ConnectException
import java.net.UnknownHostException
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json

/** Single shared Supabase connection for the whole app. */
object SupabaseProvider {
    val client: SupabaseClient by lazy {
        createSupabaseClient(
            supabaseUrl = BuildConfig.SUPABASE_URL,
            supabaseKey = BuildConfig.SUPABASE_ANON_KEY
        ) {
            defaultSerializer = KotlinXSerializer(
                Json {
                    ignoreUnknownKeys = true
                    coerceInputValues = true
                }
            )
            // part 104: a request that never left the phone (address lookup failed, connection refused: common right after
            // the app returns from the background or the phone switches network) is retried quietly. Nothing that reached
            // the server is ever resent, so a purchase or an attack can't happen twice.
            httpConfig {
                install(HttpRequestRetry) {
                    maxRetries = 3
                    retryIf { _, _ -> false }
                    retryOnExceptionIf { _, cause -> cause is UnknownHostException || cause is ConnectException }
                    exponentialDelay(base = 2.0, maxDelayMs = 4_000L)
                }
            }
            install(Auth)
            install(Postgrest)
            install(Storage)
        }
    }

    /**
     * True while someone is signed in. Background loops check this first: after a session ends the view model and the
     * repositories outlive the game screen, and without it they kept calling the server as a guest every second
     * (thousands of "permission denied" errors an hour).
     */
    fun signedIn(): Boolean = runCatching { client.auth.currentSessionOrNull() != null }.getOrDefault(false)
}

/**
 * Runs a Supabase call and turns server errors (e.g. "Insufficient resources")
 * into a clean message the UI can show in the snackbar.
 */
suspend fun <T> supabaseResult(block: suspend () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: RestException) {
        Result.failure(IllegalStateException(e.error, e))
    } catch (e: Exception) {
        Result.failure(IllegalStateException(e.message ?: "Network error. Check your connection.", e))
    }
