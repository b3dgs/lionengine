/*
 * Common part of the web modules (ADR-0545): Java 21, the browser API of TeaVM on the compile class path, and JUnit 6 at
 * the version of the aggregator for the plain-Java parts.
 *
 * An application applies the plugin org.teavm, and gives its main class and its title (extra properties webMainClass and
 * webTitle). It then has the task webPage, which writes its page in build/web, a folder any static server gives:
 * - index.html and loader.js, of gradle/page;
 * - game.wasm with its runtime, and game.js, the same game for a browser without the garbage collection of WebAssembly;
 * - assets, the files of src/main/assets and of the task webAssets, each folder with its index files.txt.
 */
import org.teavm.gradle.api.OptimizationLevel
import org.teavm.gradle.api.TeaVMExtension

plugins {
    alias(libs.plugins.teavm) apply false
}

val browser = listOf(libs.teavm.jso, libs.teavm.jso.apis)

subprojects {
    apply(plugin = "java-library")

    val junitVersion = gradle.extra["lionengine.junitVersion"] as String

    extensions.configure<JavaPluginExtension> {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    tasks.withType<JavaCompile>().configureEach {
        options.release = 21
        options.encoding = "UTF-8"
        options.compilerArgs.addAll(listOf("-proc:none", "-Xlint:all,-classfile", "-Werror"))
    }
    tasks.withType<Test>().configureEach {
        useJUnitPlatform()
    }
    dependencies {
        browser.forEach { "implementation"(it) }
        "testImplementation"(platform("org.junit:junit-bom:$junitVersion"))
        "testImplementation"("org.junit.jupiter:junit-jupiter")
        "testRuntimeOnly"("org.junit.platform:junit-platform-launcher")
    }

    plugins.withId("org.teavm") {
        val application = extra
        val teavm = extensions.getByType<TeaVMExtension>()
        dependencies {
            "implementation"(project(":classlib-web"))
        }
        // Every kind of code runs in Java threads: the loop waits for the frames, a file for the server.
        teavm.all {
            mainClass = provider { application["webMainClass"] as String }
            asyncEnabled = true
            optimization = OptimizationLevel.AGGRESSIVE
            outOfProcess = false
        }
        teavm.js {
            targetFileName = "game.js"
            obfuscated = true
        }
        teavm.wasmGC {
            targetFileName = "game.wasm"
            obfuscated = true
            copyRuntime = true
            // The memory of the direct buffers, in megabytes, reserved at the start: TeaVM does not see that a browser,
            // that of a phone for example, refuses to extend it, and the game stops there.
            minDirectBuffersSize = 64
            maxDirectBuffersSize = 256
        }

        val assets = tasks.register<Sync>("webAssets") {
            description = "Gathers the files of the page and lists them."
            from("src/main/assets")
            into(layout.buildDirectory.dir("web-assets"))
            includeEmptyDirs = false
            // One index in each folder, of the files under it: a game opens the whole or one folder.
            doLast {
                val files = destinationDir.walkTopDown().filter { it.isFile }.toList()
                destinationDir.walkTopDown().filter { it.isDirectory }.toList().forEach { folder ->
                    val paths = files.filter { it.startsWith(folder) }.map { it.relativeTo(folder).invariantSeparatorsPath }
                    folder.resolve("files.txt").writeText(paths.sorted().joinToString("") { it + "\n" })
                }
            }
        }
        tasks.register<Sync>("webPage") {
            group = "build"
            description = "Writes the page of the application in build/web."
            val title = provider { application["webTitle"] as String }
            inputs.property("title", title)
            from(rootProject.file("gradle/page")) {
                filesMatching("index.html") {
                    filter { it.replace("@title@", title.get()) }
                }
            }
            from(tasks.named("generateJavaScript"))
            from(tasks.named("generateWasmGC"))
            // Written in the folder of the task before.
            dependsOn("copyWasmGCRuntime")
            from(assets) {
                into("assets")
            }
            into(layout.buildDirectory.dir("web"))
            includeEmptyDirs = false
        }
    }
}
