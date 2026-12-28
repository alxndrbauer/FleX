plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.ksp)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.detekt)
}

android {
    namespace = "com.flex"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.flex"
        minSdk = 33
        targetSdk = 37
        versionCode = 32
        versionName = "2.1.0"

        val updateManifestUrl = providers.gradleProperty("flexUpdateManifestUrl")
            .getOrElse("https://gist.githubusercontent.com/alxndrbauer/1eddf47c2c689bdc8b27ca2ef7395b02/raw/version.json")
        buildConfigField("String", "UPDATE_MANIFEST_URL", "\"$updateManifestUrl\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    testOptions {
        unitTests {
            isReturnDefaultValues = true
            isIncludeAndroidResources = true
        }
    }

    signingConfigs {
        create("release") {
            storeFile = file("../android.jks")
            storePassword = System.getenv("KEYSTORE_PASSWORD")
            keyAlias = System.getenv("KEY_ALIAS")
            keyPassword = System.getenv("KEY_PASSWORD")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            val releaseKeystore = file("../android.jks")
            signingConfig = if (releaseKeystore.exists()) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_25
        targetCompatibility = JavaVersion.VERSION_25
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/LICENSE.md"
            excludes += "/META-INF/LICENSE-notice.md"
        }
        jniLibs {
            keepDebugSymbols += "**/libandroidx.graphics.path.so"
        }
    }
}

kotlin {
    jvmToolchain(25)
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(files("$rootDir/config/detekt/detekt.yml"))
    baseline = file("$rootDir/config/detekt/baseline.xml")
    parallel = true
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}

// Workaround: KSP's bundled IntelliJ Platform posts AWT EDT events asynchronously during
// annotation processing. When IntelliJ disposes its Application, pending EDT events call
// ApplicationManager.getApplication() which returns null → NPE in AWT-EventQueue-0 thread.
// These events are posted async and can fire during *any* subsequent task (not just ksp*Kotlin),
// so we drain the EDT after every task to ensure events run while Application is still alive.
tasks.configureEach {
    doLast {
        try {
            val gfxEnvClass = Class.forName("java.awt.GraphicsEnvironment")
            val isHeadless = gfxEnvClass.getMethod("isHeadless").invoke(null) as Boolean
            val eventQueueClass = Class.forName("java.awt.EventQueue")
            val isEdt = eventQueueClass.getMethod("isDispatchThread").invoke(null) as Boolean
            if (!isHeadless && !isEdt) {
                val invokeAndWait = eventQueueClass.getMethod("invokeAndWait", Runnable::class.java)
                repeat(2) {
                    try { invokeAndWait.invoke(null, Runnable { }) } catch (_: Exception) { }
                }
            }
        } catch (_: Exception) { }
    }
}

tasks.register<Sync>("renameReleaseApk") {
    dependsOn("assembleRelease")
    from(layout.buildDirectory.dir("outputs/apk/release"))
    into(layout.buildDirectory.dir("outputs/apk/release/renamed"))
    include("app-release.apk")
    val versionName = project.extensions
        .getByType<com.android.build.api.dsl.ApplicationExtension>()
        .defaultConfig.versionName
    rename { "flex-v$versionName.apk" }
}

configurations.configureEach {
    resolutionStrategy.force(
        "org.jetbrains.kotlin:kotlin-metadata-jvm:${libs.versions.kotlin.get()}"
    )
}

dependencies {
    // Core
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)

    // Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    // Glance (Homescreen Widget)
    implementation(libs.androidx.glance)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)

    // Charts
    implementation(libs.vico.compose.m3)

    // Navigation
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)

    // Room
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Hilt
    implementation(libs.hilt.android)
    ksp(libs.hilt.android.compiler)

    // Lifecycle
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)

    // Gson
    implementation(libs.gson)

    // WorkManager
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    // DocumentFile (SAF)
    implementation(libs.androidx.documentfile)

    // Google Play Services Location (Geofencing)
    implementation(libs.play.services.location)
    implementation(libs.osmdroid)

    // Unit Testing (JUnit 5 is okay here)
    testImplementation(libs.junit.jupiter.api)
    testImplementation(libs.junit.jupiter.engine)
    testImplementation(libs.junit.jupiter.params)
    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(libs.mockito.kotlin)
    testImplementation(libs.mockito.core)
    testImplementation(libs.truth)
    testImplementation(libs.androidx.arch.core.testing)
    testImplementation(libs.kotlinx.coroutines.test)

    // BDD Testing (Kotest + MockK + Turbine)
    testImplementation(libs.kotest.runner.junit5)
    testImplementation(libs.kotest.assertions.core)
    testImplementation(libs.kotest.property)
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)

    // Instrumented Testing (Switched to JUnit 4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.core.ktx)
    androidTestImplementation(libs.truth)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.arch.core.testing)
    androidTestImplementation(libs.hilt.android.testing)
    kspAndroidTest(libs.hilt.android.compiler)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.mockk)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

/**
 * Tests dürfen die Systemuhr nicht lesen: sonst hängt die Suite vom Kalendertag ab,
 * an dem sie läuft. Für Datum/Uhrzeit `fixedClock()` aus `com.flex.support` verwenden.
 */
tasks.register("checkTestWallClock") {
    group = "verification"
    description = "Fails when unit tests read the system clock directly."
    val testSources = fileTree("src/test") { include("**/*.kt") }
    val clockPattern = Regex("""(LocalDate|LocalTime|YearMonth|LocalDateTime|ZonedDateTime|OffsetDateTime|OffsetTime|Year|Instant)\.now\(\)|System\.currentTimeMillis\(\)""")
    inputs.files(testSources)
    doLast {
        val offenders = testSources.filter { clockPattern.containsMatchIn(it.readText()) }
        check(offenders.isEmpty()) {
            "Tests lesen die Systemuhr — nutze fixedClock() aus com.flex.support: " +
                offenders.joinToString { it.relativeTo(projectDir).path }
        }
    }
}

tasks.register("checkMainWallClock") {
    group = "verification"
    description = "Fails when production code reads the system clock directly outside allowlisted files."
    val mainSources = fileTree("src/main/java") { include("**/*.kt") }
    val clockPattern = Regex("""(LocalDate|LocalTime|YearMonth|LocalDateTime|ZonedDateTime|OffsetDateTime|OffsetTime|Year|Instant)\.now\(\)|System\.currentTimeMillis\(\)""")
    val allowlist = setOf(
        "src/main/java/com/flex/di/AppModule.kt"
    )
    inputs.files(mainSources)
    doLast {
        val offenders = mainSources.filter { file ->
            val relPath = file.relativeTo(projectDir).invariantSeparatorsPath
            relPath !in allowlist && clockPattern.containsMatchIn(file.readText())
        }
        check(offenders.isEmpty()) {
            "Produktionscode liest die Systemuhr direkt — injiziere java.time.Clock: " +
                offenders.joinToString { it.relativeTo(projectDir).invariantSeparatorsPath }
        }
    }
}

tasks.named("check") { dependsOn("checkTestWallClock", "checkMainWallClock") }
