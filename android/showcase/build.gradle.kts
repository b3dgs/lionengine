/*
 * Android showcase (ADR-0145, ADR-0148, ADR-0184, ADR-0290, REQ-DOC-001): an application whose activities run the
 * showcase games Neon Rally, Pearl Puff, Fox Hop, Star Moth, Grim Hollow and Bog and Bone on an Android device, played
 * by touch, keys or gamepads, with the Android platform (platform-android), the OpenGL ES 2.0 renderer (render-opengl),
 * the asset provider (resources-android), the input (input-android) and the audio backend (audio-android). The game code is the same
 * source as on the desktop: the task sharedShowcase copies the sources of lionengine-showcase, its desktop launchers
 * excepted, into the generated sources of this application, compiled here at the shared level (Java 21), and the task
 * showcaseAssets copies the files of each game, packaged with the classes on the desktop, into the generated assets,
 * one asset folder per game. The application depends on the engine modules installed in the local Maven repository by
 * `mvn -B install`, like a game. Its lint runs with NewApi as an error, through
 * :api-lint:lintDebug; the CI builds its debug APK and runs its device tests on the API 26 emulator.
 */
plugins {
    alias(libs.plugins.android.application)
}

val engineVersion = gradle.extra["lionengine.version"] as String
val repositoryRoot = gradle.extra["lionengine.repositoryRoot"] as File

/**
 * Copies the shared sources of lionengine-showcase, its desktop launchers excepted, and checks that no copied source
 * names a desktop package: the game code must run on both platforms unchanged.
 */
abstract class SharedShowcase : DefaultTask() {
    /** The source root of lionengine-showcase. */
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sourceRoot: DirectoryProperty

    /** The desktop sources left out, relative to the source root. */
    @get:Input
    abstract val desktop: ListProperty<String>

    /** The packages a shared source must not import: the desktop frontends. */
    @get:Input
    abstract val forbidden: ListProperty<String>

    /** The generated source root. */
    @get:OutputDirectory
    abstract val output: DirectoryProperty

    @TaskAction
    fun copy() {
        val root = sourceRoot.get().asFile
        val target = output.get().asFile
        target.deleteRecursively()
        val left = desktop.get().toSet()
        val missing = left.filterNot { root.resolve(it).isFile }
        if (missing.isNotEmpty()) {
            throw GradleException("Desktop sources not found, update the list: $missing")
        }
        val coupled = mutableListOf<String>()
        root.walkTopDown().filter { it.isFile && it.name.endsWith(".java") }.forEach { source ->
            val path = source.relativeTo(root).invariantSeparatorsPath
            if (path !in left) {
                val imports = source.readLines().filter { it.startsWith("import ") }
                coupled += imports.filter { line -> forbidden.get().any { line.contains(it) } }.map { "$path: $it" }
                source.copyTo(target.resolve(path), overwrite = true)
            }
        }
        if (coupled.isNotEmpty()) {
            throw GradleException("Shared showcase sources import a desktop package:\n" + coupled.joinToString("\n"))
        }
    }
}

/**
 * Copies the files of each game, packaged with the classes of lionengine-showcase, into the generated assets: the
 * folder of a game becomes an asset folder with its sub-folders, read by the asset provider of its activity, and the
 * common folder the asset folder of the files shared by every game, read by its second provider.
 */
abstract class ShowcaseAssets : DefaultTask() {
    /** The resource root of lionengine-showcase. */
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sourceRoot: DirectoryProperty

    /** The games: the name of the asset folder to the folder relative to the resource root. */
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
            val folder = sourceRoot.get().asFile.resolve(path)
            if (!folder.isDirectory) {
                throw GradleException("No game folder $path")
            }
            folder.copyRecursively(target.resolve(name), overwrite = true)
        }
    }
}

val sharedShowcase = tasks.register<SharedShowcase>("sharedShowcase") {
    sourceRoot.set(repositoryRoot.resolve("lionengine-showcase/src/main/java"))
    desktop.set(
        listOf(
            "com/b3dgs/lionengine/showcase/DesktopLauncher.java",
            "com/b3dgs/lionengine/showcase/AwtDesktop.java",
            "com/b3dgs/lionengine/showcase/LwjglDesktop.java",
            // ADR-0215: the debug overlay of the Fox Hop development build, with its allocation counter of the JDK.
            "com/b3dgs/lionengine/showcase/JdkAllocationCounter.java",
            "com/b3dgs/lionengine/showcase/meadow/DebugProbe.java",
            "com/b3dgs/lionengine/showcase/rally/NeonRally.java",
            "com/b3dgs/lionengine/showcase/reef/PearlPuff.java",
            "com/b3dgs/lionengine/showcase/meadow/FoxHop.java",
            "com/b3dgs/lionengine/showcase/nebula/StarMoth.java",
            "com/b3dgs/lionengine/showcase/hollow/GrimHollow.java",
            "com/b3dgs/lionengine/showcase/bog/BogAndBone.java",
            // ADR-0304: the depth demo has no activity; its shared sources are compiled with the others.
            "com/b3dgs/lionengine/showcase/colonnade/MoonlitColonnade.java",
        ),
    )
    forbidden.set(
        listOf(
            "java.awt",
            "javax.",
            ".platform.awt",
            ".platform.lwjgl",
            ".render.awt",
            ".input.awt",
            ".input.glfw",
            ".input.sdl",
            ".audio.javasound",
            "org.lwjgl",
        ),
    )
    output.set(layout.buildDirectory.dir("generated/sharedShowcase"))
}

val showcaseAssets = tasks.register<ShowcaseAssets>("showcaseAssets") {
    sourceRoot.set(repositoryRoot.resolve("lionengine-showcase/src/main/resources"))
    // The folders of ShowcaseActivity.RALLY, REEF, MEADOW, NEBULA, HOLLOW and COMMON and of BogAndBoneAndroid.BOG, with
    // their provenance entries.
    folders.put("rally", "com/b3dgs/lionengine/showcase/rally")
    folders.put("reef", "com/b3dgs/lionengine/showcase/reef")
    folders.put("meadow", "com/b3dgs/lionengine/showcase/meadow")
    folders.put("nebula", "com/b3dgs/lionengine/showcase/nebula")
    folders.put("hollow", "com/b3dgs/lionengine/showcase/hollow")
    folders.put("bog", "com/b3dgs/lionengine/showcase/bog")
    folders.put("common", "com/b3dgs/lionengine/showcase/common")
    output.set(layout.buildDirectory.dir("generated/showcaseAssets"))
}

android {
    namespace = "com.b3dgs.lionengine.showcase.android"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.b3dgs.lionengine.showcase.android"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = engineVersion
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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
        variant.sources.java?.addGeneratedSourceDirectory(sharedShowcase, SharedShowcase::output)
        variant.sources.assets?.addGeneratedSourceDirectory(showcaseAssets, ShowcaseAssets::output)
    }
}

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    implementation(project(":platform-android"))
    implementation(project(":resources-android"))
    implementation(project(":input-android"))
    implementation(project(":audio-android"))
    val gameModules = listOf(
        "runtime",
        "graphics",
        "ecs",
        "physics",
        "dynamics",
        "traits",
        "tilemap",
        "pathfinding",
        "camera",
        "inventory",
        "inventory-ui",
        "ui",
        "audio-codec-ogg",
        "composition",
        "network",
        "multiplayer",
    )
    for (module in gameModules) {
        implementation("com.b3dgs.lionengine:lionengine-$module:$engineVersion")
    }
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.junit4)
}
