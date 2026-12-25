package com.mdiwebma.booklife.sync

import com.mdiwebma.booklife.config.BookLifeBuildConfig
import com.mdiwebma.booklife.config.BookLifeOAuthConfig
import com.mdiwebma.booklife.data.BookLifePaths
import com.mdiwebma.gsync.model.SyncAuthException
import com.mdiwebma.gsync.storage.AccessTokenProvider
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.awt.Desktop
import java.io.File
import java.io.IOException
import java.net.InetSocketAddress
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@Serializable
data class OAuthTokenState(
    val accessToken: String,
    val refreshToken: String = "",
    val expiresAtMs: Long = 0L,
    val accountEmail: String = "",
)

/**
 * macOS / Windows 데스크톱용 Google Drive Loopback OAuth 2.0 (PKCE + state) 인증기.
 * Android BookLine과 동일한 `drive.appdata` 스코프를 사용해 같은 appDataFolder에 접근한다.
 */
class DesktopGoogleDriveAuth(
    private val httpClient: OkHttpClient,
    private val dataDir: File = BookLifePaths.defaultDataDir(),
    private val clientId: String = BookLifeOAuthConfig.GOOGLE_CLIENT_ID,
    private val clientSecret: String = BookLifeOAuthConfig.GOOGLE_CLIENT_SECRET,
    private val useSystemKeychain: Boolean = true,
) : AccessTokenProvider {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val tokenLock = Any()
    private val refreshMutex = Mutex()
    private val signInLock = Any()
    private var activeSignInServer: HttpServer? = null
    private var activeSignInDeferred: CompletableDeferred<String>? = null

    @Volatile
    private var cachedToken: OAuthTokenState? = loadTokenFromStore()

    @Volatile
    private var lastRefreshedAtMs: Long = 0L

    fun isConfigured(): Boolean = clientId.isNotBlank() && clientSecret.isNotBlank()

    fun isSignedIn(): Boolean {
        val t = cachedToken ?: return false
        return t.refreshToken.isNotBlank() || (t.accessToken.isNotBlank() && t.expiresAtMs > System.currentTimeMillis())
    }

    fun currentAccountEmail(): String = cachedToken?.accountEmail.orEmpty()

    /**
     * 테스트/마이그레이션용으로 저장소 토큰 상태를 메모리와 파일에 반영한다.
     */
    internal fun setTokenForTest(state: OAuthTokenState) {
        synchronized(tokenLock) {
            cachedToken = state
            lastRefreshedAtMs = 0L
        }
    }

    /**
     * 기존 로그인 세션에 이메일이 비어 있는 경우(일시 실패/구버전 저장본) 원격에서 다시 조회해
     * 계정 불일치 검증(verifySyncedAccountOrThrow)이 빈 문자열로 우회되지 않도록 보완한다.
     */
    suspend fun ensureAccountEmail(): String = withContext(Dispatchers.IO) {
        val existing = cachedToken?.accountEmail?.trim().orEmpty()
        if (existing.isNotEmpty()) return@withContext existing
        val accessToken = getAccessToken(forceRefresh = false)
        val fetched = fetchUserEmailWithFallback(accessToken)
        if (fetched.isBlank()) {
            throw IOException(
                tr(
                    "Google 계정 이메일을 확인할 수 없습니다. 네트워크 상태를 확인해 주세요.",
                    "Failed to verify Google account email. Please check your network connection.",
                ),
            )
        }
        synchronized(tokenLock) {
            cachedToken?.let { cur ->
                val updated = cur.copy(accountEmail = fetched)
                cachedToken = updated
                saveTokenToStore(updated)
            }
        }
        fetched
    }

    fun signOut() {
        cancelPendingSignIn()
        synchronized(tokenLock) {
            cachedToken = null
            lastRefreshedAtMs = 0L
            deleteTokenFromStore()
        }
    }

    /** 대기 중인 브라우저 OAuth 콜백 서버를 즉시 닫아 재시도 및 앱 종료가 막히지 않게 한다. */
    fun cancelPendingSignIn() {
        val server: HttpServer?
        val deferred: CompletableDeferred<String>?
        synchronized(signInLock) {
            server = activeSignInServer
            deferred = activeSignInDeferred
            activeSignInServer = null
            activeSignInDeferred = null
        }
        deferred?.cancel()
        runCatching { server?.stop(0) }
    }

    private fun tr(ko: String, en: String): String =
        if (Locale.getDefault().language == "ko") ko else en

    /**
     * 시스템 브라우저를 열어 Google 로그인/권한 동의를 수행하고 토큰을 저장한다.
     */
    suspend fun signInInteractive(
        timeoutMs: Long = 180_000L,
        loginHint: String? = null,
    ): OAuthTokenState = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            throw IOException(
                tr(
                    "Google OAuth Client ID/Secret이 설정되지 않았습니다. local.properties를 확인해 주세요.",
                    "Google OAuth Client ID/Secret is not configured. Please check local.properties.",
                ),
            )
        }

        cancelPendingSignIn()
        val codeVerifier = randomUrlSafe(64)
        val codeChallenge = sha256Base64Url(codeVerifier)
        val state = randomUrlSafe(24)
        val codeDeferred = CompletableDeferred<String>()

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val port = server.address.port
        val redirectUri = "http://127.0.0.1:$port/callback"
        val executor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "desktop-oauth-callback").apply { isDaemon = true }
        }
        server.executor = executor
        synchronized(signInLock) {
            activeSignInServer = server
            activeSignInDeferred = codeDeferred
        }

        server.createContext("/callback") { exchange ->
            val query = parseQuery(exchange.requestURI.rawQuery.orEmpty())
            val error = query["error"]
            val returnedState = query["state"]
            val code = query["code"]

            val (statusCode, html) = when {
                error != null -> {
                    codeDeferred.completeExceptionally(
                        IOException(tr("Google 로그인 실패: $error", "Google sign-in failed: $error")),
                    )
                    400 to "<html><body><h3>${
                        tr("로그인에 실패했습니다 ($error)", "Sign-in failed ($error)")
                    }</h3><p>${
                        tr("이 창을 닫아 주세요.", "Please close this window.")
                    }</p></body></html>"
                }
                returnedState != state -> {
                    codeDeferred.completeExceptionally(
                        IOException(tr("OAuth state 불일치", "OAuth state mismatch")),
                    )
                    400 to "<html><body><h3>${
                        tr("보안 검증에 실패했습니다.", "Security verification failed.")
                    }</h3><p>${
                        tr("다시 시도해 주세요.", "Please try again.")
                    }</p></body></html>"
                }
                code.isNullOrBlank() -> {
                    codeDeferred.completeExceptionally(
                        IOException(tr("인증 코드가 비어 있습니다.", "Authorization code is empty.")),
                    )
                    400 to "<html><body><h3>${
                        tr("인증 코드를 받지 못했습니다.", "Did not receive authorization code.")
                    }</h3></body></html>"
                }
                else -> {
                    codeDeferred.complete(code)
                    200 to "<html><body style='font-family:sans-serif;text-align:center;padding:48px'><h2>${
                        tr("${BookLifeBuildConfig.APP_NAME} 로그인 완료", "${BookLifeBuildConfig.APP_NAME} Sign-in Complete")
                    }</h2><p>${
                        tr("이 브라우저 창을 닫고 앱으로 돌아가 주세요.", "Please close this browser window and return to the app.")
                    }</p></body></html>"
                }
            }
            val bytes = html.toByteArray(StandardCharsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "text/html; charset=utf-8")
            exchange.sendResponseHeaders(statusCode, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }

        server.start()
        try {
            val scope = "https://www.googleapis.com/auth/drive.appdata email"
            val authUrl = buildString {
                append("https://accounts.google.com/o/oauth2/v2/auth")
                append("?client_id=").append(urlEncode(clientId))
                append("&redirect_uri=").append(urlEncode(redirectUri))
                append("&response_type=code")
                append("&scope=").append(urlEncode(scope))
                append("&access_type=offline")
                append("&prompt=consent")
                append("&state=").append(urlEncode(state))
                append("&code_challenge=").append(urlEncode(codeChallenge))
                append("&code_challenge_method=S256")
                if (!loginHint.isNullOrBlank()) {
                    append("&login_hint=").append(urlEncode(loginHint))
                }
            }

            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI(authUrl))
            } else {
                throw IOException(tr("시스템 브라우저를 열 수 없습니다: $authUrl", "Unable to open system browser: $authUrl"))
            }

            val authCode = withTimeout(timeoutMs) { codeDeferred.await() }
            val exchanged = exchangeCodeForToken(authCode, redirectUri, codeVerifier)
            // 계정 이메일이 비어 있으면 verifySyncedAccountOrThrow 검증이 무력화되므로
            // userinfo 실패 시 Drive /about으로 폴백·재시도해 반드시 유효한 이메일을 확보한다.
            val email = fetchUserEmailWithFallback(exchanged.accessToken)
            if (email.isBlank()) {
                throw IOException(
                    tr(
                        "Google 계정 이메일을 가져오지 못했습니다. 다시 시도해 주세요.",
                        "Failed to retrieve Google account email. Please try again.",
                    ),
                )
            }
            val finalState = exchanged.copy(accountEmail = email)
            synchronized(tokenLock) {
                cachedToken = finalState
                lastRefreshedAtMs = System.currentTimeMillis()
                saveTokenToStore(finalState)
            }
            finalState
        } finally {
            synchronized(signInLock) {
                if (activeSignInServer === server) {
                    activeSignInServer = null
                }
                if (activeSignInDeferred === codeDeferred) {
                    activeSignInDeferred = null
                }
            }
            server.stop(0)
            executor.shutdownNow()
        }
    }

    override suspend fun getAccessToken(forceRefresh: Boolean): String = withContext(Dispatchers.IO) {
        val current = cachedToken ?: throw SyncAuthException(
            tr("Google Drive에 로그인되어 있지 않습니다.", "Not signed in to Google Drive."),
        )
        val now = System.currentTimeMillis()
        if (!forceRefresh && current.accessToken.isNotBlank() && current.expiresAtMs - now > 60_000L) {
            return@withContext current.accessToken
        }

        // 병렬 업로드/다운로드 중 동시에 만료되어도 refresh 요청은 1회만 수행한다.
        refreshMutex.withLock {
            val latest = cachedToken ?: throw SyncAuthException(
                tr("Google Drive에 로그인되어 있지 않습니다.", "Not signed in to Google Drive."),
            )
            val checkNow = System.currentTimeMillis()
            if (!forceRefresh && latest.accessToken.isNotBlank() && latest.expiresAtMs - checkNow > 60_000L) {
                return@withLock latest.accessToken
            }
            if (latest.accessToken != current.accessToken && latest.expiresAtMs - checkNow > 60_000L) {
                return@withLock latest.accessToken
            }
            // 선행 코루틴이 이미 갱신을 마친 직후(3초 이내) 후행 401 코루틴이 진입해
            // current.accessToken == latest.accessToken이 된 경우에도 방금 발급한 토큰을 중복 갱신하지 않는다.
            if (forceRefresh &&
                lastRefreshedAtMs > 0L &&
                checkNow - lastRefreshedAtMs < TOKEN_REFRESH_DEDUP_WINDOW_MS &&
                latest.accessToken.isNotBlank() &&
                latest.expiresAtMs - checkNow > 60_000L
            ) {
                return@withLock latest.accessToken
            }
            if (latest.refreshToken.isBlank()) {
                throw SyncAuthException(
                    tr("세션이 만료되었습니다. 다시 인증해 주세요.", "Session expired. Please re-authenticate."),
                )
            }
            val refreshed = refreshAccessToken(latest)
            synchronized(tokenLock) {
                cachedToken = refreshed
                lastRefreshedAtMs = System.currentTimeMillis()
                saveTokenToStore(refreshed)
            }
            refreshed.accessToken
        }
    }

    private fun exchangeCodeForToken(code: String, redirectUri: String, codeVerifier: String): OAuthTokenState {
        val body = FormBody.Builder()
            .add("client_id", clientId)
            .add("client_secret", clientSecret)
            .add("code", code)
            .add("code_verifier", codeVerifier)
            .add("grant_type", "authorization_code")
            .add("redirect_uri", redirectUri)
            .build()
        val req = Request.Builder().url("https://oauth2.googleapis.com/token").post(body).build()
        httpClient.newCall(req).execute().use { resp ->
            val raw = resp.body.string()
            if (!resp.isSuccessful) {
                throw IOException(
                    tr("OAuth 토큰 교환 실패 (${resp.code}): $raw", "OAuth token exchange failed (${resp.code}): $raw"),
                )
            }
            val obj = json.parseToJsonElement(raw).jsonObject
            val accessToken = obj["access_token"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val refreshToken = obj["refresh_token"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val expiresIn = obj["expires_in"]?.jsonPrimitive?.longOrNull ?: 3600L
            return OAuthTokenState(
                accessToken = accessToken,
                refreshToken = refreshToken,
                expiresAtMs = System.currentTimeMillis() + expiresIn * 1000L,
            )
        }
    }

    private suspend fun refreshAccessToken(existing: OAuthTokenState): OAuthTokenState {
        val body = FormBody.Builder()
            .add("client_id", clientId)
            .add("client_secret", clientSecret)
            .add("refresh_token", existing.refreshToken)
            .add("grant_type", "refresh_token")
            .build()
        val req = Request.Builder().url("https://oauth2.googleapis.com/token").post(body).build()

        // 일시적 네트워크 단절이나 429/5xx 응답에 대해 지수 백오프로 재시도한다.
        // 단, 400 invalid_grant / 401은 재동의가 필요하므로 재시도 없이 즉시 SyncAuthException을 전파한다.
        var attempt = 0
        while (true) {
            var retryDelayMs: Long? = null
            try {
                httpClient.newCall(req).execute().use { resp ->
                    val raw = resp.body.string()
                    when {
                        resp.isSuccessful -> {
                            val obj = json.parseToJsonElement(raw).jsonObject
                            val accessToken = obj["access_token"]?.jsonPrimitive?.contentOrNull.orEmpty()
                            val refreshToken = obj["refresh_token"]?.jsonPrimitive?.contentOrNull ?: existing.refreshToken
                            val expiresIn = obj["expires_in"]?.jsonPrimitive?.longOrNull ?: 3600L
                            return existing.copy(
                                accessToken = accessToken,
                                refreshToken = refreshToken,
                                expiresAtMs = System.currentTimeMillis() + expiresIn * 1000L,
                            )
                        }
                        (resp.code == 400 && raw.contains("invalid_grant")) || resp.code == 401 -> {
                            val msg = tr("OAuth 토큰 갱신 실패 (${resp.code}): $raw", "OAuth token refresh failed (${resp.code}): $raw")
                            throw SyncAuthException(msg)
                        }
                        (resp.code == 429 || resp.code in 500..504) && attempt < MAX_TOKEN_RETRIES -> {
                            val retryAfterSec = resp.header("Retry-After")?.toLongOrNull()
                            retryDelayMs = if (retryAfterSec != null && retryAfterSec > 0L) {
                                (retryAfterSec * 1000L).coerceAtMost(10_000L)
                            } else {
                                500L shl attempt
                            }
                        }
                        else -> {
                            val msg = tr("OAuth 토큰 갱신 실패 (${resp.code}): $raw", "OAuth token refresh failed (${resp.code}): $raw")
                            throw IOException(msg)
                        }
                    }
                }
            } catch (ex: CancellationException) {
                throw ex
            } catch (ex: SyncAuthException) {
                throw ex
            } catch (ex: IOException) {
                if (attempt < MAX_TOKEN_RETRIES) {
                    retryDelayMs = 500L shl attempt
                } else {
                    throw ex
                }
            }
            if (retryDelayMs != null) {
                attempt++
                delay(retryDelayMs)
            }
        }
    }

    private suspend fun fetchUserEmailWithFallback(accessToken: String): String {
        for (attempt in 0..2) {
            val fromUserInfo = runCatching { fetchUserEmail(accessToken) }.getOrDefault("").trim()
            if (fromUserInfo.isNotEmpty()) return fromUserInfo
            val fromDriveAbout = runCatching { fetchDriveAboutEmail(accessToken) }.getOrDefault("").trim()
            if (fromDriveAbout.isNotEmpty()) return fromDriveAbout
            if (attempt < 2) delay(400L shl attempt)
        }
        return ""
    }

    private fun fetchUserEmail(accessToken: String): String {
        val req = Request.Builder()
            .url("https://www.googleapis.com/oauth2/v2/userinfo")
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return ""
            val obj = json.parseToJsonElement(resp.body.string()).jsonObject
            return obj["email"]?.jsonPrimitive?.contentOrNull.orEmpty()
        }
    }

    private fun fetchDriveAboutEmail(accessToken: String): String {
        val req = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/about?fields=user(emailAddress)")
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return ""
            val obj = json.parseToJsonElement(resp.body.string()).jsonObject
            return obj["user"]?.jsonObject?.get("emailAddress")?.jsonPrimitive?.contentOrNull.orEmpty()
        }
    }

    // ==================== Secure Token Storage (macOS Keychain + 0600 File Fallback) ====================

    private fun isMac(): Boolean =
        useSystemKeychain && System.getProperty("os.name").orEmpty().lowercase().contains("mac")

    private fun saveTokenToStore(token: OAuthTokenState) {
        val encoded = json.encodeToString(OAuthTokenState.serializer(), token)
        if (isMac()) {
            val savedToKeychain = runCatching {
                val proc = ProcessBuilder(
                    "security", "add-generic-password",
                    "-U", "-s", KEYCHAIN_SERVICE, "-a", KEYCHAIN_ACCOUNT, "-w", encoded,
                ).redirectErrorStream(true).start()
                // Keychain 권한 프롬프트 등으로 프로세스가 멈춰도 앱이 영구 블로킹되지 않도록 타임아웃 적용
                val finished = proc.waitFor(KEYCHAIN_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                if (!finished) {
                    proc.destroyForcibly()
                    false
                } else {
                    proc.exitValue() == 0
                }
            }.getOrDefault(false)
            if (savedToKeychain) {
                BookLifePaths.tokenFallbackFile(dataDir).delete()
                return
            }
        }
        val file = BookLifePaths.tokenFallbackFile(dataDir)
        file.parentFile?.mkdirs()
        file.writeText(encoded, StandardCharsets.UTF_8)
        runCatching {
            Files.setPosixFilePermissions(file.toPath(), PosixFilePermissions.fromString("rw-------"))
        }
    }

    private fun loadTokenFromStore(): OAuthTokenState? {
        if (isMac()) {
            val fromKeychain = runCatching {
                val proc = ProcessBuilder(
                    "security", "find-generic-password",
                    "-s", KEYCHAIN_SERVICE, "-a", KEYCHAIN_ACCOUNT, "-w",
                ).start()
                val finished = proc.waitFor(KEYCHAIN_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                if (!finished) {
                    proc.destroyForcibly()
                    null
                } else if (proc.exitValue() == 0) {
                    val out = proc.inputStream.bufferedReader().readText().trim()
                    if (out.isNotBlank()) json.decodeFromString<OAuthTokenState>(out) else null
                } else {
                    null
                }
            }.getOrNull()
            if (fromKeychain != null) return fromKeychain
        }
        val file = BookLifePaths.tokenFallbackFile(dataDir)
        if (!file.exists()) return null
        return runCatching {
            json.decodeFromString<OAuthTokenState>(file.readText(StandardCharsets.UTF_8))
        }.getOrNull()
    }

    private fun deleteTokenFromStore() {
        if (isMac()) {
            runCatching {
                val proc = ProcessBuilder(
                    "security", "delete-generic-password",
                    "-s", KEYCHAIN_SERVICE, "-a", KEYCHAIN_ACCOUNT,
                ).redirectErrorStream(true).start()
                if (!proc.waitFor(KEYCHAIN_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                    proc.destroyForcibly()
                }
            }
        }
        BookLifePaths.tokenFallbackFile(dataDir).delete()
    }

    private fun randomUrlSafe(byteCount: Int): String {
        val bytes = ByteArray(byteCount)
        SecureRandom().nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    private fun sha256Base64Url(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(StandardCharsets.US_ASCII))
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }

    private fun urlEncode(s: String): String = URLEncoder.encode(s, StandardCharsets.UTF_8)

    private fun parseQuery(query: String): Map<String, String> {
        if (query.isBlank()) return emptyMap()
        return query.split('&').mapNotNull { pair ->
            val idx = pair.indexOf('=')
            if (idx <= 0) null
            else URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8) to
                URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8)
        }.toMap()
    }

    companion object {
        private val KEYCHAIN_SERVICE: String get() = BookLifeBuildConfig.KEYCHAIN_SERVICE
        private const val KEYCHAIN_ACCOUNT = "google_drive"
        private const val TOKEN_REFRESH_DEDUP_WINDOW_MS = 3_000L
        private const val MAX_TOKEN_RETRIES = 3
        private const val KEYCHAIN_TIMEOUT_SECONDS = 10L
    }
}
