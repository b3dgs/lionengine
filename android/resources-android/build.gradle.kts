/*
 * resources-android (ADR-0037, ADR-0116): the Android library module of the Android resources, compiled against
 * android.jar, minimum API 26. It holds AssetProvider, the read-only ResourceProvider of the assets packaged in the
 * application (com.b3dgs.lionengine.resources of the resources module), and ApplicationStorage, whose factory gives the
 * FileStorageProvider of resources-file over the private files folder of the application (ADR-0189, ADR-0192). It
 * depends on the engine modules installed in the local Maven repository by `mvn -B install`, like the verification
 * application, whose instrumentation tests run it on an API 26 emulator. Its lint runs with NewApi as an error,
 * through :api-lint:lintDebug.
 */
plugins {
    alias(libs.plugins.android.library)
}

val engineVersion = gradle.extra["lionengine.version"] as String

android {
    namespace = "com.b3dgs.lionengine.resources.android"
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
    api("com.b3dgs.lionengine:lionengine-resources:$engineVersion")
    api("com.b3dgs.lionengine:lionengine-resources-file:$engineVersion")
}
