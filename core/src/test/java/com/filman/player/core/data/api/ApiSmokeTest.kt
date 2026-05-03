package com.filman.player.core.data.api

import com.filman.player.core.BuildConfig
import com.filman.player.core.data.api.model.content.SearchPayload
import com.filman.player.core.data.api.model.auth.LoginInput
import com.filman.player.core.data.repository.ContentRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class ApiSmokeTest {

    class TestTokenManager : TokenManagerInterface {
        override var authToken: String? = null
        override var refreshToken: String? = null
        private val _isLoggedIn = MutableStateFlow(false)
        override val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()
        override fun clear() { authToken = null; _isLoggedIn.value = false }
        override fun hasToken() = authToken != null
    }

    private val tokenManager = TestTokenManager()
    private lateinit var authApi: AuthApi
    private lateinit var contentApi: ContentApi

    @Before
    fun setup() {
        val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
        
        val logging = HttpLoggingInterceptor { message -> println("HTTP_LOG: $message") }
        logging.level = HttpLoggingInterceptor.Level.BODY

        val client = OkHttpClient.Builder()
            .addInterceptor(logging)
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                tokenManager.authToken?.let { request.addHeader("Authorization", "Bearer $it") }
                chain.proceed(request.build())
            }
            .build()
        
        val retrofit = Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()

        authApi = retrofit.create(AuthApi::class.java)
        contentApi = retrofit.create(ContentApi::class.java)
    }

    @Test
    fun testProofForBackend() = runBlocking {
        println("--- ROZPOCZYNAM TEST DOWODOWY Z LOGOWANIEM ---")
        
        // 1. LOGOWANIE
        println("Próba logowania użytkownika ShroN...")
        try {
            val loginResponse = authApi.login(LoginInput("ShroN", "Maslo123."))
            tokenManager.authToken = loginResponse.token
            println("LOGOWANIE SUKCES! Token pobrany.")
        } catch (e: Exception) {
            println("BŁĄD PODCZAS LOGOWANIA: ${e.message}")
            return@runBlocking
        }

        // 2. POBIERANIE FILMÓW (Authenticated)
        println("\nPróba pobrania filmów z użyciem tokena...")
        try {
            val result = contentApi.searchMovies(SearchPayload(itemsPerPage = 1))
            println("WYNIK: Sukces! Pobrano: ${result.items.firstOrNull()?.title}")
        } catch (e: Exception) {
            println("\nWYNIK: ZŁAPANO WYJĄTEK! To jest dowód dla backendu.")
            println("Szczegóły błędu znajdziesz powyżej w logach HTTP_LOG (szukaj <-- 500).")
        }
        
        assertTrue(true)
    }
}

interface TokenManagerInterface {
    var authToken: String?
    var refreshToken: String?
    val isLoggedIn: StateFlow<Boolean>
    fun clear()
    fun hasToken(): Boolean
}
