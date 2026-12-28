import groovy.json.JsonSlurper

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Same versioning rule as Page Wallpaper and PocketPad: tag v<major>.<minor>.<patch> becomes
// versionCode major * 10000 + minor * 100 + patch.
val appVersionName: String = System.getenv("APP_VERSION_NAME") ?: "1.0.0"
val appVersionCode: Int = System.getenv("APP_VERSION_CODE")?.toIntOrNull() ?: 10000

val familyHqId = "io.github.dathaze20.familyhq"

// Firebase is configured from google-services.json without the google-services plugin.
//
// The file is not in the repository. CI writes it from the GOOGLE_SERVICES_JSON secret; on a
// checkout without it the app still builds and simply opens on a "Firebase is not set up yet"
// screen. Reading it here keeps the plugin, and its AGP version coupling, out of the build.
data class FirebaseConfig(val apiKey: String, val appId: String, val projectId: String, val webClientId: String)

fun readFirebaseConfig(file: File): FirebaseConfig? {
    if (!file.exists()) return null
    @Suppress("UNCHECKED_CAST")
    val root = JsonSlurper().parse(file) as Map<String, Any?>
    val projectId = (root["project_info"] as? Map<String, Any?>)?.get("project_id") as? String ?: return null
    @Suppress("UNCHECKED_CAST")
    val clients = root["client"] as? List<Map<String, Any?>> ?: return null
    val client = clients.firstOrNull { c ->
        val info = c["client_info"] as? Map<*, *>
        val android = info?.get("android_client_info") as? Map<*, *>
        android?.get("package_name") == familyHqId
    } ?: return null
    val appId = (client["client_info"] as? Map<*, *>)?.get("mobilesdk_app_id") as? String ?: return null
    val apiKey = ((client["api_key"] as? List<*>)?.firstOrNull() as? Map<*, *>)?.get("current_key") as? String
        ?: return null

    // The web client (type 3) is what Google sign-in needs as the server client ID. It is listed
    // under oauth_client, and again under the appinvite service on some downloads.
    fun webClientFrom(list: Any?): String? = (list as? List<*>)
        ?.mapNotNull { it as? Map<*, *> }
        ?.firstOrNull { (it["client_type"] as? Number)?.toInt() == 3 }
        ?.get("client_id") as? String
    val services = client["services"] as? Map<*, *>
    val appInvite = services?.get("appinvite_service") as? Map<*, *>
    val webClientId = webClientFrom(client["oauth_client"])
        ?: webClientFrom(appInvite?.get("other_platform_oauth_client"))
        ?: ""
    return FirebaseConfig(apiKey, appId, projectId, webClientId)
}

val firebase = readFirebaseConfig(file("google-services.json"))

android {
    namespace = "io.github.dathaze20.familyhq"
    compileSdk = 37

    defaultConfig {
        applicationId = familyHqId
        minSdk = 28
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName

        buildConfigField("String", "FIREBASE_API_KEY", "\"${firebase?.apiKey ?: ""}\"")
        buildConfigField("String", "FIREBASE_APP_ID", "\"${firebase?.appId ?: ""}\"")
        buildConfigField("String", "FIREBASE_PROJECT_ID", "\"${firebase?.projectId ?: ""}\"")
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"${firebase?.webClientId ?: ""}\"")
    }

    signingConfigs {
        // Releases are signed with a private key that lives only in GitHub Secrets. The release
        // workflow decodes it to a temp file and passes its path in; nothing about it is in git.
        // Its SHA-1 is the fingerprint registered in Firebase for Google sign-in.
        val releaseStore = System.getenv("RELEASE_KEYSTORE_PATH")
        if (releaseStore != null) {
            create("release") {
                storeFile = file(releaseStore)
                storePassword = System.getenv("RELEASE_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("RELEASE_KEY_ALIAS")
                keyPassword = System.getenv("RELEASE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            // Test builds from the Build APK workflow use the runner's throwaway debug key. They
            // cannot install over the real app and cannot sign in with Google: use releases.
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = false
            // No fallback key. Without the secret there is no signed release, which is the point.
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.foundation)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    debugImplementation(libs.androidx.ui.tooling)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.googleid)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.androidx.work.runtime.ktx)

    testImplementation(libs.junit)
}
