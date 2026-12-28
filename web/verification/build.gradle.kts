/*
 * verification (ADR-0545): a page that checks the web front-end in a browser and sends its result to the server that
 * gives it. scripts/verify-web.py serves it, runs the browser and reads the result.
 */
plugins {
    id("org.teavm")
}

val repositoryRoot = gradle.extra["lionengine.repositoryRoot"] as File

extra["webMainClass"] = "com.b3dgs.lionengine.verification.web.Verification"
extra["webTitle"] = "LionEngine - verification"

dependencies {
    "implementation"(project(":launcher-web"))
    "implementation"(project(":platform-web"))
    "implementation"(project(":graphics-web"))
    "implementation"(project(":audio-web"))
    "implementation"(project(":network-web"))
}

tasks.named<Sync>("webAssets") {
    val resources = repositoryRoot.resolve("lionengine-examples/src/main/resources/com/b3dgs/lionengine/examples")
    from(resources.resolve("graphics/desert"))
    from(resources.resolve("audio/sounds"))
    exclude("**/*provenance.json")
}
