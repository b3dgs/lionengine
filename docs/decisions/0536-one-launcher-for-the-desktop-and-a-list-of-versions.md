# ADR-0536 — One launcher for the desktop, and a list of versions for the games

- Status: ACCEPTED
- Date: 2026-12-27
- Decision makers: owner (request of 2026-12-27: "Do all as recommended, ... and do all opened": option A of both points of `OQ-339`, and the engine change requests #1442 and #1443) and agent (the shape of the API, left to the review of the pull request)
- Related requirements: `REQ-PLATFORM-006` (its wording changes), `REQ-SAVE-005`, `REQ-CORE-005`
- Open questions resolved: `OQ-339`
- Supersedes / superseded by: supersedes in part [ADR-0487](0487-a-game-launched-on-each-front-end-from-one-set-of-options.md) decisions 2 (no engine module depends on a launcher), 3 (the members of `LaunchOptions`) and 7 (the opener of the saves), and the option [ADR-0523](0523-opengl-by-default-on-the-desktop-with-awt-as-fallback.md) did not take (a module with one launcher that chooses); completes [ADR-0490](0490-the-driver-text-of-a-refused-filter-in-the-log-and-the-shaders-of-a-launch.md) (the canonical constructor of `LaunchOptions`), [ADR-0532](0532-what-happened-to-the-file-of-a-saved-document.md) decision 5 (the read limit of a store) and [ADR-0015](0015-single-version-and-package-dependency-rule.md) (one version for all modules)

## Context

- The showcase and Lionheart Remake each wrote "OpenGL, else AWT": the question asked to `LwjglPlatform.isAvailable`, the argument `--awt`, the two launchers. Every desktop game needs the same lines.
- A game declared each engine module with its version, in its Maven build and again in its Gradle build.
- A desktop launcher always opened the SDL gamepads. A game that reads none still loaded the library, whose natives make a Java 25 runtime print warnings (#1442).
- A save over 1 MiB could not be read through a launcher, although `SaveStore.openOrOff` takes a read limit (#1443).

## Decision

1. **The module `lionengine-launcher-desktop` launches a game on the desktop in one call**: `DesktopLauncher.launch(options, factory, arguments...)`, in the OpenGL window of `LwjglLauncher` where `LwjglPlatform.isAvailable` says yes, else in the one of `AwtLauncher`. The argument `--awt` (`AWT_ARGUMENT`) takes the AWT window without asking the machine; the other arguments are ignored. The choice is made before the game is created, so that the failure of a game never starts it a second time. `isOpenGl(options, arguments...)` tells which window opens; each call without `--awt` asks the machine again.
2. **It is a leaf over the two launchers**, desktop only, the one engine module that depends on a launcher. `LwjglLauncher` and `AwtLauncher` stay, for a game with one front-end.
3. **The showcase calls it** and keeps what is its own: `--lwjgl`, which forces OpenGL without fallback, `--debug`, and the refusal of an unknown argument (ADR-0523 decision 3 kept).
4. **The artifact `lionengine-bom`** (packaging `pom`, no code) lists the version of every library module of the aggregator, and of the test JARs of `audio-api`, `input-sdl` and `platform-api`. A game imports it once in each build, with the scope `import` in Maven and `platform(...)` in Gradle, and declares each engine module without a version. The Android frontends are source modules of the Gradle build of the engine: they are not in it.
5. **`scripts/check-modules.py` holds the list** (its rule 10): each library module once, no other (neither `examples`, `showcase`, `showcase-editor` nor itself), each entry with the group and the version of the project.
6. **`LaunchOptions.withGamepads(false)`** makes a desktop launcher open no gamepad and load no class of the SDL adapter: the game sees no gamepad slot, as on a machine without the library. Android ignores the option. The default is `true`.
7. **`LaunchOptions.withStorage(name, limit)`** gives the largest size of a save, from 1 byte to 16 MiB, on every front-end; a limit out of range is an `IllegalArgumentException` when the options are written. `withStorage(name)` sets the default, 1 MiB, also after another limit. Saves kept in memory have the limit too. `GameLaunch.StorageOpener.open` receives it.

## Options considered

### Each game keeps its lines, the guide shows them (`OQ-339` point 1, B)

No module more. Every game copies the same condition, and a correction does not reach them.

### One property for the version, repeated on each module (`OQ-339` point 2, B)

Nothing to maintain here. A game writes the version twice per module it uses, once for each build.

### Four disconnected slots without the gamepads

They would look like a machine that has SDL and nothing plugged in. No slot is what a machine without the library already gives.

## Consequences

- Positive consequences: the `main` of a desktop game is one call; a move of the engine version is one line in each build of a game.
- Costs / constraints: a game on `launcher-desktop` ships the libraries of both windows. `withGamepads(false)` loads no SDL class but the natives stay in the package. The OpenGL window loads the natives of GLFW and OpenGL: only the JVM options silence the warnings of a Java 25 runtime there. The availability check opens and closes a hidden window at each launch.
- Impact on modules and APIs: two modules; `composition`: `withGamepads`, `withStorage` with a limit, `gamepads()`, `readLimit()`, the canonical constructor of `LaunchOptions` and `StorageOpener.open` with one argument more each. A game that uses `LaunchOptions.of` and the `with` methods changes nothing.
- Impact on tests and documentation (including Android/DEX compatibility): the tests under "Validation"; [`../features/composition.md`](../features/composition.md). Desktop only but for the options, which `launcher-android` follows; no JDK API and no library is added. Editor impact: none.

## Validation

`DesktopLauncherTest` of `launcher-desktop`, `AwtLauncherTest` and `LwjglLauncherTest` (platform tests: without gamepads, in a class loader that refuses the classes of the SDL adapter), `LaunchOptionsTest`, `GameLaunchTest.testStorageReadLimit`, `DesktopLauncherTest` of the showcase, `ModuleBomTest` of `scripts/test-ci.py`; example `LaunchExample`. The list was imported from a Maven and a Gradle project outside the repository.
