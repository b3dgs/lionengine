/*
 * DEX verification application (ADR-0012, ADR-0044, REQ-TECH-006, REQ-TECH-007; docs/android-compatibility.md).
 *
 * It depends on the shared modules installed in the local Maven repository (settings.gradle.kts), like a game does,
 * and on the Android modules platform-android, resources-android, graphics-android, input-android,
 * audio-android and launcher-android, with core library desugaring and minimum API 26:
 * - the debug build runs D8 on them, the release build runs R8 with every engine class kept, and the tasks
 *   verifyDebugDex and verifyReleaseDex check that each class of each shared module is in the APK;
 * - the instrumentation tests (src/androidTest, AndroidX Test with JUnit 4, because JUnit 6 Jupiter runs on the JVM
 *   only, ADR-0050) run the shared modules and the Java feature probes on an API 26 emulator
 *   (connectedDebugAndroidTest);
 * - the step benchmark of REQ-ECS-009 (AndroidStepBenchmarkTest, ADR-0117, ADR-0145) runs the scene of the JVM
 *   benchmark, whose sources the task sharedBenchmark copies from the test sources of lionengine-ecs and
 *   lionengine-traits into the generated sources of the instrumentation tests; it runs on the reference device only;
 * - the decoders of audio-codec-sc68 run with the native library of the AAR android of com.b3dgs:sc68 (ADR-0358),
 *   in place of its plain JAR, on the test music that the task sharedSc68Music copies from the test sources of the
 *   module (Sc68Test);
 * - the decoder of audio-codec-adplug runs with the native library of the AAR android of com.b3dgs:adplug
 *   (ADR-0368), in place of its plain JAR, on the test music that the task sharedAdPlugMusic copies from the test
 *   sources of the module (AdPlugTest);
 * - the decoder of audio-codec-adlmidi runs with the native library of the AAR android of com.b3dgs:adlmidi
 *   (ADR-0369), in place of its plain JAR, on the test music that the task sharedAdlMidiMusic copies from the test
 *   sources of the module (AdlMidiTest);
 * - the shaders, the meshes, the textures drawn into and the shadows run on the driver of the device with the panels of
 *   lionengine-examples, whose sources and shader the tasks sharedMaterials and sharedShaders copy
 *   (AndroidMaterialTest, ADR-0581, AndroidShadowTest, ADR-0603).
 * - the decoder of audio-codec-mp3 runs on the files of its JVM tests, assets of the test application (Mp3Test,
 *   ADR-0596).
 */
import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.BuiltArtifactsLoader
import com.android.build.api.variant.HasDeviceTests
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipFile

plugins {
    alias(libs.plugins.android.application)
}

val engineVersion = gradle.extra["lionengine.version"] as String
val repositoryRoot = gradle.extra["lionengine.repositoryRoot"] as File
@Suppress("UNCHECKED_CAST")
val sharedModules = gradle.extra["lionengine.sharedModules"] as List<String>

android {
    namespace = "com.b3dgs.lionengine.android.verification"
    compileSdk { version = release(37) { minorApiLevel = 2 } }

    defaultConfig {
        applicationId = "com.b3dgs.lionengine.android.verification"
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

    buildTypes {
        getByName("release") {
            // R8: shrinking and optimization on, every engine class kept so that all of them are processed.
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    // The files of the tests of audio-codec-mp3, decoded on the device too (Mp3Test, ADR-0596).
    sourceSets.getByName("androidTest") {
        assets.srcDir(repositoryRoot.resolve("lionengine-audio-codec-mp3/src/test/resources"))
    }

    lint {
        // The probes call APIs above API 26 on purpose; the shared code is checked by the api-lint module.
        ignoreTestSources = true
        disable += setOf("AndroidGradlePluginVersion", "GradleDependency", "NewerVersionAvailable")
    }
}

/** The JARs of the shared modules alone, whose classes must all be in the APK. */
val sharedLibraries = configurations.dependencyScope("sharedLibraries")
val sharedJars = configurations.resolvable("sharedJars") {
    extendsFrom(sharedLibraries.get())
    isTransitive = false
}

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    for (module in sharedModules) {
        implementation("com.b3dgs.lionengine:$module:$engineVersion") {
            // The AARs below hold the classes of the plain JARs of the bindings too, with their native libraries.
            exclude(group = "com.b3dgs", module = "sc68")
            exclude(group = "com.b3dgs", module = "adplug")
            exclude(group = "com.b3dgs", module = "adlmidi")
        }
        add(sharedLibraries.name, "com.b3dgs.lionengine:$module:$engineVersion")
    }
    implementation(project(":platform-android"))
    implementation(project(":resources-android"))
    implementation(project(":graphics-android"))
    implementation(project(":input-android"))
    implementation(project(":audio-android"))
    implementation(project(":launcher-android"))
    // The sc68 binding with libsc68.so for each Android ABI, as a game playing sc68 music adds it (ADR-0358).
    implementation(variantOf(libs.sc68) {
        classifier("android")
        artifactType("aar")
    })
    // The AdPlug binding with libadplug.so for each Android ABI, as a game playing AdLib music adds it (ADR-0368).
    implementation(variantOf(libs.adplug) {
        classifier("android")
        artifactType("aar")
    })
    // The libADLMIDI binding with libadlmidi.so for each Android ABI, as a game playing MIDI music adds it (ADR-0369).
    implementation(variantOf(libs.adlmidi) {
        classifier("android")
        artifactType("aar")
    })
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.junit4)
}

/**
 * Checks that an APK holds a DEX class for every class of the shared module JARs (REQ-TECH-006), and writes the
 * count per module.
 */
abstract class VerifyDex : DefaultTask() {
    /** The folder of the APK, as produced by the variant. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val apkFolder: DirectoryProperty

    /** The loader of the APK description of the variant. */
    @get:Internal
    abstract val loader: Property<BuiltArtifactsLoader>

    /** The shared module JARs. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val libraries: ConfigurableFileCollection

    /** The report: one line per shared module. */
    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun verify() {
        val apk = loader.get().load(apkFolder.get())?.elements?.singleOrNull()?.outputFile
            ?: throw GradleException("No single APK in ${apkFolder.get()}")
        val dexed = dexClasses(File(apk))
        val lines = mutableListOf("APK: ${File(apk).name}, ${dexed.size} DEX classes")
        val missing = mutableListOf<String>()
        for (jar in libraries.files.sortedBy { it.name }) {
            val classes = jarClasses(jar)
            val absent = classes.filterNot { it in dexed }
            missing += absent.map { "${jar.name}: $it" }
            lines += "${jar.name}: ${classes.size - absent.size} of ${classes.size} classes in the DEX files"
        }
        report.get().asFile.writeText(lines.joinToString(separator = "\n", postfix = "\n"))
        lines.forEach { logger.lifecycle(it) }
        if (missing.isNotEmpty()) {
            throw GradleException("Classes missing from the DEX files of $apk:\n" + missing.joinToString("\n"))
        }
    }

    /** Returns the type descriptors of the classes of a JAR, package and module descriptors excepted. */
    private fun jarClasses(jar: File): List<String> = ZipFile(jar).use { zip ->
        zip.entries().asSequence()
            .map { it.name }
            .filter { it.endsWith(".class") && !it.startsWith("META-INF/") }
            .filterNot { it.endsWith("package-info.class") || it.endsWith("module-info.class") }
            .map { "L" + it.removeSuffix(".class") + ";" }
            .sorted()
            .toList()
    }

    /** Returns the type descriptors of the classes defined by the DEX files of an APK. */
    private fun dexClasses(apk: File): Set<String> = ZipFile(apk).use { zip ->
        val dexFiles = zip.entries().asSequence().filter { it.name.matches(Regex("classes\\d*\\.dex")) }.toList()
        if (dexFiles.isEmpty()) {
            throw GradleException("No DEX file in $apk")
        }
        dexFiles.flatMap { entry -> zip.getInputStream(entry).use { definedClasses(it.readBytes()) } }.toSet()
    }

    /**
     * Returns the type descriptors of the classes defined by one DEX file (format: source.android.com, "Dalvik
     * executable format": header, string_ids, type_ids, class_defs).
     */
    private fun definedClasses(dex: ByteArray): List<String> {
        if (String(dex, 0, 3, Charsets.US_ASCII) != "dex") {
            throw GradleException("Not a DEX file")
        }
        val buffer = ByteBuffer.wrap(dex).order(ByteOrder.LITTLE_ENDIAN)
        val stringIds = buffer.getInt(0x3C)
        val typeIds = buffer.getInt(0x44)
        val classDefsSize = buffer.getInt(0x60)
        val classDefs = buffer.getInt(0x64)
        return (0 until classDefsSize).map { index ->
            val typeIndex = buffer.getInt(classDefs + index * 32)
            val stringIndex = buffer.getInt(typeIds + typeIndex * 4)
            var start = buffer.getInt(stringIds + stringIndex * 4)
            while (dex[start].toInt() and 0x80 != 0) {
                start++
            }
            start++
            var end = start
            while (dex[end].toInt() != 0) {
                end++
            }
            String(dex, start, end - start, Charsets.UTF_8)
        }
    }
}

/** Copies test sources of the shared modules into the generated sources of the instrumentation tests. */
abstract class SharedTestSources : DefaultTask() {
    /** The source files, in the order of their targets. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    /** The path of each source in the generated root, in the order of the sources. */
    @get:Input
    abstract val targets: ListProperty<String>

    /** The generated source root. */
    @get:OutputDirectory
    abstract val output: DirectoryProperty

    @TaskAction
    fun copy() {
        val target = output.get().asFile
        target.deleteRecursively()
        for ((source, path) in sources.files.zip(targets.get())) {
            source.copyTo(target.resolve(path), overwrite = true)
        }
    }
}

/** The scene and the harness of the JVM step benchmark (StepBenchmarkTest of lionengine-traits, ADR-0079, ADR-0081). */
val sharedBenchmark = tasks.register<SharedTestSources>("sharedBenchmark") {
    val paths = listOf(
        "lionengine-ecs" to "com/b3dgs/lionengine/ecs/StepHarness.java",
        "lionengine-ecs" to "com/b3dgs/lionengine/ecs/PoolProbe.java",
        "lionengine-traits" to "com/b3dgs/lionengine/traits/BenchmarkWorld.java",
    )
    sources.from(paths.map { (module, path) -> repositoryRoot.resolve("$module/src/test/java/$path") })
    targets.set(paths.map { it.second })
    output.set(layout.buildDirectory.dir("generated/sharedBenchmark"))
}

/** The test music of audio-codec-sc68, 68000 code of the engine (Sc68TestMusic, ADR-0358). */
val sharedSc68Music = tasks.register<SharedTestSources>("sharedSc68Music") {
    val path = "com/b3dgs/lionengine/audio/codec/sc68/Sc68TestMusic.java"
    sources.from(repositoryRoot.resolve("lionengine-audio-codec-sc68/src/test/java/$path"))
    targets.set(listOf(path))
    output.set(layout.buildDirectory.dir("generated/sharedSc68Music"))
}

/** The test music of audio-codec-adplug, OPL register values of the engine (AdPlugTestMusic, ADR-0368). */
val sharedAdPlugMusic = tasks.register<SharedTestSources>("sharedAdPlugMusic") {
    val path = "com/b3dgs/lionengine/audio/codec/adplug/AdPlugTestMusic.java"
    sources.from(repositoryRoot.resolve("lionengine-audio-codec-adplug/src/test/java/$path"))
    targets.set(listOf(path))
    output.set(layout.buildDirectory.dir("generated/sharedAdPlugMusic"))
}

/** The test music of audio-codec-adlmidi, MIDI files and a bank of the engine (AdlMidiTestMusic, ADR-0369). */
val sharedAdlMidiMusic = tasks.register<SharedTestSources>("sharedAdlMidiMusic") {
    val path = "com/b3dgs/lionengine/audio/codec/adlmidi/AdlMidiTestMusic.java"
    sources.from(repositoryRoot.resolve("lionengine-audio-codec-adlmidi/src/test/java/$path"))
    targets.set(listOf(path))
    output.set(layout.buildDirectory.dir("generated/sharedAdlMidiMusic"))
}

/** The panels of shaders, meshes, textures drawn into, smooth ones and shadows, from lionengine-examples (ADR-0581,
 * ADR-0603, ADR-0643). */
val sharedMaterials = tasks.register<SharedTestSources>("sharedMaterials") {
    val paths = listOf("DissolveExample", "DissolveShader", "FlagExample", "GroundExample", "MaterialPanel",
                       "MinimapExample")
        .map { "com/b3dgs/lionengine/examples/material/$it.java" } +
        "com/b3dgs/lionengine/examples/render/SmoothPanel.java" +
        "com/b3dgs/lionengine/examples/shadow/ShadowPanel.java"
    sources.from(paths.map { repositoryRoot.resolve("lionengine-examples/src/main/java/$it") })
    targets.set(paths)
    output.set(layout.buildDirectory.dir("generated/sharedMaterials"))
}

/** The shader of this panel. */
val sharedShaders = tasks.register<SharedTestSources>("sharedShaders") {
    val path = "com/b3dgs/lionengine/examples/material/dissolve.frag"
    sources.from(repositoryRoot.resolve("lionengine-examples/src/main/resources/$path"))
    targets.set(listOf(path))
    output.set(layout.buildDirectory.dir("generated/sharedShaders"))
}

androidComponents {
    onVariants { variant ->
        (variant as? HasDeviceTests)?.deviceTests?.values?.forEach { test ->
            test.sources.java?.addGeneratedSourceDirectory(sharedBenchmark, SharedTestSources::output)
            test.sources.java?.addGeneratedSourceDirectory(sharedSc68Music, SharedTestSources::output)
            test.sources.java?.addGeneratedSourceDirectory(sharedAdPlugMusic, SharedTestSources::output)
            test.sources.java?.addGeneratedSourceDirectory(sharedAdlMidiMusic, SharedTestSources::output)
            test.sources.java?.addGeneratedSourceDirectory(sharedMaterials, SharedTestSources::output)
            test.sources.resources?.addGeneratedSourceDirectory(sharedShaders, SharedTestSources::output)
        }
        val name = variant.name.replaceFirstChar { it.uppercase() }
        tasks.register<VerifyDex>("verify${name}Dex") {
            group = "verification"
            description = "Checks that the ${variant.name} APK holds every class of the shared modules."
            apkFolder.set(variant.artifacts.get(SingleArtifact.APK))
            loader.set(variant.artifacts.getBuiltArtifactsLoader())
            libraries.from(sharedJars)
            report.set(layout.buildDirectory.file("reports/dex/${variant.name}.txt"))
        }
    }
}
