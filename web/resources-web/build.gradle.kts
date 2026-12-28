/*
 * resources-web (ADR-0545): the files of the page and the saves of the browser.
 */
val engineVersion = gradle.extra["lionengine.version"] as String

dependencies {
    "api"("com.b3dgs.lionengine:lionengine-resources:$engineVersion")
    // The contract suites of the test JAR.
    "testImplementation"("com.b3dgs.lionengine:lionengine-resources:$engineVersion:tests")
}
