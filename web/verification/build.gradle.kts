/*
 * verification (ADR-0545): a page that checks the web front-end in a browser and sends its result to the server that
 * gives it. scripts/verify-web.py serves it, runs the browser and reads the result.
 */
plugins {
    id("org.teavm")
}

val engineVersion = gradle.extra["lionengine.version"] as String
val repositoryRoot = gradle.extra["lionengine.repositoryRoot"] as File

extra["webMainClass"] = "com.b3dgs.lionengine.verification.web.Verification"
extra["webTitle"] = "LionEngine - verification"

dependencies {
    "implementation"(project(":launcher-web"))
    "implementation"(project(":platform-web"))
    "implementation"(project(":graphics-web"))
    "implementation"(project(":audio-web"))
    "implementation"(project(":network-web"))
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
    }
}

tasks.named<Sync>("webAssets") {
    val resources = repositoryRoot.resolve("lionengine-examples/src/main/resources/com/b3dgs/lionengine/examples")
    from(resources.resolve("graphics/desert"))
    from(resources.resolve("audio/sounds"))
    from(resources.resolve("material"))
    from(resources.resolve("graphics")) {
        include("fonts/free-sans.ttf", "fonts/noto-sans-arabic.ttf", "fonts/noto-sans-devanagari.ttf")
    }
    // An MP3 file and its decoding by ffmpeg.
    from(repositoryRoot.resolve("lionengine-audio-codec-mp3/src/test/resources/com/b3dgs/lionengine/audio/codec/mp3")) {
        include("stereo-44100.*")
    }
    exclude("**/*provenance.json")
}
