/*
 * Android examples (ADR-0114, ADR-0116, ADR-0122, ADR-0126, ADR-0146, REQ-DOC-001): an application whose activities
 * run the engine examples on an Android device, with the Android platform (platform-android), the OpenGL ES 2.0
 * renderer (render-opengl), the asset provider (resources-android), the image decoder (graphics-android), the input
 * (input-android), the audio backend (audio-android) and its pause in the background (composition), the application
 * storage (resources-android, ADR-0192) and the activity of a game (launcher-android, ADR-0487). The scene of an example is the same source as on the desktop: the task
 * sharedExamples copies it from lionengine-examples into the generated sources of this application, and the task
 * sharedAssets copies its files, packaged with the classes on the desktop, into the generated assets, so that one game
 * code and one set of files run on both platforms. It depends on the engine modules installed
 * in the local Maven repository by `mvn -B install`, like a game. Its lint runs with NewApi as an error, through
 * :api-lint:lintDebug; the CI builds its debug APK.
 */
plugins {
    alias(libs.plugins.android.application)
}

val engineVersion = gradle.extra["lionengine.version"] as String
val repositoryRoot = gradle.extra["lionengine.repositoryRoot"] as File

/** Copies the shared example sources of lionengine-examples, compiled here at the shared level (Java 21). */
abstract class SharedExamples : DefaultTask() {
    /** The source root of lionengine-examples. */
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sourceRoot: DirectoryProperty

    /** The shared sources, relative to the source root. */
    @get:Input
    abstract val sources: ListProperty<String>

    /** The generated source root. */
    @get:OutputDirectory
    abstract val output: DirectoryProperty

    @TaskAction
    fun copy() {
        val target = output.get().asFile
        target.deleteRecursively()
        for (path in sources.get()) {
            val source = sourceRoot.get().asFile.resolve(path)
            source.copyTo(target.resolve(path), overwrite = true)
        }
    }
}

/**
 * Copies the files of the shared examples, packaged with the classes of lionengine-examples, into the generated assets:
 * each folder becomes an asset folder, read by the asset provider of the example (ADR-0116).
 */
abstract class SharedAssets : DefaultTask() {
    /** The resource root of lionengine-examples. */
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sourceRoot: DirectoryProperty

    /** The shared folders: the name of the asset folder to the folder relative to the resource root. */
    @get:Input
    abstract val folders: MapProperty<String, String>

    /** The generated asset root. */
    @get:OutputDirectory
    abstract val output: DirectoryProperty

    @TaskAction
    fun copy() {
        val target = output.get().asFile
        target.deleteRecursively()
        for ((name, path) in folders.get()) {
            val files = sourceRoot.get().asFile.resolve(path).listFiles { file -> file.isFile }
                ?: throw GradleException("No shared folder $path")
            for (file in files) {
                file.copyTo(target.resolve(name).resolve(file.name), overwrite = true)
            }
        }
    }
}

val sharedExamples = tasks.register<SharedExamples>("sharedExamples") {
    sourceRoot.set(repositoryRoot.resolve("lionengine-examples/src/main/java"))
    sources.set(
        listOf(
            "com/b3dgs/lionengine/examples/render/MovingRectangle.java",
            "com/b3dgs/lionengine/examples/graphics/DesertRun.java",
            "com/b3dgs/lionengine/examples/input/TouchTargets.java",
            "com/b3dgs/lionengine/examples/audio/SoundCheck.java",
            "com/b3dgs/lionengine/examples/resources/SaveStoreExample.java",
        ),
    )
    output.set(layout.buildDirectory.dir("generated/sharedExamples"))
}

val sharedAssets = tasks.register<SharedAssets>("sharedAssets") {
    sourceRoot.set(repositoryRoot.resolve("lionengine-examples/src/main/resources"))
    // The folder DesertRun.FOLDER, with its provenance entry.
    folders.put("desert", "com/b3dgs/lionengine/examples/graphics/desert")
    // The folder SoundCheck.FOLDER, with its provenance entry.
    folders.put("sounds", "com/b3dgs/lionengine/examples/audio/sounds")
    output.set(layout.buildDirectory.dir("generated/sharedAssets"))
}

android {
    namespace = "com.b3dgs.lionengine.examples.android"
    compileSdk { version = release(37) { minorApiLevel = 2 } }

    defaultConfig {
        applicationId = "com.b3dgs.lionengine.examples.android"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = engineVersion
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
        // modules take the version of the aggregator pom.xml, not a catalog entry.
        disable += setOf("AndroidGradlePluginVersion", "GradleDependency", "NewerVersionAvailable", "UseTomlInstead")
    }
}

androidComponents {
    onVariants { variant ->
        variant.sources.java?.addGeneratedSourceDirectory(sharedExamples, SharedExamples::output)
        variant.sources.assets?.addGeneratedSourceDirectory(sharedAssets, SharedAssets::output)
    }
}

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    implementation(project(":platform-android"))
    implementation(project(":resources-android"))
    implementation(project(":graphics-android"))
    implementation(project(":input-android"))
    implementation(project(":audio-android"))
    // ADR-0487: the activity of a game, extended by the examples that are not about the platform.
    implementation(project(":launcher-android"))
    implementation("com.b3dgs.lionengine:lionengine-runtime:$engineVersion")
    implementation("com.b3dgs.lionengine:lionengine-composition:$engineVersion")
    // ADR-0567: the rules of HQ2X, drawn by DisplayModesAndroid.
    implementation("com.b3dgs.lionengine:lionengine-render-hqx:$engineVersion")
    implementation("com.b3dgs.lionengine:lionengine-audio-codec-ogg:$engineVersion")
}
