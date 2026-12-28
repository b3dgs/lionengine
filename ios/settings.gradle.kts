/*
 * iOS build (ADR-0543, docs/features/ios-frontend.md, docs/ios-compatibility.md).
 *
 * It consumes the shared modules installed in the local Maven repository by `mvn -B install` (run from the repository
 * root first), as the Android build does:
 * - platform-ios, input-ios, audio-ios, graphics-ios, launcher-ios: the libraries of the iOS front-end, compiled at the Java 21 level
 *   against the bindings of RoboVM; their plain-Java parts are tested on the JVM;
 * - verification: an application that checks the front-end in the iOS simulator and ends with a status;
 * - examples: an application running the engine examples.
 *
 * The libraries, their tests and the API check of an application (iosCheck) run on any system; the application itself
 * (iosSimulatorApp, iosDeviceApp) needs macOS with Xcode.
 */
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

pluginManagement {
    repositories {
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
        // R8, whose D8 desugars the classes of an application.
        google {
            content {
                includeGroup("com.android.tools")
            }
        }
        mavenCentral()
    }
}

/**
 * Returns the text of the only direct child with the given name, or null.
 */
fun childText(parent: Element, name: String): String? {
    val nodes = parent.childNodes
    return (0 until nodes.length).map { nodes.item(it) }.filterIsInstance<Element>().singleOrNull { it.tagName == name }
        ?.textContent?.trim()
}

val repositoryRoot: File = rootDir.parentFile
val aggregator: Element =
    DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(repositoryRoot.resolve("pom.xml")).documentElement
val properties = aggregator.getElementsByTagName("properties").item(0) as Element

gradle.extra["lionengine.repositoryRoot"] = repositoryRoot
gradle.extra["lionengine.version"] = checkNotNull(childText(aggregator, "version")) { "No version in the aggregator" }
gradle.extra["lionengine.junitVersion"] =
    checkNotNull(childText(properties, "junit.version")) { "No junit.version in the aggregator" }

rootProject.name = "lionengine-ios"
include(":platform-ios", ":input-ios", ":audio-ios", ":graphics-ios", ":launcher-ios", ":verification", ":examples")
