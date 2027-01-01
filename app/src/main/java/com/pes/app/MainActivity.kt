package com.pes.app

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.pes.designsystem.theme.PESTheme
import com.pes.feature.settings.data.DataStoreSettingsRepository
import com.pes.feature.profile.data.DataStoreProfileRepository
import com.pes.app.auth.OidcSessionManager

class MainActivity : ComponentActivity() {
    private lateinit var authManager: OidcSessionManager
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val settingsRepository = DataStoreSettingsRepository(applicationContext)
        val profileRepository = DataStoreProfileRepository(applicationContext)
        authManager = OidcSessionManager(this, BuildConfig.PES_OIDC_ISSUER, BuildConfig.PES_OIDC_CLIENT_ID, BuildConfig.PES_OIDC_REDIRECT_URI, BuildConfig.PES_ALLOW_HTTP_DEV)
        setContent {
            PESTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    PESNavHost(settingsRepository = settingsRepository, profileRepository = profileRepository, authManager = authManager)
                }
            }
        }
    }

    @Deprecated("AppAuth callback")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            OidcSessionManager.AUTH_REQUEST_CODE -> {
                if (BuildConfig.DEBUG) Log.i("PESAuth", "Authorization activity result: resultCode=$resultCode, dataPresent=${data != null}")
                authManager.handleAuthorizationResult(data)
            }
            OidcSessionManager.LOGOUT_REQUEST_CODE -> authManager.handleEndSessionResult(data)
        }
    }

    override fun onDestroy() {
        if (::authManager.isInitialized) authManager.dispose()
        super.onDestroy()
    }
}
