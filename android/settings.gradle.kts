/*
 * Android/DEX verification build (ADR-0012, ADR-0044, docs/features/build-skeleton.md, "The Android build",
 * docs/android-compatibility.md).
 *
 * It consumes the shared modules installed in the local Maven repository by `mvn -B install` (run from the
 * repository root first) and proves that they dex and run on API 26:
 * - api-lint: compiles the shared modules' sources against android.jar and runs the lint check NewApi as an error;
 * - platform-android: the Android library module of the Android frontend (ADR-0037): the platform object with its
 *   OpenGL ES 2.0 surface (ADR-0114) and the Wi-Fi multicast lock capability (ADR-0110);
 * - resources-android and graphics-android: the Android library modules of the asset provider and of the image decoder
 *   over BitmapFactory (ADR-0116);
 * - input-android: the Android library module of the keys, touches and gamepads of the Android platform (ADR-0122),
 *   whose plain-Java parts are tested on the JVM by its unit tests (JUnit 6 at the version of the aggregator, ADR-0050);
 * - audio-android: the Android library module of the audio backend over an AudioTrack with the shared software mixer
 *   (ADR-0126), whose plain-Java parts are tested on the JVM by its unit tests as well;
 * - launcher-android: the Android library module of the activity a game extends to be launched with everything it needs
 *   (ADR-0487), over the five modules above but graphics-android;
 * - verification: an application that depends on the installed shared modules and on the Android modules, so that D8
 *   (debug) and R8 (release) process them; its instrumentation tests run on an API 26 emulator;
 * - examples: an application running the engine examples on a device with the Android platform (ADR-0114);
 * - showcase: an application running the showcase games Neon Rally, Pearl Puff, Fox Hop, Star Moth, Grim Hollow, Bog
 *   and Bone, Copper Coast, Crimson Fell and Windfall Ridge on a device, played by touch (ADR-0145, ADR-0148, ADR-0184, ADR-0290,
 *   ADR-0455, ADR-0504).
 *
 * Shared modules: the modules of the aggregator pom.xml that are not desktop only (ADR-0044), except
 * lionengine-test-support (test scope only, never shipped). Desktop-only modules set the property desktop.only in
 * their POM (ADR-0393: every module is at the Java 21 level, so the level no longer tells them apart) and are left
 * out, so a new module is covered as soon as the aggregator declares it.
 */
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        // The engine modules installed by `mvn -B install`; nothing else is read from the local repository.
        mavenLocal {
            content {
                includeGroup("com.b3dgs.lionengine")
            }
        }
        // The parent POM b3dgs-parent, a snapshot (ADR-0051), as declared by the aggregator pom.xml.
        maven("https://central.sonatype.com/repository/maven-snapshots") {
            mavenContent {
                snapshotsOnly()
                includeGroup("com.b3dgs")
            }
        }
        google()
        mavenCentral()
    }
}

/** Module left out of the shared modules: the test kit is used in test scope only and never shipped. */
val testKit = "lionengine-test-support"

/**
 * Returns the direct child elements of an element with the given name.
 */
fun children(parent: Element, name: String): List<Element> {
    val nodes = parent.childNodes
    return (0 until nodes.length).map { nodes.item(it) }.filterIsInstance<Element>().filter { it.tagName == name }
}

/**
 * Returns the text of the only direct child with the given name, or null.
 */
fun childText(parent: Element, name: String): String? = children(parent, name).singleOrNull()?.textContent?.trim()

/**
 * Reads a POM file.
 */
fun readPom(file: File): Element =
    DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).documentElement

val repositoryRoot: File = rootDir.parentFile
val aggregator: Element = readPom(repositoryRoot.resolve("pom.xml"))
val engineVersion: String = checkNotNull(childText(aggregator, "version")) { "No version in the aggregator pom.xml" }
val junitVersion: String = checkNotNull(
    children(aggregator, "properties").firstNotNullOfOrNull { childText(it, "junit.version") },
) { "No junit.version in the aggregator pom.xml" }
val modules: List<String> = children(aggregator, "modules").flatMap { children(it, "module") }.map { it.textContent.trim() }
val sharedModules: List<String> = modules.filter { module ->
    val properties = children(readPom(repositoryRoot.resolve("$module/pom.xml")), "properties")
    module != testKit && properties.none { childText(it, "desktop.only") == "true" }
}
check(sharedModules.isNotEmpty()) { "No shared module found in the aggregator pom.xml" }

gradle.extra["lionengine.repositoryRoot"] = repositoryRoot
gradle.extra["lionengine.version"] = engineVersion
gradle.extra["lionengine.junitVersion"] = junitVersion
gradle.extra["lionengine.sharedModules"] = sharedModules

rootProject.name = "lionengine-android"
include(
    ":api-lint",
    ":platform-android",
    ":resources-android",
    ":graphics-android",
    ":input-android",
    ":audio-android",
    ":launcher-android",
    ":verification",
    ":examples",
    ":showcase",
)

include(":testkit")
project(":testkit").projectDir = file("../testkit/android")
