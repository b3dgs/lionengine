/*
 * platform-web (ADR-0545): the platform object WebPlatform, its WebGL context and the log sink of the console.
 */
val engineVersion = gradle.extra["lionengine.version"] as String

dependencies {
    "api"("com.b3dgs.lionengine:lionengine-platform-api:$engineVersion")
    "api"("com.b3dgs.lionengine:lionengine-render-opengl:$engineVersion")
    // Lets an application embed the engine icon: run by the compiler of TeaVM only.
    "compileOnly"(libs.teavm.extension.spi)
    // The contract suites and the spies of the test JARs.
    "testImplementation"("com.b3dgs.lionengine:lionengine-platform-api:$engineVersion:tests")
    "testImplementation"("com.b3dgs.lionengine:lionengine-core:$engineVersion:tests")
}
