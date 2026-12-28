# ADR-0543 — The iOS front-end, with RoboVM

- Status: ACCEPTED
- Date: 2026-12-28
- Decision makers: owner (request of 2026-12-28 to add the iOS platform the gap analysis reports as missing, and the choice of RoboVM among three routes) and agent (the shape of the modules)
- Related requirements: new: `REQ-PLATFORM-008`; kept: `REQ-FE-001`, `REQ-CORE-005`, `REQ-TECH-006`
- Open questions resolved: none
- Supersedes / superseded by: none; completes [ADR-0037](0037-package-tree-per-module-callbacks-and-canonical-names.md) (a second Gradle build beside Maven) and [ADR-0487](0487-a-game-launched-on-each-front-end-from-one-set-of-options.md) (one more launcher)

## Context

A game of the engine runs on the desktop and on Android, and not on an iPhone or an iPad. iOS runs no JVM and refuses code made at run time: Java reaches it compiled ahead of time. The shared modules name no platform type, their renderer draws with OpenGL ES 2.0 through a binding the platform gives, and their mixer writes to an output the backend gives: an iOS front-end is a set of adapters, as the Android one is.

## Decision

1. **RoboVM compiles a game for iOS**: the fork MobiVM, version 3.0.2, taken as one artifact, `com.mobidevelop.robovm:robovm-dist`. It brings the ahead-of-time compiler, a class library from Android, and the bindings of the iOS frameworks.
2. **The engine stays at Java 21.** D8 rewrites the classes of an application at the level of that class library, as it does for Android, but to class files. The trace of references of R8 then fails the build when a class names what the class library lacks. Both run on any system.
3. **The front-end is five modules of a Gradle build of its own, `ios/`**: `platform-ios`, `input-ios`, `audio-ios`, `graphics-ios` and `launcher-ios`. No shared module changes for iOS.
4. **The renderer is `render-opengl` on OpenGL ES 2.0**, which Apple deprecates and still ships.
5. **The loop runs on the main thread**, paced by the display, since the views of iOS belong to that thread.
6. **iOS closes an application, never the game**: a game that stops its loop starts again from its first scene.
7. **The proof is an application that checks itself in the simulator**, on a Mac runner, in the workflow `ios.yml`, which blocks no pull request: a Mac runner may not come (ADR-0399). What blocks is what runs on Linux, in the `android` job: the tests of the plain-Java parts and the check of the class library.

## Options considered

- **GraalVM native image with the Gluon mobile kit.** Rejected: the kit rests on one maintainer, and the reflection and the bindings of each framework are ours to write.
- **The Zero interpreter of OpenJDK Mobile.** Rejected: an interpreter is too slow for a game loop.
- **A renderer on Metal, or OpenGL ES over ANGLE.** Not now: a second renderer for one platform, or a native library to ship. `GlContext` is the seam where ANGLE would enter if Apple removed OpenGL ES.
- **The iOS modules in Maven.** Rejected: they would break the build of who has no Mac, and Android already has a Gradle build beside Maven.

## Consequences

- Positive consequences: the same game code and files run on iOS, with the same pixels.
- Costs / constraints: an application is built on macOS with Xcode only. A new version of iOS or Xcode waits for a version of RoboVM. A Java method the class library lacks cannot be used in shared code without a rewrite by D8.
- Impact on modules and APIs: five modules, no change of a shared one.
- Impact on tests and documentation (including Android/DEX compatibility): [`../features/ios-frontend.md`](../features/ios-frontend.md), [`../dependencies.md`](../dependencies.md), `docs/architecture/`; nothing changes for Android.

## Validation

The verification application passes in the simulator, and each example draws its screen there.
