/*
 * platform-android (ADR-0037, ADR-0039 section 11, ADR-0110, ADR-0114): the Android library module of the Android
 * frontend, compiled against android.jar, minimum API 21. It holds the platform object AndroidPlatform (a GLSurfaceView
 * with an OpenGL ES 2.0 context, the loop on its GL thread, the lifecycle of the activity), the GL binding of the
 * GlContext capability of render-opengl, the log sink, and the Wi-Fi multicast lock capability
 * (com.b3dgs.lionengine.platform.MulticastLock of platform-api). It depends on the engine modules installed in the local
 * Maven repository by `mvn -B install`, like the verification application, whose instrumentation tests run it on an
 * API 21 emulator. Its lint runs with NewApi as an error, through :api-lint:lintDebug.
 */
plugins {
    alias(libs.plugins.android.library)
}

val engineVersion = gradle.extra["lionengine.version"] as String

android {
    namespace = "com.b3dgs.lionengine.platform.android"
    compileSdk = 37

    defaultConfig {
        minSdk = 21
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    lint {
        // ADR-0044: every call above API 21 that desugaring does not cover is an error, fixed and never suppressed.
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
    api("com.b3dgs.lionengine:lionengine-platform-api:$engineVersion")
    // ADR-0114: the GlContext capability and its Gl binding are types of render-opengl.
    api("com.b3dgs.lionengine:lionengine-render-opengl:$engineVersion")
}
