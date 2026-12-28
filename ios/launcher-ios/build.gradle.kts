/*
 * launcher-ios (ADR-0543): the application a game extends to be launched with everything it needs.
 */
val engineVersion = gradle.extra["lionengine.version"] as String

dependencies {
    "api"(project(":platform-ios"))
    "api"(project(":input-ios"))
    "api"(project(":audio-ios"))
    "api"("com.b3dgs.lionengine:lionengine-composition:$engineVersion")
}
