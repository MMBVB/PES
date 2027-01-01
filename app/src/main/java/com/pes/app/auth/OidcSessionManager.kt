package com.pes.app.auth

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.pes.app.BuildConfig
import net.openid.appauth.AuthorizationException
import net.openid.appauth.AuthorizationRequest
import net.openid.appauth.AuthorizationResponse
import net.openid.appauth.AuthorizationService
import net.openid.appauth.AuthorizationServiceConfiguration
import net.openid.appauth.AuthState
import net.openid.appauth.CodeVerifierUtil
import net.openid.appauth.AppAuthConfiguration
import net.openid.appauth.connectivity.ConnectionBuilder
import net.openid.appauth.EndSessionRequest
import net.openid.appauth.EndSessionResponse
import net.openid.appauth.ResponseTypeValues
import com.pes.feature.chat.SessionTokenProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.MessageDigest
import java.util.Base64
import org.json.JSONObject
import kotlin.coroutines.resume
import java.net.HttpURLConnection
import java.net.URL

/** Public OIDC client: Authorization Code + PKCE, with no client secret in the APK. */
class OidcSessionManager(
    private val activity: Activity,
    private val issuer: String,
    private val clientId: String,
    private val redirectUri: String,
    private val allowLocalHttp: Boolean = false
) {
    private val connectionBuilder = ConnectionBuilder { uri ->
        val localHttp = allowLocalHttp && uri.scheme == "http" && (uri.host == "localhost" || uri.host == "10.0.2.2")
        require(uri.scheme == "https" || localHttp) { "OIDC endpoint must use HTTPS" }
        (URL(uri.toString()).openConnection() as HttpURLConnection).apply { instanceFollowRedirects = false }
    }
    private val appAuthConfiguration = AppAuthConfiguration.Builder()
        .setConnectionBuilder(connectionBuilder)
        .setSkipIssuerHttpsCheck(allowLocalHttp)
        .build()
    private val service = AuthorizationService(activity, appAuthConfiguration)
    private val store = SecureAuthStateStore(activity)
    @Volatile private var authState: AuthState? = store.read()
    @Volatile private var sessionGeneration: Long = 0L
    @Volatile private var pendingAuthState: String? = store.readPendingAuthorizationState()
    private val refreshMutex = Mutex()
    private val _signedIn = MutableStateFlow(authState?.let { it.isAuthorized || !it.refreshToken.isNullOrBlank() } == true)
    val signedIn: StateFlow<Boolean> = _signedIn.asStateFlow()
    // A one-way namespace derived from the OIDC subject; never used as authentication.
    private val _memoryStorageKey = MutableStateFlow(authState?.idToken?.let { memoryNamespace(it, issuer) })
    val memoryStorageKey: StateFlow<String?> = _memoryStorageKey.asStateFlow()
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    val tokenProvider = SessionTokenProvider { accessToken() }

    fun login(register: Boolean = false) {
        val requestGeneration = synchronized(this) {
            sessionGeneration += 1
            sessionGeneration
        }
        if (issuer.isBlank() || clientId.isBlank() || redirectUri.isBlank()) {
            pendingAuthState = null
            store.writePendingAuthorizationState(null)
            _error.value = "تنظیمات ورود امن کامل نیست."
            return
        }
        val issuerUri = runCatching { Uri.parse(issuer) }.getOrNull()
        val localIssuer = allowLocalHttp && issuerUri?.scheme == "http" && (issuerUri.host == "localhost" || issuerUri.host == "10.0.2.2")
        if (issuerUri?.scheme != "https" && !localIssuer) {
            pendingAuthState = null
            store.writePendingAuthorizationState(null)
            _error.value = "نشانی سرویس هویت امن نیست."
            return
        }
        AuthorizationServiceConfiguration.fetchFromIssuer(issuerUri, { configuration, exception ->
            if (requestGeneration != sessionGeneration) return@fetchFromIssuer
            if (exception != null || configuration == null) {
                pendingAuthState = null
                store.writePendingAuthorizationState(null)
                _error.value = "دریافت تنظیمات سرویس ورود ناموفق بود."
                return@fetchFromIssuer
            }
            val verifier = CodeVerifierUtil.generateRandomCodeVerifier()
            val requestBuilder = AuthorizationRequest.Builder(configuration, clientId, ResponseTypeValues.CODE, Uri.parse(redirectUri))
                .setCodeVerifier(verifier, CodeVerifierUtil.deriveCodeVerifierChallenge(verifier), AuthorizationRequest.CODE_CHALLENGE_METHOD_S256)
                .setScopes("openid")
            if (register) requestBuilder.setAdditionalParameters(mapOf("kc_action" to "register"))
            val request = requestBuilder.build()
            if (requestGeneration == sessionGeneration) {
                pendingAuthState = request.state
                store.writePendingAuthorizationState(request.state)
                runCatching { activity.startActivityForResult(service.getAuthorizationRequestIntent(request), AUTH_REQUEST_CODE) }
                    .onFailure {
                        pendingAuthState = null
                        store.writePendingAuthorizationState(null)
                        _error.value = "بازکردن صفحه ورود ناموفق بود."
                    }
            }
        }, connectionBuilder)
    }

    fun handleAuthorizationResult(data: Intent?) {
        val requestGeneration = sessionGeneration
        val expectedState = pendingAuthState ?: store.readPendingAuthorizationState()
        val response = data?.let { AuthorizationResponse.fromIntent(it) }
        val exception = data?.let { AuthorizationException.fromIntent(it) }
        if (BuildConfig.DEBUG) {
            Log.i("PESAuth", "Authorization response received: dataPresent=${data != null}, responsePresent=${response != null}, errorType=${exception?.type}, expectedStatePresent=${!expectedState.isNullOrBlank()}")
        }
        if (response == null) {
            if (expectedState == null) return
            pendingAuthState = null
            store.writePendingAuthorizationState(null)
            _error.value = exception?.errorDescription ?: "ورود لغو شد یا ناموفق بود."
            return
        }
        if (expectedState.isNullOrBlank() || response.request.state != expectedState) {
            _error.value = "پاسخ ورود با درخواست فعال مطابقت ندارد."
            return
        }
        pendingAuthState = null
        store.writePendingAuthorizationState(null)
        service.performTokenRequest(response.createTokenExchangeRequest()) { tokenResponse, tokenException ->
            if (requestGeneration != sessionGeneration) return@performTokenRequest
            if (tokenResponse == null) {
                if (BuildConfig.DEBUG) Log.w("PESAuth", "Authorization code exchange failed: errorType=${tokenException?.type}, errorCode=${tokenException?.code}")
                _error.value = tokenException?.errorDescription ?: "دریافت نشست ورود ناموفق بود."
                return@performTokenRequest
            }
            if (BuildConfig.DEBUG) Log.i("PESAuth", "Authorization code exchange succeeded.")
            val next = AuthState(response.request.configuration)
            next.update(response, null)
            next.update(tokenResponse, tokenException)
            authState = next
            store.write(next)
            _memoryStorageKey.value = next.idToken?.let { memoryNamespace(it, issuer) }
            _signedIn.value = next.isAuthorized
            _error.value = null
        }
    }

    suspend fun accessToken(): String? = refreshMutex.withLock {
        val state = authState ?: return@withLock null
        if (!state.isAuthorized && state.refreshToken.isNullOrBlank()) return@withLock null
        val requestGeneration = sessionGeneration
        kotlinx.coroutines.suspendCancellableCoroutine { continuation ->
            state.performActionWithFreshTokens(service) { accessToken, _, exception ->
                // A refresh callback must never resurrect a session after logout/account switch.
                if (requestGeneration != sessionGeneration || authState !== state) {
                    if (continuation.isActive) continuation.resume(null)
                } else if (exception != null || accessToken.isNullOrBlank()) {
                    _error.value = "نشست ورود منقضی شده است؛ دوباره وارد شو."
                    _signedIn.value = false
                    store.write(state)
                    if (continuation.isActive) continuation.resume(null)
                } else {
                    authState = state
                    store.write(state)
                    _memoryStorageKey.value = state.idToken?.let { memoryNamespace(it, issuer) } ?: _memoryStorageKey.value
                    _signedIn.value = true
                    _error.value = null
                    if (continuation.isActive) continuation.resume(accessToken)
                }
            }
        }
    }

    fun logout() {
        synchronized(this) { sessionGeneration += 1 }
        pendingAuthState = null
        store.writePendingAuthorizationState(null)
        val state = authState
        val configuration = state?.authorizationServiceConfiguration
        val idToken = state?.idToken
        var remoteLogoutError: String? = null
        if (configuration?.endSessionEndpoint != null && !idToken.isNullOrBlank()) {
            runCatching {
                val request = EndSessionRequest.Builder(configuration)
                    .setIdTokenHint(idToken)
                    .setPostLogoutRedirectUri(Uri.parse(redirectUri))
                    .setAdditionalParameters(mapOf("client_id" to clientId))
                    .build()
                activity.startActivityForResult(service.getEndSessionRequestIntent(request), LOGOUT_REQUEST_CODE)
            }.onFailure { remoteLogoutError = "خروج از سرویس هویت کامل نشد؛ نشست محلی پاک شد." }
        }
        authState = null
        store.write(null)
        _memoryStorageKey.value = null
        _signedIn.value = false
        _error.value = remoteLogoutError
    }

    fun handleEndSessionResult(data: Intent?) {
        val response = data?.let { EndSessionResponse.fromIntent(it) }
        val exception = data?.let { AuthorizationException.fromIntent(it) }
        _error.value = if (exception != null || response == null) "خروج از سرویس هویت تأیید نشد؛ نشست محلی پاک شده است." else null
    }

    fun dispose() = service.dispose()

    companion object {
        const val AUTH_REQUEST_CODE = 7104
        const val LOGOUT_REQUEST_CODE = 7105
    }
}


/** Stable per-account storage namespace. The unverified claim is used only for partitioning local data. */
internal fun memoryNamespace(idToken: String, issuer: String): String? = runCatching {
    val payload = idToken.split('.').getOrNull(1) ?: return null
    val claims = JSONObject(String(Base64.getUrlDecoder().decode(payload), Charsets.UTF_8))
    val subject = claims.optString("sub").takeIf(String::isNotBlank) ?: return null
    val source = "${issuer.trimEnd('/')}|$subject"
    MessageDigest.getInstance("SHA-256").digest(source.toByteArray(Charsets.UTF_8))
        .joinToString("") { byte -> "%02x".format(byte) }
}.getOrNull()
