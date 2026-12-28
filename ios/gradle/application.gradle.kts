/*
 * Tasks of an iOS application (ADR-0543), applied by its build file after setting in `extra`: iosMainClass, the class
 * with main; iosName, the name of the executable; iosPlist, its property list.
 *
 * - iosDesugar: D8 rewrites the classes of the application and of its libraries at the level of the class library of
 *   RoboVM: records, pattern switches, string concatenation, and the library methods added since;
 * - iosCheck: fails when a class then names a class or a method this class library lacks, on any system;
 * - iosSimulatorApp and iosDeviceApp: compile the application ahead of time and link it, on macOS with Xcode.
 */
val compilerTools: Configuration = configurations.create("iosTools")
dependencies.add(
    "iosTools",
    extensions.getByType<VersionCatalogsExtension>().named("libs").findLibrary("r8").get(),
)

@Suppress("UNCHECKED_CAST")
val robovmHome = rootProject.extra["robovmHome"] as Provider<Directory>
val runtimeJars: FileCollection = files(tasks.named("jar"), configurations.named("runtimeClasspath"))
val desugared: Provider<RegularFile> = layout.buildDirectory.file("ios/classes.jar")
val bindings = listOf("robovm-objc", "robovm-cocoatouch", "robovm-bro-bridge")

/** Level of the class library of RoboVM 3: the one of Android 12 (API 31), from which it comes. */
val libraryLevel = "31"

val iosDesugar = tasks.register<JavaExec>("iosDesugar") {
    description = "Rewrites the classes at the level of the class library of RoboVM."
    inputs.files(runtimeJars)
    outputs.file(desugared)
    classpath = compilerTools
    mainClass = "com.android.tools.r8.D8"
    argumentProviders.add {
        listOf("--release", "--classfile", "--min-api", libraryLevel, "--lib", System.getProperty("java.home")) +
            bindings.flatMap { listOf("--classpath", robovmHome.get().file("lib/$it.jar").asFile.path) } +
            listOf("--output", desugared.get().asFile.path) +
            runtimeJars.files.filter { it.name.endsWith(".jar") }.map { it.path }
    }
    inputs.dir(robovmHome)
}

val iosCheck = tasks.register<JavaExec>("iosCheck") {
    description = "Fails on a reference to a class or a method the class library of RoboVM lacks."
    val report = layout.buildDirectory.file("ios/references.txt")
    inputs.files(iosDesugar)
    inputs.dir(robovmHome)
    outputs.file(report)
    classpath = compilerTools
    mainClass = "com.android.tools.r8.tracereferences.TraceReferences"
    argumentProviders.add {
        listOf("--check") +
            (bindings + "robovm-rt").flatMap { listOf("--lib", robovmHome.get().file("lib/$it.jar").asFile.path) } +
            listOf("--source", desugared.get().asFile.path)
    }
    doLast { report.get().asFile.writeText("No missing reference.\n") }
}

/** The files of the JARs that are not classes, which the application holds as they are. */
val iosResources = tasks.register<Jar>("iosResources") {
    dependsOn(runtimeJars)
    archiveFileName = "resources.jar"
    destinationDirectory = layout.buildDirectory.dir("ios")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    from({ runtimeJars.files.filter { it.name.endsWith(".jar") }.map { zipTree(it) } })
    exclude("**/*.class", "META-INF/**")
}

fun registerApp(task: String, arch: String, options: List<String>) = tasks.register<JavaExec>(task) {
    // The compiler writes the content of the application in the folder it is given.
    val output = layout.buildDirectory.dir("ios/$arch/${project.extra["iosName"]}.app")
    description = "Compiles and links the application for $arch, on macOS."
    dependsOn(iosDesugar, iosCheck, iosResources)
    inputs.files(desugared, iosResources)
    inputs.file(project.extra["iosPlist"] as File)
    outputs.dir(output)
    classpath = files(robovmHome.map { it.file("lib/robovm-dist-compiler.jar") })
    mainClass = "org.robovm.compiler.AppCompiler"
    maxHeapSize = "4g"
    argumentProviders.add {
        listOf(
            "-home", robovmHome.get().asFile.path, "-target", "ios", "-os", "ios", "-arch", arch,
            "-cache", rootProject.layout.buildDirectory.dir("robovm-cache").get().asFile.path,
            "-tmp", layout.buildDirectory.dir("ios/tmp-$arch").get().asFile.path,
            "-d", output.get().asFile.path, "-o", project.extra["iosName"] as String,
            "-plist", (project.extra["iosPlist"] as File).path,
            "-frameworks", "UIKit:OpenGLES:QuartzCore:CoreGraphics:AudioToolbox:AVFoundation:GameController",
            // The delegate of the scene is named by its class at run time only.
            "-forcelinkclasses", "com.b3dgs.lionengine.launcher.ios.*",
        ) + options + listOf(
            "-cp",
            (listOf(desugared.get().asFile, iosResources.get().archiveFile.get().asFile) +
                bindings.map { robovmHome.get().file("lib/$it.jar").asFile }).joinToString(File.pathSeparator),
            project.extra["iosMainClass"] as String,
        )
    }
}

/** The simulator runs the code of the processor of its Mac. */
val simulatorArch = if (System.getProperty("os.arch") == "x86_64") "x86_64-simulator" else "arm64-simulator"

registerApp("iosSimulatorApp", simulatorArch, listOf("-skipsign"))
registerApp("iosDeviceApp", "arm64", providers.gradleProperty("ios.identity").map { listOf("-signidentity", it) }
    .getOrElse(listOf("-skipsign")))
