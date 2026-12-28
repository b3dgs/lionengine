/*
 * input-web (ADR-0545): the keys, the mouse, the touches and the gamepads of the web platform.
 */
val engineVersion = gradle.extra["lionengine.version"] as String

dependencies {
    "api"(project(":platform-web"))
    "api"("com.b3dgs.lionengine:lionengine-input-api:$engineVersion")
    // The contract suites and the spies of the test JARs.
    "testImplementation"("com.b3dgs.lionengine:lionengine-input-api:$engineVersion:tests")
    "testImplementation"("com.b3dgs.lionengine:lionengine-core:$engineVersion:tests")
    "testImplementation"("com.b3dgs.lionengine:lionengine-test-support:$engineVersion")
    "testImplementation"("com.b3dgs.lionengine:lionengine-runtime:$engineVersion:tests")
}
