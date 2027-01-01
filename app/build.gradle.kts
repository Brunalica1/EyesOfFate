plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.eof"
    compileSdk = 36
    val ks = System.getenv("KEYSTORE_FILE")
    signingConfigs { if (ks != null) create("release") {
        storeFile = file(ks); storePassword = System.getenv("KEYSTORE_PASSWORD")
        keyAlias = "glimzo"; keyPassword = System.getenv("KEYSTORE_PASSWORD") } }
    buildTypes { release { isMinifyEnabled = true; isShrinkResources = true
        proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        if (ks != null) signingConfig = signingConfigs.getByName("release") } }
    defaultConfig {
        applicationId = "com.glimzo.app"; minSdk = 24; targetSdk = 36; versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toInt() ?: 1; versionName = "1.0"
        for ((n, v) in listOf("LINK1" to "STRIPE_LINK_1", "LINK3" to "STRIPE_LINK_3", "LINK10" to "STRIPE_LINK_10"))
            buildConfigField("String", n, "\"${System.getenv(v) ?: ""}\"")
        buildConfigField("String", "URL", "\"${System.getenv("SUPABASE_URL") ?: ""}\"")
        buildConfigField("String", "KEY", "\"${System.getenv("SUPABASE_KEY") ?: ""}\"")
    }
    buildFeatures { buildConfig = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
