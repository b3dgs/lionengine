/*
 * platform-ios (ADR-0543): the platform object IosPlatform, its OpenGL ES 2.0 view, the safe area, the hardware keyboard
 * and the log sink.
 */
val engineVersion = gradle.extra["lionengine.version"] as String

dependencies {
    "api"("com.b3dgs.lionengine:lionengine-platform-api:$engineVersion")
    "api"("com.b3dgs.lionengine:lionengine-render-opengl:$engineVersion")
}
