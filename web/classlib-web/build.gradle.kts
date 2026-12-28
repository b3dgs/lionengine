/*
 * classlib-web (ADR-0545): the classes of the JDK the engine calls and the Java library of TeaVM lacks or does otherwise,
 * and the policy that tells the compiler of TeaVM where they are.
 */
dependencies {
    "compileOnly"(libs.teavm.extension.spi)
    // Brings JZlib; an application has it from the compiler of TeaVM.
    "compileOnly"(libs.teavm.classlib)
    "testImplementation"(libs.teavm.classlib)
}
