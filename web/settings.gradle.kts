/*
 * Web build (ADR-0545, docs/features/web-frontend.md).
 *
 * It consumes the shared modules installed in the local Maven repository by `mvn -B install` (run from the repository
 * root first), as the Android build does:
 * - classlib-web: the classes of the JDK the engine calls and the Java library of TeaVM lacks;
 * - platform-web, input-web, audio-web, graphics-web, resources-web, launcher-web: the libraries of the browser
 *   front-end, compiled at the Java 21 level against the browser API of TeaVM; their plain-Java parts are tested on the
 *   JVM;
 * - verification: a page that checks the front-end in a browser and reports its result;
 * - examples: a page running the engine examples;
 * - showcase: a page running the showcase games, given by the website (ADR-0554).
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

rootProject.name = "lionengine-web"
include(
    ":classlib-web", ":platform-web", ":input-web", ":audio-web", ":graphics-web", ":resources-web", ":network-web",
    ":launcher-web", ":verification", ":examples", ":showcase",
)
