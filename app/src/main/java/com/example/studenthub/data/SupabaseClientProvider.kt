package com.example.studenthub.data

import com.example.studenthub.BuildConfig
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.CodeVerifierCache
import io.github.jan.supabase.auth.FlowType
import io.github.jan.supabase.auth.MemorySessionManager
import io.github.jan.supabase.auth.SettingsCodeVerifierCache
import io.github.jan.supabase.functions.Functions
import io.github.jan.supabase.postgrest.Postgrest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException

object SupabaseClientProvider {
    const val AUTH_DEEP_LINK_SCHEME = "com.example.studenthub"
    const val AUTH_DEEP_LINK_HOST = "auth-callback"
    const val PASSWORD_RESET_REDIRECT_URL =
        "com.example.studenthub://auth-callback/password-reset"

    private val recoveryCodeVerifierCache by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        RecoveryCodeVerifierCache()
    }

    suspend fun beginPasswordResetRequest() {
        recoveryCodeVerifierCache.beginRequest()
    }

    suspend fun awaitPasswordResetVerifierSaved() {
        recoveryCodeVerifierCache.awaitSaved()
    }

    val client by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        require(BuildConfig.SUPABASE_URL.startsWith("https://") &&
            BuildConfig.SUPABASE_PUBLISHABLE_KEY.startsWith("sb_publishable_")) {
            "Configure SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY in Gradle properties or environment variables."
        }
        createSupabaseClient(
            supabaseUrl = BuildConfig.SUPABASE_URL,
            supabaseKey = BuildConfig.SUPABASE_PUBLISHABLE_KEY
        ) {
            install(Auth) {
                alwaysAutoRefresh = true
                autoLoadFromStorage = true
            }
            install(Postgrest)
            install(Functions)
        }
    }

    val recoveryClient by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        require(BuildConfig.SUPABASE_URL.startsWith("https://") &&
            BuildConfig.SUPABASE_PUBLISHABLE_KEY.startsWith("sb_publishable_")) {
            "Configure SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY in Gradle properties or environment variables."
        }
        createSupabaseClient(
            supabaseUrl = BuildConfig.SUPABASE_URL,
            supabaseKey = BuildConfig.SUPABASE_PUBLISHABLE_KEY
        ) {
            install(Auth) {
                flowType = FlowType.PKCE
                scheme = AUTH_DEEP_LINK_SCHEME
                host = AUTH_DEEP_LINK_HOST
                autoLoadFromStorage = false
                autoSaveToStorage = false
                sessionManager = MemorySessionManager()
                codeVerifierCache = recoveryCodeVerifierCache
            }
        }
    }
}

private class RecoveryCodeVerifierCache : CodeVerifierCache {
    private val persistentCache = SettingsCodeVerifierCache(
        key = "studenthub-password-recovery-${BuildConfig.SUPABASE_URL}"
    )

    @Volatile
    private var saveCompleted = CompletableDeferred<Unit>()

    suspend fun beginRequest() {
        saveCompleted = CompletableDeferred()
        persistentCache.deleteCodeVerifier()
    }

    suspend fun awaitSaved() {
        saveCompleted.await()
    }

    override suspend fun saveCodeVerifier(codeVerifier: String) {
        try {
            persistentCache.saveCodeVerifier(codeVerifier)
            saveCompleted.complete(Unit)
        } catch (cancellation: CancellationException) {
            saveCompleted.cancel(cancellation)
            throw cancellation
        } catch (error: Exception) {
            saveCompleted.completeExceptionally(error)
        }
    }

    override suspend fun loadCodeVerifier(): String? =
        persistentCache.loadCodeVerifier()

    override suspend fun deleteCodeVerifier() {
        persistentCache.deleteCodeVerifier()
    }
}
