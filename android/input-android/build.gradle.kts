/*
 * input-android (ADR-0033, ADR-0035, ADR-0037, ADR-0122): the Android library module of the Android input, compiled
 * against android.jar, minimum API 26. It holds AndroidInput, the InputDevice of the keys and touches of the surface of
 * AndroidPlatform, with one device per gamepad slot (hot-plug through InputManager), fed by the input listener hook of
 * platform-android. It depends on the engine modules installed in the local Maven repository by `mvn -B install`, like
 * the verification application, whose instrumentation tests run it on an API 26 emulator. Its plain-Java parts (the
 * tables of codes, the touch pointers, the gamepad slots and the routing of the events) are tested on the JVM by its
 * unit tests, JUnit 6 at the version of the aggregator pom.xml (ADR-0050), with the InputDeviceContract suite of the
 * input-api test JAR: :input-android:testDebugUnitTest. Its lint runs with NewApi as an error, through
 * :api-lint:lintDebug.
 */
plugins {
    alias(libs.plugins.android.library)
}

val engineVersion = gradle.extra["lionengine.version"] as String
val junitVersion = gradle.extra["lionengine.junitVersion"] as String

android {
    namespace = "com.b3dgs.lionengine.input.android"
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
    api("com.b3dgs.lionengine:lionengine-input-api:$engineVersion")
    // ADR-0122: the input listener hook of AndroidPlatform, as input-awt depends on platform-awt.
    api(project(":platform-android"))
    // The JVM tests of the plain-Java parts, on the contract suite of the input-api test JAR (ADR-0045, ADR-0050).
    testImplementation(platform("org.junit:junit-bom:$junitVersion"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation("com.b3dgs.lionengine:lionengine-input-api:$engineVersion:tests")
    testImplementation("com.b3dgs.lionengine:lionengine-core:$engineVersion:tests")
    // The game loop and the controllable clock of runtime, through the headless kit (ADR-0045, rule 4: runtime is not
    // in the main closure of this module). Gradle does not resolve the test-jar dependencies of a POM: the runtime test
    // JAR that test-support brings is declared here as well.
    testImplementation("com.b3dgs.lionengine:lionengine-test-support:$engineVersion")
    testImplementation("com.b3dgs.lionengine:lionengine-runtime:$engineVersion:tests")
}
