/*
 * examples (ADR-0543): an application running the examples of lionengine-examples on iOS.
 */
val engineVersion = gradle.extra["lionengine.version"] as String
val repositoryRoot = gradle.extra["lionengine.repositoryRoot"] as File

extra["iosMainClass"] = "com.b3dgs.lionengine.examples.ios.IosExamples"
extra["iosName"] = "LionExamples"
extra["iosPlist"] = file("Info.plist")
apply(from = "../gradle/application.gradle.kts")

dependencies {
    "implementation"(project(":launcher-ios"))
    "implementation"(project(":graphics-ios"))

    "implementation"("com.b3dgs.lionengine:lionengine-audio-codec-ogg:$engineVersion")
}

/** The scenes of lionengine-examples and their files, the same as on the desktop, copied beside this application. */
val sharedExamples = tasks.register<Sync>("sharedExamples") {
    from(repositoryRoot.resolve("lionengine-examples/src/main/java")) {
        include(
            "com/b3dgs/lionengine/examples/render/MovingRectangle.java",
            "com/b3dgs/lionengine/examples/graphics/DesertRun.java",
            "com/b3dgs/lionengine/examples/input/TouchTargets.java",
            "com/b3dgs/lionengine/examples/audio/SoundCheck.java",
        )
    }
    into(layout.buildDirectory.dir("generated/sharedExamples"))
}

extensions.configure<SourceSetContainer> {
    named("main") {
        java.srcDir(sharedExamples)
        resources.srcDir(repositoryRoot.resolve("lionengine-examples/src/main/resources"))
        resources.include(
            "com/b3dgs/lionengine/examples/graphics/desert/**",
            "com/b3dgs/lionengine/examples/audio/sounds/**",
        )
    }
}
