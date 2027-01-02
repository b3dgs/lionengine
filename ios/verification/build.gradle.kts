/*
 * verification (ADR-0543): an application that checks the iOS front-end in the simulator, then ends with a status.
 */
val engineVersion = gradle.extra["lionengine.version"] as String
val repositoryRoot = gradle.extra["lionengine.repositoryRoot"] as File

extra["iosMainClass"] = "com.b3dgs.lionengine.verification.ios.Verification"
extra["iosName"] = "LionVerification"
extra["iosPlist"] = file("Info.plist")
apply(from = "../gradle/application.gradle.kts")

dependencies {
    "implementation"(project(":launcher-ios"))
    "implementation"(project(":graphics-ios"))
    "implementation"("com.b3dgs.lionengine:lionengine-network:$engineVersion")
    "implementation"("com.b3dgs.lionengine:lionengine-audio-codec-ogg:$engineVersion")
    "implementation"("com.b3dgs.lionengine:lionengine-audio-codec-mp3:$engineVersion")
}

/** The panels of lionengine-examples that show shaders, meshes, textures drawn into, smooth ones and shadows. */
val sharedExamples = tasks.register<Sync>("sharedExamples") {
    from(repositoryRoot.resolve("lionengine-examples/src/main/java")) {
        include("com/b3dgs/lionengine/examples/material/*.java")
        include("com/b3dgs/lionengine/examples/render/SmoothPanel.java")
        include("com/b3dgs/lionengine/examples/shadow/ShadowPanel.java")
    }
    into(layout.buildDirectory.dir("generated/sharedExamples"))
}

extensions.configure<SourceSetContainer> {
    named("main") {
        java.srcDir(sharedExamples)
        // An image of the examples, for the decoder.
        resources.srcDir(repositoryRoot.resolve("lionengine-examples/src/main/resources"))
        resources.include("com/b3dgs/lionengine/examples/graphics/desert/**")
        resources.include("com/b3dgs/lionengine/examples/material/**")
        // An MP3 file and its decoding by ffmpeg.
        resources.srcDir(repositoryRoot.resolve("lionengine-audio-codec-mp3/src/test/resources"))
        resources.include("com/b3dgs/lionengine/audio/codec/mp3/stereo-44100.*")
    }
}
