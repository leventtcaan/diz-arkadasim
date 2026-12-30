plugins { id("com.android.application") }

val imza: String? = System.getenv("IMZA_DOSYASI")

android {
    namespace = "app.dizarkadasim"
    compileSdk = 36
    defaultConfig {
        applicationId = "app.dizarkadasim"
        minSdk = 26
        targetSdk = 34
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "0.1.$versionCode"
    }
    signingConfigs {
        if (imza != null) create("yayin") {
            storeFile = file(imza)
            storePassword = System.getenv("IMZA_SIFRESI")
            keyAlias = "diz"
            keyPassword = System.getenv("IMZA_SIFRESI")
        }
    }
    buildTypes { release { isMinifyEnabled = false; signingConfig = signingConfigs.findByName("yayin") ?: signingConfigs.getByName("debug") } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
