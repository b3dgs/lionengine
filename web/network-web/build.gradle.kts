/*
 * network-web (ADR-0561): the WebSocket connections of the browser.
 */
val engineVersion = gradle.extra["lionengine.version"] as String

dependencies {
    "api"("com.b3dgs.lionengine:lionengine-network:$engineVersion")
}
