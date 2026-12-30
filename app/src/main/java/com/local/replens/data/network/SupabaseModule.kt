package com.local.replens.data.network

import android.content.Context
import com.local.replens.BuildConfig
import com.local.replens.data.local.EncryptedSessionManager
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.serializer.KotlinXSerializer
import io.github.jan.supabase.storage.Storage
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json

object SupabaseModule {

    val supabaseUrl: String = BuildConfig.SUPABASE_URL.trim().trimEnd('/')
    val supabaseKey: String = BuildConfig.SUPABASE_PUBLISHABLE_KEY.trim()

    val isConfigured: Boolean =
        supabaseUrl.startsWith("http") &&
            !supabaseUrl.contains("YOUR_PROJECT", ignoreCase = true) &&
            supabaseKey.length > 15 &&
            !supabaseKey.contains("YOUR_", ignoreCase = true)

    @OptIn(ExperimentalSerializationApi::class)
    val appJson: Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
        explicitNulls = false
        isLenient = true
    }

    val httpClient: HttpClient by lazy {
        HttpClient(OkHttp) {
            install(ContentNegotiation) {
                json(appJson)
            }
            install(HttpTimeout) {
                requestTimeoutMillis = 65_000
                connectTimeoutMillis = 20_000
                socketTimeoutMillis = 65_000
            }
        }
    }

    @Volatile
    private var instance: SupabaseClient? = null

    fun init(context: Context): SupabaseClient {
        return instance ?: synchronized(this) {
            instance ?: buildClient(context.applicationContext).also { instance = it }
        }
    }

    val client: SupabaseClient
        get() = checkNotNull(instance) { "SupabaseModule.init(context) must be called in Application.onCreate" }

    private fun buildClient(appContext: Context): SupabaseClient {
        val effectiveUrl = if (isConfigured) supabaseUrl else "https://placeholder.supabase.co"
        val effectiveKey = if (isConfigured) supabaseKey else "sb_publishable_placeholder_key_000000"

        return createSupabaseClient(
            supabaseUrl = effectiveUrl,
            supabaseKey = effectiveKey,
        ) {
            defaultSerializer = KotlinXSerializer(appJson)
            httpEngine = OkHttp.create()

            install(Postgrest)
            install(Auth) {
                sessionManager = EncryptedSessionManager(appContext)
                alwaysAutoRefresh = true
                autoLoadFromStorage = true
            }
            install(Storage)
        }
    }

    /** Translates common Supabase, Auth, PostgREST and network errors into Polish. */
    fun describeError(error: Throwable?): String {
        val raw = error?.message ?: "Wystąpił nieznany błąd."
        val patterns = listOf(
            Regex("invalid login credentials", RegexOption.IGNORE_CASE) to
                "Nieprawidłowy e-mail lub hasło.",
            Regex("email not confirmed", RegexOption.IGNORE_CASE) to
                "Potwierdź adres e-mail (sprawdź skrzynkę) i zaloguj się ponownie.",
            Regex("user already registered", RegexOption.IGNORE_CASE) to
                "Konto z tym adresem już istnieje — zaloguj się.",
            Regex("password should be at least", RegexOption.IGNORE_CASE) to
                "Hasło musi mieć co najmniej 6 znaków.",
            Regex("unable to validate email|invalid email", RegexOption.IGNORE_CASE) to
                "Podaj poprawny adres e-mail.",
            Regex("unable to resolve host|failed to connect|network|timeout|unreachable", RegexOption.IGNORE_CASE) to
                "Brak połączenia z internetem lub serwerem Supabase.",
            Regex("rate limit|too many requests", RegexOption.IGNORE_CASE) to
                "Zbyt wiele prób. Odczekaj chwilę i spróbuj ponownie.",
            Regex("duplicate key value", RegexOption.IGNORE_CASE) to
                "Taki wpis już istnieje.",
            Regex("violates foreign key constraint", RegexOption.IGNORE_CASE) to
                "Ten element jest używany w historii treningów i nie może zostać usunięty.",
        )
        for ((regex, pl) in patterns) {
            if (regex.containsMatchIn(raw)) return pl
        }
        return raw.lineSequence().firstOrNull()?.take(240)?.ifBlank { null }
            ?: "Wystąpił nieznany błąd."
    }
}
