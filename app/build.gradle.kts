plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val configuredBackendUrl = providers.gradleProperty("PES_BACKEND_BASE_URL").orElse("").get()
val oidcIssuer = providers.gradleProperty("PES_OIDC_ISSUER").orElse("").get().trimEnd('/')
val oidcClientId = providers.gradleProperty("PES_OIDC_CLIENT_ID").orElse("pes-android").get()
val oidcRedirectUri = providers.gradleProperty("PES_OIDC_REDIRECT_URI").orElse("com.pes.evolution:/oauth2redirect").get()
val allowLocalHttp = providers.gradleProperty("PES_ALLOW_HTTP_DEV").orNull == "true"
require(configuredBackendUrl.isBlank() || configuredBackendUrl.startsWith("https://") || (allowLocalHttp && (configuredBackendUrl.startsWith("http://10.0.2.2:") || configuredBackendUrl.startsWith("http://localhost:")))) { "PES_BACKEND_BASE_URL must use HTTPS except explicitly allowed emulator development" }
require(oidcIssuer.isBlank() || oidcIssuer.startsWith("https://") || (allowLocalHttp && (oidcIssuer.startsWith("http://10.0.2.2:") || oidcIssuer.startsWith("http://localhost:")))) { "PES_OIDC_ISSUER must use HTTPS except explicitly allowed emulator development" }

android {
    namespace = "com.pes.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.pes.evolution"
        manifestPlaceholders["appAuthRedirectScheme"] = "com.pes.evolution"
        manifestPlaceholders["usesCleartextTraffic"] = allowLocalHttp.toString()
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "PES_BACKEND_BASE_URL", "\"${configuredBackendUrl.replace("\\", "\\\\").replace("\"", "\\\"")}\"")
        buildConfigField("String", "PES_OIDC_ISSUER", "\"${oidcIssuer.replace("\\", "\\\\").replace("\"", "\\\"")}\"")
        buildConfigField("String", "PES_OIDC_CLIENT_ID", "\"${oidcClientId.replace("\\", "\\\\").replace("\"", "\\\"")}\"")
        buildConfigField("String", "PES_OIDC_REDIRECT_URI", "\"${oidcRedirectUri.replace("\\", "\\\\").replace("\"", "\\\"")}\"")
        buildConfigField("boolean", "PES_ALLOW_HTTP_DEV", allowLocalHttp.toString())
    }

    buildTypes {
        release {
            // Gradle configures all build types even for a debug-only task. Enforce
            // release transport policy only when a release task is actually requested,
            // so emulator tests can use explicitly opted-in local HTTP endpoints.
            val releaseTaskRequested = gradle.startParameter.taskNames.any { taskName ->
                taskName.contains("release", ignoreCase = true) ||
                    taskName.substringAfterLast(':') in setOf("assemble", "build", "bundle")
            }
            if (releaseTaskRequested) {
                require(!allowLocalHttp) { "PES_ALLOW_HTTP_DEV must be false for Release builds" }
                require(!configuredBackendUrl.startsWith("http://") && !oidcIssuer.startsWith("http://")) { "Release builds require HTTPS backend and OIDC issuer" }
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures { compose = true; buildConfig = true }

    packaging { resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" } }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core:designsystem"))
    implementation(project(":feature:home"))
    implementation(project(":feature:settings"))
    implementation(project(":core:time"))
    implementation(project(":core:memory"))
    implementation(project(":feature:chat"))
    implementation(project(":feature:profile"))
    implementation(project(":feature:life"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.appauth)

    testImplementation(libs.junit)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(libs.androidx.test.uiautomator)
}
