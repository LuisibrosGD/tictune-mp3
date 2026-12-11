import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// Firma del release (docs/RELEASE.md). El keystore y sus contraseñas viven fuera del repo.
val keystorePropertiesFile: File = rootProject.file(
    providers.gradleProperty("TICTUNE_KEYSTORE_PROPERTIES")
        .orElse(providers.environmentVariable("TICTUNE_KEYSTORE_PROPERTIES"))
        .orNull
        ?.takeIf { it.isNotBlank() }
        ?: "${System.getProperty("user.home")}/.tictune/keystore.properties",
)
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.isFile) {
        keystorePropertiesFile.reader().use { load(it) }
    }
}
// Una ruta relativa en storeFile parte de la carpeta de keystore.properties.
val releaseStoreFile: File? = keystoreProperties.getProperty("storeFile")
    ?.takeIf { it.isNotBlank() }
    ?.let { keystorePropertiesFile.parentFile.resolve(it) }
val missingSigningKeys = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
    .filter { keystoreProperties.getProperty(it).isNullOrBlank() }
// null cuando se puede firmar; si no, el motivo que se muestra en el aviso.
val unsignedReleaseReason: String? = when {
    !keystorePropertiesFile.isFile -> "no existe $keystorePropertiesFile"
    missingSigningKeys.isNotEmpty() ->
        "faltan ${missingSigningKeys.joinToString()} en $keystorePropertiesFile"
    releaseStoreFile?.isFile != true -> "no existe el keystore $releaseStoreFile"
    else -> null
}

android {
    namespace = "app.tictune"
    compileSdk = 37

    defaultConfig {
        applicationId = "app.tictune"
        minSdk = 26
        targetSdk = 37
        versionCode = 5
        versionName = "1.2.0"
    }

    signingConfigs {
        if (unsignedReleaseReason == null) {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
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

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

unsignedReleaseReason?.let { reason ->
    tasks.matching { it.name == "assembleRelease" }.configureEach {
        val warning = "TicTune: el APK release queda SIN FIRMAR ($reason). Ver docs/RELEASE.md."
        doLast { logger.warn(warning) }
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.session)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    implementation(libs.coil.compose)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
}