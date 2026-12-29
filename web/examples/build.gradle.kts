/*
 * examples (ADR-0545): a page running the examples of lionengine-examples in a browser.
 */
plugins {
    id("org.teavm")
}

val engineVersion = gradle.extra["lionengine.version"] as String
val repositoryRoot = gradle.extra["lionengine.repositoryRoot"] as File

extra["webMainClass"] = "com.b3dgs.lionengine.examples.web.WebExamples"
extra["webTitle"] = "LionEngine"

dependencies {
    "implementation"(project(":launcher-web"))
    "implementation"(project(":platform-web"))
    "implementation"(project(":graphics-web"))
    "implementation"("com.b3dgs.lionengine:lionengine-audio-codec-ogg:$engineVersion")
    "implementation"("com.b3dgs.lionengine:lionengine-ui:$engineVersion")
}

/** The scenes of lionengine-examples, the same as on the desktop, copied beside this application. */
val sharedExamples = tasks.register<Sync>("sharedExamples") {
    from(repositoryRoot.resolve("lionengine-examples/src/main/java")) {
        include(
            "com/b3dgs/lionengine/examples/render/MovingRectangle.java",
            "com/b3dgs/lionengine/examples/graphics/DesertRun.java",
            "com/b3dgs/lionengine/examples/input/TouchTargets.java",
            "com/b3dgs/lionengine/examples/audio/SoundCheck.java",
            "com/b3dgs/lionengine/examples/ui/MenuDemoSetup.java",
            "com/b3dgs/lionengine/examples/ui/MenuDemoThemes.java",
            "com/b3dgs/lionengine/examples/ui/TextFieldExample.java",
        )
    }
    into(layout.buildDirectory.dir("generated/sharedExamples"))
}

extensions.configure<SourceSetContainer> {
    named("main") {
        java.srcDir(sharedExamples)
    }
}

tasks.named<Sync>("webAssets") {
    val resources = repositoryRoot.resolve("lionengine-examples/src/main/resources/com/b3dgs/lionengine/examples")
    from(resources.resolve("graphics/desert")) {
        into("desert")
    }
    from(resources.resolve("audio/sounds")) {
        into("sounds")
    }
    from(resources.resolve("ui/desktop")) {
        into("text")
    }
    from(resources.resolve("graphics/fonts")) {
        into("text/fonts")
    }
    exclude("**/*provenance.json")
}
