/*
 * graphics-web (ADR-0545): the image decoder of the browser.
 */
val engineVersion = gradle.extra["lionengine.version"] as String

dependencies {
    "api"("com.b3dgs.lionengine:lionengine-graphics:$engineVersion")
}
