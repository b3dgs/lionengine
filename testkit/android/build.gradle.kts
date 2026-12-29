/*
 * testkit: the hardware test for a phone (testkit/README.txt), the shared program of testkit/src and the scenes of
 * lionengine-examples it shows.
 */
plugins {
    alias(libs.plugins.android.application)
}

val engineVersion = gradle.extra["lionengine.version"] as String
val repositoryRoot = gradle.extra["lionengine.repositoryRoot"] as File

/** Copies the shared sources, then the files they read from the class path. */
abstract class Shared : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val files: ConfigurableFileCollection

    @get:Internal
    abstract val roots: ListProperty<File>

    @get:OutputDirectory
    abstract val output: DirectoryProperty

    @TaskAction
    fun copy() {
        val target = output.get().asFile
        target.deleteRecursively()
        for (file in files.files) {
            val root = roots.get().first { file.startsWith(it) }
            file.copyTo(target.resolve(file.relativeTo(root)), overwrite = true)
        }
    }
}

val kit = repositoryRoot.resolve("testkit/src")
val examples = repositoryRoot.resolve("lionengine-examples/src/main/java")
val resources = repositoryRoot.resolve("lionengine-examples/src/main/resources")

val sharedSources = tasks.register<Shared>("sharedSources") {
    roots.set(listOf(kit, examples))
    files.from(fileTree(kit), fileTree(examples) {
        include("com/b3dgs/lionengine/examples/material/*.java", "com/b3dgs/lionengine/examples/shadow/*.java")
    })
    output.set(layout.buildDirectory.dir("generated/sharedSources"))
}

val sharedFiles = tasks.register<Shared>("sharedFiles") {
    roots.set(listOf(resources))
    files.from(fileTree(resources) {
        include(
            "com/b3dgs/lionengine/examples/material/**",
            "com/b3dgs/lionengine/examples/shadow/**",
            "com/b3dgs/lionengine/examples/ui/desktop/menu/**",
            "com/b3dgs/lionengine/examples/graphics/fonts/proportional.*",
            "com/b3dgs/lionengine/examples/audio/sounds/chime.wav",
        )
    })
    output.set(layout.buildDirectory.dir("generated/sharedFiles"))
}

android {
    namespace = "com.b3dgs.lionengine.testkit"
    compileSdk { version = release(37) { minorApiLevel = 2 } }
    defaultConfig {
        applicationId = "com.b3dgs.lionengine.testkit"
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
}

androidComponents {
    onVariants { variant ->
        variant.sources.java?.addGeneratedSourceDirectory(sharedSources, Shared::output)
        variant.sources.resources?.addGeneratedSourceDirectory(sharedFiles, Shared::output)
    }
}

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    implementation(project(":launcher-android"))
    implementation(project(":platform-android"))
    implementation(project(":graphics-android"))
    for (module in listOf("composition", "ui", "tilemap", "graphics", "audio-api", "input-api", "render-api")) {
        implementation("com.b3dgs.lionengine:lionengine-$module:$engineVersion")
    }
}
