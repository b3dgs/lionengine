/*
 * platform-android (ADR-0037, ADR-0039 section 11, ADR-0110, ADR-0114): the Android library module of the Android
 * frontend, compiled against android.jar, minimum API 26. It holds the platform object AndroidPlatform (a GLSurfaceView
 * with an OpenGL ES 2.0 context, the loop on its GL thread, the lifecycle of the activity), the GL binding of the
 * GlContext capability of render-opengl, the log sink, and the Wi-Fi multicast lock capability
 * (com.b3dgs.lionengine.platform.MulticastLock of platform-api). It depends on the engine modules installed in the local
 * Maven repository by `mvn -B install`, like the verification application, whose instrumentation tests run it on an
 * API 26 emulator. Its plain-Java parts (the display modes, the insets and the display state, ADR-0144, and the hardware
 * keyboard on the HardwareKeyboardContract suite of the platform-api test JAR, ADR-0293) are tested on the JVM by its
 * unit tests, JUnit 6 at the version of the aggregator pom.xml (ADR-0050): :platform-android:testDebugUnitTest. Its lint runs with NewApi as an error, through :api-lint:lintDebug.
 */
plugins {
    alias(libs.plugins.android.library)
}

val engineVersion = gradle.extra["lionengine.version"] as String
val junitVersion = gradle.extra["lionengine.junitVersion"] as String

android {
    namespace = "com.b3dgs.lionengine.platform.android"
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
    api("com.b3dgs.lionengine:lionengine-platform-api:$engineVersion")
    // ADR-0114: the GlContext capability and its Gl binding are types of render-opengl.
    api("com.b3dgs.lionengine:lionengine-render-opengl:$engineVersion")
    // ADR-0144: the JVM tests of the plain-Java parts of the display.
    testImplementation(platform("org.junit:junit-bom:$junitVersion"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    // ADR-0293: the HardwareKeyboardContract suite of the platform-api test JAR, whose allocation rule measures with
    // AllocationMeasure of the core test JAR. Gradle does not resolve the test-jar dependencies of a POM: both are
    // declared.
    testImplementation("com.b3dgs.lionengine:lionengine-platform-api:$engineVersion:tests")
    testImplementation("com.b3dgs.lionengine:lionengine-core:$engineVersion:tests")
}
