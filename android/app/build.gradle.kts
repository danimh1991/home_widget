import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

if (file("google-services.json").exists()) apply(plugin = "com.google.gms.google-services")

val signingProperties = Properties().apply {
    val file = rootProject.file("signing.properties")
    if (file.exists()) file.inputStream().use(::load)
}

val mdiAssets = layout.buildDirectory.dir("generated/mdiAssets")
val generateMdi by tasks.registering(Exec::class) {
    workingDir(rootProject.projectDir.parentFile)
    inputs.files(listOf("scripts/generate-mdi.mjs", "package.json", "package-lock.json",
        "node_modules/@mdi/font/package.json", "node_modules/@mdi/svg/package.json",
        "node_modules/@mdi/font/scss/_variables.scss", "node_modules/@mdi/svg/meta.json",
        "node_modules/@mdi/font/fonts/materialdesignicons-webfont.ttf", "node_modules/@mdi/font/LICENSE").map { workingDir.resolve(it) })

    outputs.dir(mdiAssets)
    commandLine("node", "scripts/generate-mdi.mjs", mdiAssets.get().dir("mdi").asFile)
}

tasks.named("preBuild").configure { dependsOn(generateMdi) }

android {
    sourceSets["main"].assets.srcDir(mdiAssets.get().asFile)
    testOptions.unitTests.isIncludeAndroidResources = true
    namespace = "com.danieta.homewidgets"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.danieta.homewidgets"
        minSdk = 29
        targetSdk = 36
        versionCode = 15
        versionName = "1.0.14"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "PROTOCOL_VERSION", "\"1.0\"")
    }

    signingConfigs {
        if (signingProperties.isNotEmpty()) create("release") {
            storeFile = file(signingProperties.getProperty("storeFile"))
            storePassword = signingProperties.getProperty("storePassword")
            keyAlias = signingProperties.getProperty("keyAlias")
            keyPassword = signingProperties.getProperty("keyPassword")
        }
    }
    buildTypes {
        debug { applicationIdSuffix = ".debug"; versionNameSuffix = "-dev" }
        release {
            // Preserve the package already distributed through the stable channel.
            applicationIdSuffix = ".debug"
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (signingProperties.isNotEmpty()) signingConfig = signingConfigs.getByName("release")
        }
    }
    buildFeatures { compose = true; buildConfig = true }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}

ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
    implementation(libs.androidx.core)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.navigation.compose)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.work.runtime)
    implementation(libs.datastore)
    implementation(libs.okhttp)
    implementation(libs.serialization.json)
    implementation(libs.coroutines.android)
    implementation(libs.customtabs)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    implementation(enforcedPlatform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.tooling.preview)
    implementation(libs.compose.material3)
    debugImplementation(libs.compose.tooling)
    testImplementation(libs.junit)
    testImplementation("org.robolectric:robolectric:4.16.1")
    testImplementation(libs.kotlinx.coroutines.test)
}

