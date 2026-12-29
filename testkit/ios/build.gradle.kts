/*
 * testkit: the hardware test for an iPhone or an iPad (testkit/README.txt), the shared program of testkit/src and the
 * scenes of lionengine-examples it shows.
 */
val engineVersion = gradle.extra["lionengine.version"] as String
val repositoryRoot = gradle.extra["lionengine.repositoryRoot"] as File

extra["iosMainClass"] = "com.b3dgs.lionengine.testkit.TestKitIos"
extra["iosName"] = "LionTestKit"
extra["iosPlist"] = file("Info.plist")
apply(from = "../../ios/gradle/application.gradle.kts")

dependencies {
    "implementation"(project(":launcher-ios"))
    "implementation"(project(":graphics-ios"))
    for (module in listOf("composition", "ui", "tilemap", "graphics", "audio-api", "input-api", "render-api")) {
        "implementation"("com.b3dgs.lionengine:lionengine-$module:$engineVersion")
    }
}

val shared = tasks.register<Sync>("shared") {
    from(repositoryRoot.resolve("testkit/src"))
    from(repositoryRoot.resolve("lionengine-examples/src/main/java")) {
        include("com/b3dgs/lionengine/examples/material/*.java", "com/b3dgs/lionengine/examples/shadow/*.java")
    }
    into(layout.buildDirectory.dir("generated/shared"))
}

extensions.configure<SourceSetContainer> {
    named("main") {
        java.srcDir(shared)
        resources.srcDir(repositoryRoot.resolve("lionengine-examples/src/main/resources"))
        resources.include(
            "com/b3dgs/lionengine/examples/material/**",
            "com/b3dgs/lionengine/examples/shadow/**",
            "com/b3dgs/lionengine/examples/ui/desktop/menu/**",
            "com/b3dgs/lionengine/examples/graphics/fonts/proportional.*",
            "com/b3dgs/lionengine/examples/audio/sounds/chime.wav",
        )
    }
}
