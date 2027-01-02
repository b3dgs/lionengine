/*
 * Android showcase (ADR-0145, ADR-0148, ADR-0184, ADR-0290, ADR-0455, ADR-0504, REQ-DOC-001): an application whose
 * activities run the showcase games Neon Rally, Pearl Puff, Fox Hop, Star Moth, Grim Hollow, Bog and Bone, Copper Coast,
 * Crimson Fell and Windfall Ridge, and the technical demos (ADR-0642), on an Android device, played by touch, keys or
 * gamepads, with the Android platform
 * (platform-android), the OpenGL ES 2.0 renderer (render-opengl), the asset provider (resources-android), the input
 * (input-android) and the audio backend (audio-android), launched by the activity of launcher-android (ADR-0487). The
 * game code is the same source as on the desktop: the task sharedShowcase copies the sources of lionengine-showcase,
 * its desktop launchers excepted, into the generated sources of this application, compiled here at the shared level
 * (Java 21), and the task showcaseAssets copies the files of each game, packaged with the classes on the desktop, into
 * the generated assets, one asset folder per game. The application depends on the engine modules installed in the local
 * Maven repository by `mvn -B install`, like a game. Its lint runs with NewApi as an error, through
 * :api-lint:lintDebug; the CI builds its debug APK and runs its device tests on the API 26 emulator.
 *
 * ADR-0310: the Gradle property `showcase.game` (rally, reef, meadow, nebula, hollow, bog, coast, fell, ridge or
 * demos) builds an application of one game instead, for the manual workflow showcase-android.yml: its own application
 * id (the suffix of the game) and label, the launcher activity of that game only (the others are disabled in the manifest) and the asset
 * folders of that game and of the common files only. Without the property the application holds the ten games, as
 * above.
 *
 * In-game editor (in-game-editor.md, "Development and release builds", ADR-0335 decision 3): the Gradle property
 * `showcase.develop=true` makes a development build, which sets the meta-data `com.b3dgs.lionengine.showcase.develop`
 * of the manifest to true; Fox Hop reads it and creates its in-game editor (edit-live, touch front-end) for true only.
 * Without the property the meta-data is false and no game holds an editor; the packaging workflow of ADR-0310 sets
 * none.
 *
 * Desktop editor attached (editor-attachment.md, "In the game", ADR-0407): the same property adds the source folder of
 * the session of the desktop editor and the module edit-session; without it the application links neither, which the
 * task check<Variant>EditSession, run before each variant is built, verifies (ADR-0408).
 */
plugins {
    alias(libs.plugins.android.application)
}

val engineVersion = gradle.extra["lionengine.version"] as String

/** A game of the application: its launcher label, the same as its activity in the manifest. */
data class ShowcaseGame(val label: String)

/** The games of the application by their asset folder, the value of the property `showcase.game` (ADR-0310). */
val showcaseGames = linkedMapOf(
    "rally" to ShowcaseGame("Neon Rally"),
    "reef" to ShowcaseGame("Pearl Puff"),
    "meadow" to ShowcaseGame("Fox Hop"),
    "nebula" to ShowcaseGame("Star Moth"),
    "hollow" to ShowcaseGame("Grim Hollow"),
    "bog" to ShowcaseGame("Bog and Bone"),
    "coast" to ShowcaseGame("Copper Coast"),
    "fell" to ShowcaseGame("Crimson Fell"),
    "ridge" to ShowcaseGame("Windfall Ridge"),
    "demos" to ShowcaseGame("Tech Demos"),
)

/** The game of a one-game application, `null` for the application of the ten games. */
val singleGame = (findProperty("showcase.game") as String?)?.trim()?.takeIf { it.isNotEmpty() }?.also {
    if (it !in showcaseGames) {
        throw GradleException("Unknown showcase.game '$it', expected one of ${showcaseGames.keys}")
    }
}
/** `true` for a development build with the in-game editor of Fox Hop: the property `showcase.develop` is `true`. */
val develop = (findProperty("showcase.develop") as String?)?.trim().toBoolean()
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

/**
 * Fails when an application built without the property `showcase.develop` has lionengine-edit-session among the
 * components of its runtime class path (editor-attachment.md, "Release builds", ADR-0408): only a development build
 * links the session of the desktop editor. Run before each variant is built.
 */
abstract class SessionCheck : DefaultTask() {
    /** The components of the runtime class path of the variant, as `group:module:version` or `project :name`. */
    @get:Input
    abstract val components: ListProperty<String>

    /** `true` for a development build, which may link the session. */
    @get:Input
    abstract val development: Property<Boolean>

    @TaskAction
    fun check() {
        val linked = components.get().filter { it.contains(":lionengine-edit-session:") }
        if (!development.get() && linked.isNotEmpty()) {
            throw GradleException(
                "A build without showcase.develop=true must not link the session of the desktop editor: $linked",
            )
        }
    }
}

val sharedShowcase = tasks.register<SharedShowcase>("sharedShowcase") {
    sourceRoot.set(repositoryRoot.resolve("lionengine-showcase/src/main/java"))
    desktop.set(
        listOf(
            "com/b3dgs/lionengine/showcase/DesktopLauncher.java",
            // ADR-0215: the debug overlay of the Fox Hop development build, with its allocation counter of the JDK.
            "com/b3dgs/lionengine/showcase/JdkAllocationCounter.java",
            "com/b3dgs/lionengine/showcase/meadow/app/DebugProbe.java",
            "com/b3dgs/lionengine/showcase/rally/app/NeonRally.java",
            "com/b3dgs/lionengine/showcase/reef/app/PearlPuff.java",
            "com/b3dgs/lionengine/showcase/meadow/app/FoxHop.java",
            // ADR-0406: the session of the desktop editor over UDP on 127.0.0.1, desktop only (edit-session).
            "com/b3dgs/lionengine/showcase/meadow/app/DesktopAttach.java",
            "com/b3dgs/lionengine/showcase/nebula/app/StarMoth.java",
            "com/b3dgs/lionengine/showcase/hollow/app/GrimHollow.java",
            "com/b3dgs/lionengine/showcase/bog/app/BogAndBone.java",
            "com/b3dgs/lionengine/showcase/coast/app/CopperCoast.java",
            "com/b3dgs/lionengine/showcase/fell/app/CrimsonFell.java",
            "com/b3dgs/lionengine/showcase/ridge/app/WindfallRidge.java",
            // ADR-0634: the launcher of the games is a program of the desktop and of the web page.
            "com/b3dgs/lionengine/showcase/launcher/app/DesktopBrowser.java",
            "com/b3dgs/lionengine/showcase/launcher/app/DesktopGames.java",
            "com/b3dgs/lionengine/showcase/launcher/app/ShowcaseLauncher.java",
            "com/b3dgs/lionengine/showcase/demos/app/TechDemos.java",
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
            ".launcher.awt",
            ".launcher.lwjgl",
            ".launcher.desktop",
            "org.lwjgl",
        ),
    )
    output.set(layout.buildDirectory.dir("generated/sharedShowcase"))
}

val showcaseAssets = tasks.register<ShowcaseAssets>("showcaseAssets") {
    sourceRoot.set(repositoryRoot.resolve("lionengine-showcase/src/main/resources"))
    // The folders of ShowcaseActivity.RALLY, REEF, MEADOW, NEBULA, HOLLOW, COAST, FELL, RIDGE, DEMOS and COMMON and of
    // BogAndBoneAndroid.BOG, with their provenance entries.
    // ADR-0310: a one-game application keeps the folder of its game and the common folder only.
    for (game in showcaseGames.keys) {
        if (singleGame == null || singleGame == game) {
            folders.put(game, "com/b3dgs/lionengine/showcase/$game")
        }
    }
    folders.put("common", "com/b3dgs/lionengine/showcase/common")
    output.set(layout.buildDirectory.dir("generated/showcaseAssets"))
}

android {
    namespace = "com.b3dgs.lionengine.showcase.android"
    compileSdk { version = release(37) { minorApiLevel = 2 } }

    defaultConfig {
        applicationId = "com.b3dgs.lionengine.showcase.android"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = engineVersion
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // ADR-0310: the label of the application and the activities it enables, all ten without showcase.game.
        manifestPlaceholders["showcaseLabel"] = singleGame?.let { showcaseGames.getValue(it).label } ?: "LionEngine showcase"
        for (game in showcaseGames.keys) {
            manifestPlaceholders["${game}Enabled"] = (singleGame == null || singleGame == game).toString()
        }
        // in-game-editor.md, "Development and release builds": the meta-data of the manifest the activity of Fox Hop
        // reads.
        manifestPlaceholders["showcaseDevelop"] = develop.toString()
        if (singleGame != null) {
            applicationIdSuffix = ".$singleGame"
        }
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

/*
 * editor-attachment.md, "In the game" (ADR-0407): the session of the desktop editor. A development build compiles the
 * folder src/develop/java, whose EditorSessions starts the session (edit-session, UDP and TCP on port 19890), and its
 * device tests of src/androidTestDevelop/java; any other build compiles src/standard/java, whose EditorSessions starts
 * none, and links no class of edit-session.
 */
android.sourceSets.getByName("main").java.srcDir(if (develop) "src/develop/java" else "src/standard/java")
if (develop) {
    android.sourceSets.getByName("androidTest").java.srcDir("src/androidTestDevelop/java")
}

androidComponents {
    onVariants { variant ->
        val name = variant.name.replaceFirstChar { it.uppercase() }
        val sessionCheck = tasks.register<SessionCheck>("check${name}EditSession") {
            components.set(
                variant.runtimeConfiguration.incoming.resolutionResult.rootComponent.map { root ->
                    val found = linkedSetOf<String>()
                    val pending = ArrayDeque(listOf(root))
                    while (pending.isNotEmpty()) {
                        for (edge in pending.removeFirst().dependencies) {
                            val next = (edge as? ResolvedDependencyResult)?.selected ?: continue
                            if (found.add(next.id.displayName)) {
                                pending.add(next)
                            }
                        }
                    }
                    found.toList()
                },
            )
            development.set(develop)
        }
        tasks.matching { it.name == "pre${name}Build" }.configureEach { dependsOn(sessionCheck) }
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
    // ADR-0487: the activity of a game, extended by the activities of the showcase.
    implementation(project(":launcher-android"))
    val gameModules = listOf(
        "runtime",
        "graphics",
        "scenery",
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
        "audio-codec-mp3",
        "composition",
        "network",
        "multiplayer",
        // in-game-editor.md, "Development and release builds": the in-game editor of Fox Hop, linked in every build,
        // created for a development one.
        "edit",
        "edit-live",
        // ADR-0642: the developer view of the technical demos.
        "debug",
    )
    for (module in gameModules) {
        implementation("com.b3dgs.lionengine:lionengine-$module:$engineVersion")
    }
    if (develop) {
        // editor-attachment.md, "In the game" (ADR-0407): the session of the desktop editor, in a development build
        // only.
        implementation("com.b3dgs.lionengine:lionengine-edit-session:$engineVersion")
    }
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.junit4)
}
