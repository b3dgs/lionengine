/*
 * showcase (ADR-0554, REQ-DOC-001): a page running the games of lionengine-showcase in a browser, from the same sources
 * as on the desktop, its desktop classes left out, as the Android application does.
 */
plugins {
    id("org.teavm")
}

val engineVersion = gradle.extra["lionengine.version"] as String
val repositoryRoot = gradle.extra["lionengine.repositoryRoot"] as File

extra["webMainClass"] = "com.b3dgs.lionengine.showcase.web.WebShowcase"
extra["webTitle"] = "LionEngine showcase"

dependencies {
    "implementation"(project(":launcher-web"))
    "implementation"(project(":network-web"))
    "implementation"(project(":platform-web"))
    "implementation"(project(":resources-web"))
    val gameModules = listOf(
        "runtime",
        "graphics",
        "scenery",
        "ecs",
        "physics",
        "dynamics",
        "traits",
        "tilemap",
        "pathfinding",
        "camera",
        "inventory",
        "inventory-ui",
        "ui",
        "audio-codec-ogg",
        "audio-codec-mp3",
        "composition",
        "network",
        "multiplayer",
        "edit",
        "edit-live",
        "debug",
    )
    for (module in gameModules) {
        "implementation"("com.b3dgs.lionengine:lionengine-$module:$engineVersion")
    }
}

/** The sources of lionengine-showcase, its desktop classes left out, copied beside this application. */
val sharedShowcase = tasks.register<Sync>("sharedShowcase") {
    from(repositoryRoot.resolve("lionengine-showcase/src/main/java")) {
        exclude(
            "com/b3dgs/lionengine/showcase/DesktopLauncher.java",
            "com/b3dgs/lionengine/showcase/JdkAllocationCounter.java",
            "com/b3dgs/lionengine/showcase/meadow/app/DebugProbe.java",
            "com/b3dgs/lionengine/showcase/meadow/app/DesktopAttach.java",
            "com/b3dgs/lionengine/showcase/rally/app/NeonRally.java",
            "com/b3dgs/lionengine/showcase/reef/app/PearlPuff.java",
            "com/b3dgs/lionengine/showcase/meadow/app/FoxHop.java",
            "com/b3dgs/lionengine/showcase/nebula/app/StarMoth.java",
            "com/b3dgs/lionengine/showcase/hollow/app/GrimHollow.java",
            "com/b3dgs/lionengine/showcase/bog/app/BogAndBone.java",
            "com/b3dgs/lionengine/showcase/bog/app/WebHostLan.java",
            "com/b3dgs/lionengine/showcase/coast/app/CopperCoast.java",
            "com/b3dgs/lionengine/showcase/fell/app/CrimsonFell.java",
            "com/b3dgs/lionengine/showcase/ridge/app/WindfallRidge.java",
            "com/b3dgs/lionengine/showcase/launcher/app/DesktopGames.java",
            "com/b3dgs/lionengine/showcase/launcher/app/ShowcaseLauncher.java",
            "com/b3dgs/lionengine/showcase/launcher/app/DesktopBrowser.java",
            "com/b3dgs/lionengine/showcase/demos/app/TechDemos.java",
        )
    }
    into(layout.buildDirectory.dir("generated/sharedShowcase"))
}

extensions.configure<SourceSetContainer> {
    named("main") {
        java.srcDir(sharedShowcase)
    }
}

tasks.named<Sync>("webAssets") {
    from(repositoryRoot.resolve("lionengine-showcase/src/main/resources/com/b3dgs/lionengine/showcase"))
    exclude("**/*provenance.json")
}
