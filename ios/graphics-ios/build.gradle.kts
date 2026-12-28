/*
 * graphics-ios (ADR-0543): the optional image decoder on Core Graphics.
 */
val engineVersion = gradle.extra["lionengine.version"] as String

dependencies {
    "api"("com.b3dgs.lionengine:lionengine-graphics:$engineVersion")
}
