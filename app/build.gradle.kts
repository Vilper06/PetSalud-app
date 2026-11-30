import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// El plugin de Google Services convierte google-services.json en recursos. Solo se aplica si el
// archivo existe: sin él la app compila y funciona igual, sin cuenta ni copia en la nube.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

android {
    namespace = "com.petsalud.app"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.petsalud.app"
        minSdk = 29
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Clave de Google Maps: se lee de local.properties (MAPS_API_KEY=...), que no va a git. Sin clave el mapa
        // no se dibuja y la pantalla muestra la lista y "Abrir en Google Maps".
        val propiedades = Properties()
        val archivoLocal = rootProject.file("local.properties")
        if (archivoLocal.exists()) archivoLocal.inputStream().use { flujo -> propiedades.load(flujo) }
        manifestPlaceholders["MAPS_API_KEY"] = propiedades.getProperty("MAPS_API_KEY", "")
        // Proveedor del mapa: "google" si local.properties tiene MAPS_API_KEY; si no, "maplibre". Se puede forzar con
        // MAPA_PROVEEDOR=google|maplibre.
        // Si hay clave de Google Maps se usa Google; sin clave, MapLibre (para que nunca salga un mapa en blanco).
        val hayClaveMaps = propiedades.getProperty("MAPS_API_KEY", "").isNotBlank()
        val proveedorMapa = propiedades.getProperty("MAPA_PROVEEDOR", if (hayClaveMaps) "google" else "maplibre")
        buildConfigField("String", "MAPA_PROVEEDOR", "\"" + proveedorMapa + "\"")
        buildConfigField("boolean", "HAY_MAPA", (propiedades.getProperty("MAPS_API_KEY", "").isNotBlank()).toString())
    }

    buildTypes {
        release {
            optimization {
                enable = true
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    sourceSets {
        // MigrationTestHelper lee los esquemas exportados de Room (1.json, 2.json...) como assets de androidTest.
        getByName("androidTest").assets.directories.add("$projectDir/schemas")
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.ai)
    implementation(libs.firebase.appcheck.playintegrity)
    debugImplementation(libs.firebase.appcheck.debug)
    implementation(libs.zxing.core)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)
    implementation(libs.maps.compose)
    implementation(libs.maplibre.android)
    implementation(libs.play.services.location)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.googleid)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.room.testing)
    // kotlinx.serialization: la usan Overpass y el asistente (app) y MigrationTestHelper de Room (pruebas).
    implementation(libs.kotlinx.serialization.json)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

ksp {
    // Room exporta el esquema de cada versión para poder probar las migraciones.
    arg("room.schemaLocation", "$projectDir/schemas")
}
