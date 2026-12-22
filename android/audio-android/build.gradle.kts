/*
 * audio-android (ADR-0022, ADR-0033, ADR-0037, ADR-0126): the Android library module of the Android audio backend,
 * compiled against android.jar, minimum API 26. It holds AndroidAudioBackend, the AudioBackend that mixes its voices
 * with the software mixer of audio-mixer into one streaming AudioTrack, on its own thread, and holds the audio focus of
 * the application while its output plays. It depends on the engine modules installed in the local Maven repository by
 * `mvn -B install`, like the verification application, whose instrumentation tests run it on an API 26 emulator. Its
 * plain-Java parts (the mixing thread, the output pause combined with the audio focus, the close) are tested on the JVM
 * by its unit tests, JUnit 6 at the version of the aggregator pom.xml (ADR-0050), with the AudioBackendContract suite
 * of the audio-api test JAR, on a fake device: :audio-android:testDebugUnitTest. Its lint runs with NewApi as an
 * error, through :api-lint:lintDebug.
 */
plugins {
    alias(libs.plugins.android.library)
}

val engineVersion = gradle.extra["lionengine.version"] as String
val junitVersion = gradle.extra["lionengine.junitVersion"] as String

android {
    namespace = "com.b3dgs.lionengine.audio.android"
    compileSdk { version = release(37) { minorApiLevel = 2 } }

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    testOptions {
        unitTests.all {
            it.useJUnitPlatform()
        }
    }

    lint {
        // ADR-0044, ADR-0162: every call above API 26 that desugaring does not cover is an error, fixed and never suppressed.
        error += "NewApi"
        abortOnError = true
        checkReleaseBuilds = false
        // Versions are pinned (ADR-0012) and bumped as recorded dependency changes, not on lint's advice; the engine
        // modules take the version of the aggregator pom.xml, as in the verification application, not a catalog entry.
        disable += setOf("AndroidGradlePluginVersion", "GradleDependency", "NewerVersionAvailable", "UseTomlInstead")
    }
}

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    api("com.b3dgs.lionengine:lionengine-audio-api:$engineVersion")
    // ADR-0126: the software mixer shared with audio-javasound. Part of the API of this module since ADR-0464:
    // AndroidAudioBackend extends its MixedBackend, which an application compiles against.
    api("com.b3dgs.lionengine:lionengine-audio-mixer:$engineVersion")
    // The JVM tests of the plain-Java parts, on the contract suite of the audio-api test JAR and the manual output of
    // the audio-mixer test JAR (ADR-0045, ADR-0050).
    testImplementation(platform("org.junit:junit-bom:$junitVersion"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation("com.b3dgs.lionengine:lionengine-audio-api:$engineVersion:tests")
    testImplementation("com.b3dgs.lionengine:lionengine-audio-mixer:$engineVersion:tests")
    testImplementation("com.b3dgs.lionengine:lionengine-core:$engineVersion:tests")
}
