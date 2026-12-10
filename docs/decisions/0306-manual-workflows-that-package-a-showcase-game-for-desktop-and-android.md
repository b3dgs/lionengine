# ADR-0306 — Manual workflows that package a showcase game for the desktop and for Android

- Status: ACCEPTED
- Date: 2026-12-10
- Decision makers: project owner (request of 2026-12-10: a manually started GitHub workflow per showcase game that builds a desktop package with a minimal Java runtime and an Android APK, to play a game without an IDE; the plan approved on 2026-12-10, with one APK per chosen game); agent, for the details marked "agent", reviewed in the pull request and reversible by a superseding ADR
- Related requirements: `REQ-DOC-001`, `REQ-TECH-001`
- Open questions resolved: none
- Supersedes / superseded by: none; completes [ADR-0145](0145-showcase-games-on-android-touch-controls-and-android-measurements.md) (the Android showcase application)

## Context

The showcase games of `lionengine-showcase` are played from Maven (`exec:java`) or an IDE on the desktop, and from the application `android/showcase`, built by Gradle after `mvn install`, on Android. Someone who only wants to play a game, or show it, needs neither: a ready package is enough. The desktop modules are Java 25 class files (ADR-0044) on the class path (no `module-info`), with the LWJGL natives of six systems and architectures; the Android application holds the six games with an Android activity in one APK (Moonlit Colonnade has none, ADR-0304).

## Decision

1. **Desktop workflow (owner request).** `.github/workflows/showcase-desktop.yml`, started by hand only (`workflow_dispatch`), takes a game (the seven, by a dashed name such as `fox-hop`) and a system (`all`, `linux`, `windows` or `macos`) and packages the game on a GitHub-hosted runner of each system: `ubuntu-latest` and `windows-latest` (x64) and `macos-latest` (arm64). It uploads one artifact per system, kept 30 days.
2. **Packaging script (agent).** `scripts/package-showcase.sh GAME` does the work, on a runner or a developer machine with JDK 25 and Maven 3.9:
   - Maven installs `lionengine-showcase` and the modules it needs (no tests, no checkstyle, no Javadoc: `build.yml` checks them) and copies its runtime dependencies;
   - the LWJGL natives of other systems and architectures are removed;
   - `jdeps --print-module-deps` lists the JDK modules the JARs use, and `jdk.localedata` is added for the six languages of the games (ADR-0204);
   - `jpackage --type app-image` links a runtime of those modules only (`jlink`, with `--strip-debug --no-man-pages --no-header-files --include-locales=en,fr,es,de,pt,it`) and writes an application image with two native launchers: `<Name>` on the AWT platform and `<Name>-OpenGL` on the LWJGL platform (`--lwjgl`, ADR-0138). Both carry `--enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow` (ADR-0121), and the OpenGL launcher also carries `-XstartOnFirstThread` on macOS (ADR-0164). The AWT launcher does not, because AWT cannot open its window on the first thread there (ADR-0166);
   - the archive is a `.tar.gz` on Linux and macOS (it keeps the executable bits and the links of the runtime) and a `.zip` on Windows.

   On Linux the launcher takes the game icon (`images/icon.png`). Windows and macOS keep the default icon of `jpackage`, which needs `.ico` and `.icns` files the games do not have.
3. **One APK per game (owner choice).** `android/showcase` takes the Gradle property `showcase.game` (`rally`, `reef`, `meadow`, `nebula`, `hollow` or `bog`, the asset folders of the games). With it, the application holds one game:
   - the application id gets the suffix of the game (`com.b3dgs.lionengine.showcase.android.meadow`), so that several games install side by side;
   - the application label is the name of the game;
   - only the activity of that game is enabled (the manifest placeholders `<folder>Enabled`), so the launcher shows that game alone;
   - the generated assets keep the folder of that game and the common folder only.

   The shared sources and the other activities are still compiled. Without the property the application is unchanged: the six games, as the CI builds, lints and tests it. The device tests (`ShowcaseActivityTest`) launch the six activities and run on the six-game application only.
4. **Android workflow (owner request).** `.github/workflows/showcase-android.yml`, started by hand only, takes a game (the six with an activity, or `all` for the six-game application), installs the engine modules as the `android` job of `build.yml` does, builds the debug APK with `showcase.game` and uploads it as `<Name>-android-debug.apk`, kept 30 days. The APK is signed with the debug key of the runner. No release key is kept in the repository or its secrets.
5. **No new dependency (agent).** Both workflows use the actions already pinned in `build.yml` and `mac-run.yml` and the local action `setup-build`. `jdeps`, `jlink` and `jpackage` come with the JDK. Nothing is added to [`../dependencies.md`](../dependencies.md).

## Options considered

### One APK of the six games

The existing application, built as is: no change of the Android build. Rejected by the owner, who wants the package of the chosen game.

### One APK per game through product flavors

Six flavors of `android/showcase`, each with its manifest and assets. The flavors would multiply the variants that the CI lints and tests, for an application the CI builds with the six games. A build property keeps one variant.

### A plain JAR folder with a launch script and a separate runtime

`jlink` alone, with a shell script and a batch file per launcher. It works without `jpackage`, but gives no native launcher and no macOS application bundle.

## Consequences

- Positive consequences: a game can be played on Linux, Windows, macOS or Android from a download, without a JDK, Maven or an IDE. The script also packages a game on a developer machine.
- Costs / constraints: the packages are not signed. macOS asks for a right click and "Open" on the first launch, Windows SmartScreen may ask for a confirmation, and Android needs the installation of unknown applications. A debug APK built by another runner has another key: it replaces an installed one only after an uninstall. A desktop image is about 100 MB unpacked and 40 to 50 MB archived (Linux, measured on Fox Hop and Moonlit Colonnade). The macOS package is for Apple silicon only.
- Impact on modules and APIs: none. No Java code changes. `android/showcase` gets a build property and manifest placeholders.
- Impact on tests and documentation (including Android/DEX compatibility): the CI builds and tests the six-game application as before. The workflows are run by hand; the script was run on Linux (both launchers started under `xvfb-run`), and the Gradle property was checked on the APK of Fox Hop (one enabled activity, two asset folders). The README tells how to download a package.

## Validation

Owner request and choice of 2026-12-10 (one APK per chosen game), and approval of the plan on 2026-12-10; the details marked "agent" are reviewed in the pull request.
