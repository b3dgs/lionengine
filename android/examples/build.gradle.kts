/*
 * Android examples (ADR-0114, REQ-DOC-001): an application whose activities run the engine examples on an Android
 * device, with the Android platform (platform-android) and the OpenGL ES 2.0 renderer (render-opengl). The scene of an
 * example is the same source as on the desktop: the task sharedExamples copies it from lionengine-examples into the
 * generated sources of this application, so that one game code runs on both platforms. It depends on the engine
 * modules installed in the local Maven repository by `mvn -B install`, like a game. Its lint runs with NewApi as an
 * error, through :api-lint:lintDebug; the CI builds its debug APK.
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

val sharedExamples = tasks.register<SharedExamples>("sharedExamples") {
    sourceRoot.set(repositoryRoot.resolve("lionengine-examples/src/main/java"))
    sources.set(listOf("com/b3dgs/lionengine/examples/render/MovingRectangle.java"))
    output.set(layout.buildDirectory.dir("generated/sharedExamples"))
}

android {
    namespace = "com.b3dgs.lionengine.examples.android"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.b3dgs.lionengine.examples.android"
        minSdk = 21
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
        // ADR-0044: every call above API 21 that desugaring does not cover is an error, fixed and never suppressed.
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
    }
}

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    implementation(project(":platform-android"))
    implementation("com.b3dgs.lionengine:lionengine-runtime:$engineVersion")
}
