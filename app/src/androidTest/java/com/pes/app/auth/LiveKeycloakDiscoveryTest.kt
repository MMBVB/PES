package com.pes.app.auth

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pes.app.BuildConfig
import net.openid.appauth.AuthorizationServiceConfiguration
import net.openid.appauth.connectivity.ConnectionBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/** Runs on the Android emulator against the Keycloak container started by CI. */
@RunWith(AndroidJUnit4::class)
class LiveKeycloakDiscoveryTest {
    @Test
    fun appAuthDiscoversLiveKeycloakFromAndroidEmulator() {
        val issuer = BuildConfig.PES_OIDC_ISSUER
        assumeTrue("PES_OIDC_ISSUER must be configured for live Keycloak instrumentation", issuer.isNotBlank())
        val issuerUri = Uri.parse(issuer)
        val isCiEmulatorIssuer = issuerUri.scheme == "http" && issuerUri.host == "10.0.2.2"
        assumeTrue("This test permits HTTP only for the isolated CI emulator host bridge", isCiEmulatorIssuer)

        val result = AtomicReference<AuthorizationServiceConfiguration?>()
        val failure = AtomicReference<Exception?>()
        val completed = CountDownLatch(1)
        val connectionBuilder = ConnectionBuilder { uri ->
            require(uri.scheme == "http" && uri.host == "10.0.2.2") {
                "Unexpected OIDC discovery host: $uri"
            }
            (URL(uri.toString()).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 10_000
                instanceFollowRedirects = false
            }
        }

        AuthorizationServiceConfiguration.fetchFromIssuer(
            issuerUri,
            { configuration, exception ->
                result.set(configuration)
                failure.set(exception)
                completed.countDown()
            },
            connectionBuilder
        )

        assertTrue("Keycloak discovery timed out", completed.await(30, TimeUnit.SECONDS))
        assertNotNull("Keycloak discovery failed: ${failure.get()}", result.get())
        assertEquals(issuer.trimEnd('/'), result.get()!!.issuer.toString().trimEnd('/'))
        assertTrue(result.get()!!.authorizationEndpoint.toString().endsWith("/protocol/openid-connect/auth"))
        assertTrue(result.get()!!.tokenEndpoint.toString().endsWith("/protocol/openid-connect/token"))
    }
}
