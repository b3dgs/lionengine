# Pitfalls: Android modules and device tests

Read only for a batch that touches `android/`, a device test or the Android audio. Part of the engine-batch skill
([`SKILL.md`](SKILL.md)); the commands of the Android verification are in
[`docs/android-compatibility.md`](../../../docs/android-compatibility.md), section "Android verification job".

- Device tests under `android/` need an emulator. A container without `/dev/kvm` can still run one by software
  emulation when its image holds an AVD (2026-12-23: the device `api26`, `-accel off -gpu swiftshader_indirect`,
  started with `-wipe-data`): slow, but it runs the 355 tests of `:verification` in a few minutes when nothing else
  loads the machine. Four traps met there:
  - a device task that finds the application already installed fails its install and still ends green with ZERO
    tests (`INSTALL_FAILED_ALREADY_EXISTS`): start from a wiped device and read the count of tests in
    `<module>/build/outputs/androidTest-results/connected/`, not the exit code alone;
  - under load the Gradle device task gives up ("No compatible devices connected", the property fetch of the device
    timed out): run the device tests when no other build runs;
  - the tests that follow real time (`AndroidAudioTest`, `AndroidPlatformTest.testLifecycleOrder`, at times
    `AndroidInputTest.testPinch`) fail at random on the software emulator and pass on the accelerated one of the CI:
    run a failing one again, and compare with `main` on the same emulator before calling it a regression;
  - a failed device task names no test: `python3 -I ../scripts/android-test-failures.py <module>` prints them.

  Without any emulator, check the logic of a device test on the JVM with a temporary JUnit copy in the module's test
  sources, run it, delete it, and say so in the pull request. The rest of the Android build runs locally (network batch 7, 2026-12-01). The cloud image may already have
  the SDK with `platforms;android-37.2` in `/opt/android-sdk` (2026-12-13): set `ANDROID_HOME` to it and skip the
  download. Otherwise unzip the latest
  `commandlinetools-linux-*_latest.zip` of `dl.google.com/android/repository` into
  `<scratchpad>/android-sdk/cmdline-tools/latest`, accept the licenses (`yes | sdkmanager --sdk_root=... --licenses`),
  install `"platforms;android-37.2" platform-tools` (the package is `android-37.2`, the platform every module
  compiles against since 2026-12-13; `android-37` is not found), then
  after `mvn -B -q install -DskipTests` run in `android/` `ANDROID_HOME=<sdk> ./gradlew --no-daemon` with the tasks of
  the "Commands" line of `docs/android-compatibility.md` (lint, the JVM tests of the Android modules, D8, R8, test APK,
  examples APK; a few minutes the first time, the Gradle plugin downloading the build tools itself), then
  `python3 -I scripts/check-api-index.py --android`. The proxy port changes when the worker restarts:
  `~/.mavenrc` follows it at each `mvn` start ([`setup.md`](setup.md) step 2).
- `ANDROID_HOME` is not set in the cloud shell even when `/opt/android-sdk` exists: pass it on each Gradle call. Never
  stop a Gradle build while it downloads the build tools: the half-written `build-tools/<version>` folder then fails
  `processDebugResources` ("Installed Build Tools revision ... is corrupted") and `/opt` cannot be cleaned; build with
  an SDK folder in the scratchpad whose `cmdline-tools`, `licenses`, `platform-tools` and `platforms` are links to
  `/opt/android-sdk`, the plugin downloading the build tools there (save-data batch 3, 2026-12-05).
- A value a device test measures on the CI emulator (a save time): write it with `Log.i` (tag `lionengine`, the word
  `median` in the line); the `android` job prints those lines in its log (ADR-0192), read with `gh api
  repos/b3dgs/lionengine/actions/jobs/<job id>/logs` (the artifact zip is on a blob host the proxy refuses). To record
  it before the pull request merges itself, push the branch, start `build.yml` on it by hand (`gh api -X POST
  repos/b3dgs/lionengine/actions/workflows/build.yml/dispatches -f ref=<branch>`), read the value, then open the pull
  request with it (save-data batch 3, 2026-12-05).
- A device test whose clock is an Android `AudioTrack` (Android batch 4, 2026-12-01): the track takes its frames in
  periods of the platform mixer, so the mixed position jumps by a period; drive the time of such a test by a timeline
  that does not follow the jumps (each target the previous one plus the frames), never by the current position plus
  the frames, or the excess adds up and breaks the "not before" checks. Check the logic on the JVM against a fake device
  consuming at the pace of a track in periods of 240 to 2,048 frames, then delete the copy.
- A key injected with `sendKeyDownUpSync` goes to the window that has the focus: after an `ActivityScenario.moveToState`
  round trip (an activity shown over the tested one, then finished), wait for the focus listener to report the focus
  back before injecting a key, or the key reaches no window and the test waits in vain (`AndroidPlatformTest`, the back
  key lost on the API 26 emulator, 2026-12-04).
- `AudioTrack.pause()` and `stop()` interrupt a blocked `write`, which then returned a negative status on API 21 and 22 (the minimum until ADR-0162)
  when it wrote nothing (`-EINTR`), and a resumed streaming track waits for a full buffer before it plays (Android
  batch 4): a writer must treat a failed write during a pause as a wait, not as a dead track. A JVM fake cannot show it;
  only the device test did. Kept on API 26 (2026-12-03): the pause tests of `AndroidAudioTest` pass with the wait, but they would pass without a failed write too, so they do not show that the failure is gone; remove the wait only after a device test counts the failed writes.
- A Gradle application that compiles sources of a Maven module copies them in a task whose output is added with
  `variant.sources.java?.addGeneratedSourceDirectory` (main) or, for the device tests, through
  `(variant as? HasDeviceTests)?.deviceTests?.values` (Android batch 6, 2026-12-01); declare the copied files as
  `@InputFiles`, never the repository root as an `@InputDirectory`: it overlaps the outputs of every other task and
  Gradle refuses the build. A Maven Central 429 while lint resolves the JUnit test classpath shows as "Configuration
  cache state could not be cached": retry a few minutes later, nothing is wrong with the build.
- Measuring on a device (Android batch 6): the per-thread allocation counters of `android.os.Debug` are deprecated
  and may return nothing on a runtime that does not count: check them with a probe allocation first; while measuring a
  running game, let the test thread sleep instead of polling the inbox, or its own events land in the global count.
