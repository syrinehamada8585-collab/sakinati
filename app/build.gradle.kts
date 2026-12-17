plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.sakina.app"
    compileSdk = 34
    defaultConfig { applicationId = "com.sakinati.app"; minSdk = 26; targetSdk = 34; versionCode = 136; versionName = "5.9.10" }
    // Clé de signature fixe (secrets GitHub KS_B64 / KS_PW) : les mises à jour s'installent par-dessus sans perdre les données.
    val ksFile = rootProject.file("sakinati.jks"); val ksPw = System.getenv("KS_PW")
    signingConfigs { if (ksFile.exists() && !ksPw.isNullOrEmpty()) create("fixe") { storeFile = ksFile; storePassword = ksPw; keyAlias = "sakinati"; keyPassword = ksPw } }
    buildTypes {
        release { isMinifyEnabled = false }
        debug { signingConfigs.findByName("fixe")?.let { signingConfig = it } }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
