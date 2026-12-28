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
}

extensions.configure<SourceSetContainer> {
    named("main") {
        // An image of the examples, for the decoder.
        resources.srcDir(repositoryRoot.resolve("lionengine-examples/src/main/resources"))
        resources.include("com/b3dgs/lionengine/examples/graphics/desert/**")
    }
}
