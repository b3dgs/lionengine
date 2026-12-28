/*
 * audio-web (ADR-0545): the sound output of the browser under the software mixer.
 */
val engineVersion = gradle.extra["lionengine.version"] as String

dependencies {
    "api"("com.b3dgs.lionengine:lionengine-audio-mixer:$engineVersion")
}
