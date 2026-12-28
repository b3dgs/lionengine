/*
 * launcher-web (ADR-0545): the launch of a game in a page.
 */
val engineVersion = gradle.extra["lionengine.version"] as String

dependencies {
    "api"("com.b3dgs.lionengine:lionengine-composition:$engineVersion")
    "api"(project(":resources-web"))
    "implementation"(project(":platform-web"))
    "implementation"(project(":input-web"))
    "implementation"(project(":audio-web"))
}
