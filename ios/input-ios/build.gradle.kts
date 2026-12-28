/*
 * input-ios (ADR-0543): the touches, the keys of a hardware keyboard and the gamepads of the iOS platform.
 */
val engineVersion = gradle.extra["lionengine.version"] as String

dependencies {
    "api"(project(":platform-ios"))
    "api"("com.b3dgs.lionengine:lionengine-input-api:$engineVersion")
    // The contract suites and the spies of the test JARs.
    "testImplementation"("com.b3dgs.lionengine:lionengine-input-api:$engineVersion:tests")
    "testImplementation"("com.b3dgs.lionengine:lionengine-core:$engineVersion:tests")
    "testImplementation"("com.b3dgs.lionengine:lionengine-test-support:$engineVersion")
    "testImplementation"("com.b3dgs.lionengine:lionengine-runtime:$engineVersion:tests")
}
