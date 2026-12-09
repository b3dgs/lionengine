# ADR-0293 — Platform and rendering batch 10: the `HardwareKeyboard` capability, read from the Android configuration through `ComponentCallbacks`

- Status: ACCEPTED
- Date: 2026-12-09
- Decision makers: the owner (instruction of 2026-12-09, "apply the recommended option", for the three points of the batch's question round: the name and the method, how the Android platform hears a configuration change, the emulator test); the batch within [ADR-0291](0291-several-tilesets-a-text-setting-and-the-hardware-keyboard.md) decision 4 and the "Hardware keyboard" section of [`../features/platform-and-rendering.md`](../features/platform-and-rendering.md), for the other details; reviewed in its pull request
- Related requirements: `REQ-PLATFORM-005`; kept: `REQ-PLATFORM-001`, `REQ-IN-008`, `REQ-DOC-001`
- Open questions resolved: none; opened: none
- Supersedes / superseded by: none

## Context

Batch 10 of [`../features/platform-and-rendering.md`](../features/platform-and-rendering.md) lets a game ask whether a hardware keyboard is attached, so that Bog and Bone offers its typed lines on Android only to a player who can type them ([ADR-0291](0291-several-tilesets-a-text-setting-and-the-hardware-keyboard.md) decisions 4 and 5). The page fixes the behavior: an optional capability of `platform-api` with `boolean isAttached()`, looked up with `getCapability`; given by `platform-android`, attached when `Configuration.keyboard` is `KEYBOARD_QWERTY` and `Configuration.hardKeyboardHidden` is `HARDKEYBOARDHIDDEN_NO`, read at the creation and at each configuration change, written on the user interface thread and read on the runtime thread without allocation; absent elsewhere. It leaves to the batch the name, how the platform hears a configuration change without the activity forwarding it, and the emulator test. [ADR-0277](0277-platform-and-rendering-batch-9-the-system-cursor-capability.md) (`SystemCursor`) gives the shape of a capability, its suite and its fake. The activities of `android/examples`, `android/showcase` and `android/verification` already list `keyboard|keyboardHidden` in `configChanges`, so a keyboard plugged in does not make them again.

## Decision

1. **Type (owner instruction, recommended option).** `public interface HardwareKeyboard` in `com.b3dgs.lionengine.platform`, with `boolean isAttached()`, the name and the method of ADR-0291. Looked up with `Platform.getCapability(HardwareKeyboard.class)`; no method is added to `Platform`. Read on the runtime thread at any time after the platform is created; a read sees the latest value written and allocates nothing. Nothing is posted to the inbox: a game asks when it opens a page or at each step.
2. **How Android hears a change (owner instruction, recommended option).** The package-private `AndroidKeyboard` of `platform-android` implements `HardwareKeyboard` and `android.content.ComponentCallbacks`. `AndroidPlatform` creates it in its constructor (main thread): its value is read from `activity.getResources().getConfiguration()`, and it is registered with `registerComponentCallbacks` on the application context, whose `Application.onConfigurationChanged` tells every registered component of each configuration change, the changes the activity handles itself included; no activity code changes. It is unregistered in `AndroidPlatform.destroyed()`, when the activity of a started platform is destroyed, with the lifecycle observer. A platform created and never started is never released (as before this batch, it has no release path): its keyboard stays registered on the application, a small object that holds the application context only, not the activity. The value is a `volatile boolean`, written by `onConfigurationChanged` on the main thread and read by `isAttached()` on the GL thread. `onLowMemory` does nothing.
3. **Mapping (agent).** Attached if and only if `keyboard == KEYBOARD_QWERTY` and `hardKeyboardHidden == HARDKEYBOARDHIDDEN_NO`. Every other pair is not attached: `KEYBOARD_NOKEYS`, `KEYBOARD_12KEY`, `KEYBOARD_UNDEFINED`, a value unknown to API 37, and a typing keyboard that is hidden (`HARDKEYBOARDHIDDEN_YES`, a slide-out keyboard closed) or whose state is undefined. The value read at the creation and the value of a change follow the same rule (`AndroidKeyboard.isAttached(int, int)`).
4. **Tests (agent).** The abstract `HardwareKeyboardContract` of the `platform-api` test JAR: hooks `createKeyboard(boolean attached)` and `setAttached(keyboard, attached)` (the change as the platform makes it); rules: the state of the creation read back, a change in both directions with a repeated state kept, a change written on one thread seen by another thread reading in a loop, and no allocation by a read (`AllocationMeasure.steadyState` of the `core` test JAR, 10,000 reads per round). The fake `FakeHardwareKeyboard(boolean attached)` with `setAttached(boolean)` (a `volatile` field), bound by `FakeHardwareKeyboardTest`. The Gradle build of `platform-android` does not take the `platform-api` test JAR, and its `build.gradle.kts` is outside the batch's declared files: the JVM test `AndroidKeyboardTest` runs the same rules but the allocation one (the unit tests compile against `android.jar`, which has no `java.lang.management`; the read is one `volatile` field read), as the device test `MulticastLockTest` runs the rules of `MulticastLockContract`, plus the mapping of every value of both fields and a slide-out keyboard hidden then shown. Binding the suite itself needs `testImplementation` of the test JAR in that `build.gradle.kts`, a later change if wanted.
5. **Emulator test (owner instruction, recommended option).** `AndroidPlatformTest.testHardwareKeyboard` on the API 26 emulator: the capability exists and its value is the one of the configuration of the activity, whatever the keyboard setting of the emulator, and the GL thread reads the same; then a change is reported to the application on the main thread, `Application.onConfigurationChanged` with a copy of the configuration whose keyboard fields are a typing keyboard shown, then no keys, as the system reports a keyboard plugged in or out: the capability follows each, and the GL thread reads it; once the activity is destroyed, a change no longer moves it (unregistered). The configuration of the start is reported again at the end. The CI emulator is not started with a hardware keyboard: the workflow is outside the batch and the reported change covers the platform's path.
6. **Elsewhere (agent).** `platform-awt`, `platform-lwjgl`, `platform-libretro` and `HeadlessPlatform` are unchanged and return `null`; a test sets `FakeHardwareKeyboard` on the headless platform with `setCapability`.
7. **Example (agent).** `NameEntryExample` takes the platform in its constructor (`new NameEntryExample(platform)`, a `null` platform being an `IllegalArgumentException`) and looks the capability up once. `isOffered()` is `true` without the capability, otherwise the value of `isAttached()`, asked at each step; while it is `false`, `update()` ignores the typed text and the keys of the step and keeps the name. Its former constructor without argument is removed: no requirement asks for backward compatibility (AGENTS.md section 2), and nothing else used it. Test: `NameEntryExampleTest` without the capability and with the fake plugged in and out.

## Options considered

### Name and method

- **`HardwareKeyboard` with `isAttached()`** (chosen, owner instruction): the name of ADR-0291 and of the page; the code shows no better fit (the capabilities are named after the device or the object: `SystemCursor`, `MulticastLock`, `WindowAppearance`).
- Another name recorded here: no reason found.

### How the Android platform hears a configuration change

- **`ComponentCallbacks` on the application context, registered at the creation and unregistered at the release** (chosen, owner instruction): no activity code changes, and the configuration changes the activity handles itself reach the application callbacks.
- A method the activity calls from its `onConfigurationChanged`: each game would forward it, which the page forbids.
- `Application.ActivityLifecycleCallbacks`, already registered at the start: they report no configuration change.

### The emulator test

- **The value read against the configuration of the test's context, and a change reported through the application** (chosen, owner instruction): runs on any emulator, and goes through the platform's real registration.
- The CI emulator started with a hardware keyboard: a change of the CI workflow, outside the batch, and it would check one value only.

### Where the contract rules run on Android

- **A JVM test running the same rules** (chosen): within the declared files, as `MulticastLockTest` for `MulticastLockContract`.
- The suite bound through the test JAR: a line in `android/platform-android/build.gradle.kts`, outside the declared files of the batch.

## Consequences

- Positive consequences: a game on Android knows whether the player can type, and follows a keyboard plugged in or out without an event; a JVM test of a game sets the state with the fake.
- Costs / constraints: one more public type in `platform-api`, its suite and its fake in the test JAR; one more component registered on the application by each Android platform; `NameEntryExample` needs a platform.
- Impact on modules and APIs: `platform-api` (`HardwareKeyboard`; test JAR: `HardwareKeyboardContract`, `FakeHardwareKeyboard`), `platform-android` (`AndroidKeyboard`, `AndroidPlatform.getCapability`), `examples` (`NameEntryExample`); `platform-awt`, `platform-lwjgl`, `platform-libretro`, `test-support` and the input adapters unchanged.
- Impact on tests and documentation (including Android/DEX compatibility): `HardwareKeyboard` is a plain interface of one `boolean` method, DEX safe without desugaring; `AndroidKeyboard` uses `ComponentCallbacks` and `Context.registerComponentCallbacks` (API 14) and the `Configuration` fields `keyboard` and `hardKeyboardHidden` (API 1), checked by the lint of `platform-android` with `NewApi` as an error. `api-index`, `traceability` (`REQ-PLATFORM-005`), `android-compatibility.md`, `engine-features.md` and the feature page change with the batch.

## Validation

The three points of the batch's question round were settled by the owner's instruction of 2026-12-09 ("apply the recommended option"); the other details are the batch's, within the feature page and ADR-0291 decision 4, reviewed in its pull request.
