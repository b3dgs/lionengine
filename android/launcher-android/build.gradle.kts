/*
 * launcher-android (ADR-0037, ADR-0487): the Android library module of the Android launcher, compiled against
 * android.jar, minimum API 26. It holds GameActivity, the activity a game extends: it creates the platform and its
 * OpenGL ES renderer, the input, the audio backend and the saves from the options of the game, gives them to the game
 * (the launch every front-end shares, in the composition module), and releases everything when it is destroyed. It
 * depends on the other Android modules and on the engine modules installed in the local Maven repository by
 * `mvn -B install`; the Android examples and the Android showcase run on it, the showcase with its device tests. Its
 * lint runs with NewApi as an error, through :api-lint:lintDebug.
 */
plugins {
    alias(libs.plugins.android.library)
}

val engineVersion = gradle.extra["lionengine.version"] as String

android {
    namespace = "com.b3dgs.lionengine.launcher.android"
    compileSdk { version = release(37) { minorApiLevel = 2 } }

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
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
    // What the options and the context of a game name, which an application compiles against.
    api("com.b3dgs.lionengine:lionengine-composition:$engineVersion")
    implementation(project(":platform-android"))
    // The save store, opened on the files folder of the application.
    implementation("com.b3dgs.lionengine:lionengine-resources:$engineVersion")
    implementation(project(":input-android"))
    implementation(project(":audio-android"))
    implementation("com.b3dgs.lionengine:lionengine-render-opengl:$engineVersion")
}
