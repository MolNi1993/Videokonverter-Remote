import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

fun properties(path: String): Properties? =
    rootProject.file(path).takeIf { it.isFile }?.let { f -> Properties().apply { f.inputStream().use { load(it.reader()) } } }

// Optional local files, both excluded from version control (see .gitignore):
//  - private-flavor.properties adds a second, locally defined edition of the app,
//  - signing/signing.properties points to the release keystores.
val localFlavor = properties("private-flavor.properties")
val signing = properties("signing/signing.properties")

android {
    namespace = "app.videokonverterremote"
    compileSdk { version = release(37) { minorApiLevel = 2 } }
    defaultConfig {
        applicationId = "app.videokonverterremote"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }
    buildFeatures { compose = true; buildConfig = true; resValues = true }
    androidResources { localeFilters += listOf("en", "de", "zh", "hi", "es", "fr", "ar", "bn", "pt", "ru", "ur") }
    signingConfigs {
        listOfNotNull("github", localFlavor?.getProperty("flavorName")).forEach { name ->
            val store = signing?.getProperty("$name.storeFile") ?: return@forEach
            create(name) {
                storeFile = rootProject.file("signing/$store")
                storePassword = signing.getProperty("$name.storePassword")
                keyAlias = signing.getProperty("$name.keyAlias")
                keyPassword = signing.getProperty("$name.keyPassword")
            }
        }
    }
    flavorDimensions += "edition"
    productFlavors {
        fun edition(name: String, p: Properties) = create(name) {
            fun value(key: String, default: String) = p.getProperty(key, default)
            dimension = "edition"
            p.getProperty("applicationId")?.let { applicationId = it }
            resValue("string", "app_name", value("appName", "Videokonverter Remote"))
            resValue("string", "app_title", value("appTitle", "Videokonverter Remote"))
            buildConfigField("String", "PC_APP", "\"${value("pcApp", "Videokonverter")}\"")
            buildConfigField("String", "PC_APP_URL", "\"${value("pcAppUrl", "https://github.com/MolNi1993/Videokonverter/releases/latest")}\"")
            buildConfigField("String", "SOURCE_URL", "\"${value("sourceUrl", "https://github.com/MolNi1993/Videokonverter-Remote")}\"")
            buildConfigField("String", "DEFAULT_LANGUAGE", "\"${value("defaultLanguage", "en")}\"")
            buildConfigField("boolean", "ASK_LANGUAGE", value("askLanguage", "true"))
            signingConfig = signingConfigs.findByName(name)
        }
        edition("github", Properties())
        localFlavor?.let { edition(it.getProperty("flavorName"), it) }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    packaging { resources.excludes += setOf("META-INF/{AL2.0,LGPL2.1}", "META-INF/versions/9/OSGI-INF/**") }
    bundle { language { enableSplit = false } } // the language is chosen inside the app
    testOptions { unitTests.isReturnDefaultValues = true }
    dependenciesInfo { includeInApk = false; includeInBundle = false }
    lint { disable += setOf("OldTargetApi", "GradleDependency", "NewerVersionAvailable") }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("androidx.core:core-ktx:1.20.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("com.squareup.okhttp3:okhttp:5.5.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.12.0")
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
    implementation("androidx.media3:media3-exoplayer:1.11.2")
    implementation("androidx.media3:media3-datasource-okhttp:1.11.2")
    implementation("androidx.media3:media3-ui:1.11.2")

    testImplementation("junit:junit:4.13.2")
}
