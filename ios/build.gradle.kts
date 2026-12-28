/*
 * Common part of the iOS modules (ADR-0543): Java 21, the bindings of RoboVM on the compile class path only, since the
 * application brings them, and JUnit 6 at the version of the aggregator for the plain-Java parts.
 */
val robovm: Configuration by configurations.creating

dependencies {
    robovm(variantOf(libs.robovm.dist) { artifactType("tar.gz") })
}

/** Unpacks RoboVM: its compiler, its class library, the bindings of iOS and its native libraries. */
val unpackRobovm = tasks.register<Sync>("unpackRobovm") {
    from({ tarTree(resources.gzip(robovm.singleFile)) }) {
        eachFile { path = path.substringAfter('/') }
        includeEmptyDirs = false
    }
    into(layout.buildDirectory.dir("robovm"))
}

val robovmHome: Provider<Directory> = layout.dir(unpackRobovm.map { it.destinationDir })
extra["robovmHome"] = robovmHome

subprojects {
    apply(plugin = "java-library")

    val junitVersion = gradle.extra["lionengine.junitVersion"] as String
    val bindings = files(
        listOf("robovm-rt", "robovm-objc", "robovm-cocoatouch", "robovm-bro-bridge").map { name ->
            robovmHome.map { it.file("lib/$name.jar") }
        },
    )

    extensions.configure<JavaPluginExtension> {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    tasks.withType<JavaCompile>().configureEach {
        options.release = 21
        options.encoding = "UTF-8"
        // Apple deprecates OpenGL ES, and the bindings every call to it: the choice of ADR-0543.
        options.compilerArgs.addAll(listOf("-Xlint:all,-classfile,-processing,-deprecation", "-Werror"))
    }
    tasks.withType<Test>().configureEach {
        useJUnitPlatform()
    }
    dependencies {
        "compileOnly"(bindings)
        "testImplementation"(platform("org.junit:junit-bom:$junitVersion"))
        "testImplementation"("org.junit.jupiter:junit-jupiter")
        "testRuntimeOnly"("org.junit.platform:junit-platform-launcher")
        // The plain-Java parts name types of the bindings in no signature, but the compiler of the tests reads them.
        "testCompileOnly"(bindings)
    }
}
