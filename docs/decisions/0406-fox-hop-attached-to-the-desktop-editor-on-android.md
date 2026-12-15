# ADR-0406 — Fox Hop attached to the desktop editor on Android

- Status: ACCEPTED
- Date: 2026-12-15
- Decision makers: project owner (2026-12-15: every recommended option of [`editor-attachment.md`](../features/editor-attachment.md), among them decisions 3, 5 and 13: TCP for `adb forward`, the development builds only); agent for the names and the details below that the page leaves to its batch 7, reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-005`, `REQ-EDIT-004`, `REQ-NET-018`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

[ADR-0405](0405-fox-hop-attached-to-the-desktop-editor.md) attaches the desktop editor to Fox Hop on the desktop through the shared interface `EditorAttach`, and leaves the Android application passing no session. The Android showcase builds the in-game editor of Fox Hop with the Gradle property `showcase.develop=true` only ([`in-game-editor.md`](../features/in-game-editor.md) batch 7) and compiles the shared sources of the showcase, which must not name `edit-session`. A device on the same network as the computer is reached over UDP; a device on USB, over TCP through `adb forward` ([ADR-0400](0400-stream-transport-over-tcp-in-network.md)).

## Decision

1. **Two source folders of one class.** `android/showcase` adds `src/develop/java` with `-Pshowcase.develop=true` and `src/standard/java` without it. Each holds the package-private class `EditorSessions` with `static EditorAttach create(NetworkTime, Log)`: the development one returns a session, the standard one `null`. `FoxHopAndroid` calls it for a development build (the meta-data of the manifest) and gives it to `DevelopmentBuild.createEditing`, which now takes the `EditorAttach` (its five-argument form removed: its only callers were the activity and `TouchEditTest`).
2. **The session on a device.** The development `EditorSessions` opens UDP on every interface (`SessionWay.EVERY_INTERFACE`) and TCP on `127.0.0.1` of the device (`SessionWay.LOOPBACK`), both on port 19890, and serves the session of Fox Hop on both (the configuration of ADR-0405: `showcase:fox-hop`, version 1, `Fox Hop`). A transport that cannot be opened closes those already open, logs `The session of the desktop editor is not started: <reason>` at `WARNING`, and the game goes on without a session. Attaching over USB: `adb forward tcp:19890 tcp:19890`, then the window attaches to `127.0.0.1`, port 19890, way TCP, with the code of the notice line of the in-game editor.
3. **The dependency.** `lionengine-edit-session` is an `implementation` dependency of the application with the property only; without it the APK holds no class of `com/b3dgs/lionengine/edit/session/` (checked on the debug APK with `dexdump`; batch 8 adds the build check).
4. **The device test.** `AttachDeviceTest`, in the test source folder `src/androidTestDevelop/java` added with the property only: an `EditorLink` of the test process joins over UDP on `127.0.0.1`, changes the dust's `drag` with the base hash of the game's document and waits for the definition of the emitter to follow, leaves, then joins over TCP on `127.0.0.1` (the socket `adb forward` reaches). The Android verification job runs it with `ShowcaseActivityTest#testFoxHopEditor` in the run with `-Pshowcase.develop=true` (the instrumentation argument `class` lists both).

## Options considered

- **One source folder, the session found by reflection.** Rejected by ADR-0020 (no reflection) and because the standard APK would still link the module.
- **A product flavor.** Rejected: it doubles every task name of the application, its lint and its CI job, for one class; the property already selects the development build.
- **TCP on every interface.** Rejected: over a network UDP is enough, and `adb forward` reaches the device's `127.0.0.1` only; a socket open on the network serves no purpose (decision 5 of the page).

## Consequences

- **Positive consequences:** a developer attaches the desktop editor to Fox Hop running on a device, over Wi-Fi by the search or over USB by `adb forward`, and changes its values while it runs.
- **Costs / constraints:** a development build of the application binds UDP port 19890 on every interface and TCP port 19890 on `127.0.0.1` while the play scene runs; the pairing code is read on the device's screen (the notice line of the in-game editor), the log of the engine on Android not showing the level `INFO` by default.
- **Impact on modules and APIs:** `DevelopmentBuild.createEditing` takes an `EditorAttach`; `android/showcase` gains its two source folders, the test folder and the conditional dependency. No engine API changes.
- **Impact on tests and documentation (including Android/DEX compatibility):** `AttachDeviceTest` on the API 26 emulator (UDP and the TCP of the stream transport on API 26); the commands line and the row of `edit-session` of [`../android-compatibility.md`](../android-compatibility.md) and the `android` job of `build.yml` run it.

## Validation

Accepted with the page by the owner on 2026-12-15. Batch 7 of [`editor-attachment.md`](../features/editor-attachment.md): `AttachDeviceTest` passed on the API 26 emulator (software emulation); the path of `adb forward tcp:19890 tcp:19890` checked by hand once from the computer, an `EditorLink` over TCP to `127.0.0.1:19890` answered by the game on the emulator (a wrong code refused with `Wrong pairing code`).
