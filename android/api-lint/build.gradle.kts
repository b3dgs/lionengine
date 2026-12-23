/*
 * Static API check of the shared modules (ADR-0044, item 5; docs/android-compatibility.md).
 *
 * This library compiles the sources of every shared module (listed by settings.gradle.kts) against android.jar,
 * minimum API 26, with core library desugaring, and runs Android lint on them with NewApi as an error: a call to a
 * Java API that API 26 does not have and that desugar_jdk_libs does not provide fails the build. A type that
 * Android does not have at all (java.desktop: AWT, Swing, ImageIO, javax.sound) fails the compilation. It is never
 * published: the shared modules are dexed from their Maven artifacts by the verification application.
 */
plugins {
    alias(libs.plugins.android.library)
}

val repositoryRoot = gradle.extra["lionengine.repositoryRoot"] as File
@Suppress("UNCHECKED_CAST")
val sharedModules = gradle.extra["lionengine.sharedModules"] as List<String>

android {
    namespace = "com.b3dgs.lionengine.android.lint"
    compileSdk { version = release(37) { minorApiLevel = 2 } }

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    sourceSets {
        getByName("main") {
            java.directories += sharedModules.map { repositoryRoot.resolve("$it/src/main/java").path }
        }
    }

    lint {
        // ADR-0044, ADR-0162: every call above API 26 that desugaring does not cover is an error, fixed and never suppressed.
        error += "NewApi"
        abortOnError = true
        checkReleaseBuilds = false
        // Versions are pinned (ADR-0012) and bumped as recorded dependency changes, not on lint's advice.
        disable += setOf("AndroidGradlePluginVersion", "GradleDependency", "NewerVersionAvailable")
    }
}

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    // The libraries the shared modules depend on: JOrbis, for the sources of audio-codec-ogg (ADR-0073, ADR-0126), the
    // sc68 binding, for the sources of audio-codec-sc68 (ADR-0358), the AdPlug binding, for the sources of
    // audio-codec-adplug (ADR-0368), and the libADLMIDI binding, for the sources of audio-codec-adlmidi (ADR-0369;
    // their natives are not needed to lint).
    implementation(libs.jorbis)
    implementation(libs.sc68)
    implementation(libs.adplug)
    implementation(libs.adlmidi)
}

// The Android modules (platform-android, ADR-0110; resources-android and graphics-android, ADR-0116; input-android,
// ADR-0122; audio-android, ADR-0126; launcher-android, ADR-0487), the Android examples (ADR-0114) and the Android showcase, with the shared game
// code of lionengine-showcase (ADR-0145), have their own lint, with NewApi as an error too: it runs with this one, so
// that the documented and CI command :api-lint:lintDebug checks every engine source.
tasks.matching { it.name == "lintDebug" }.configureEach {
    dependsOn(
        ":platform-android:lintDebug",
        ":resources-android:lintDebug",
        ":graphics-android:lintDebug",
        ":input-android:lintDebug",
        ":audio-android:lintDebug",
        ":launcher-android:lintDebug",
        ":examples:lintDebug",
        ":showcase:lintDebug",
    )
}
