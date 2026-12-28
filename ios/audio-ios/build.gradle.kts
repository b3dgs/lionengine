/*
 * audio-ios (ADR-0543): the audio backend over an audio queue with the shared software mixer.
 */
val engineVersion = gradle.extra["lionengine.version"] as String

dependencies {
    "api"("com.b3dgs.lionengine:lionengine-audio-api:$engineVersion")
    "api"("com.b3dgs.lionengine:lionengine-audio-mixer:$engineVersion")
    // The contract suites and the spies of the test JARs.
    "testImplementation"("com.b3dgs.lionengine:lionengine-core:$engineVersion:tests")
}
