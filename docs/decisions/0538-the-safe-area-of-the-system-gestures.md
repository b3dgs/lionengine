# ADR-0538 — The safe area of the system gestures

- Status: ACCEPTED
- Date: 2026-12-27
- Decision makers: owner (request of 2026-12-27: "Do all as recommended, ... and do all opened": the engine change request #1435) and agent (the shape of the capability and the text of its requirement, left to the review of the pull request)
- Related requirements: new: `REQ-PLATFORM-007`; kept: `REQ-RT-008`
- Open questions resolved: none; answers the engine change request #1435
- Supersedes / superseded by: none; completes [ADR-0020](0020-no-reflection-factory-registry-and-capability-lookup.md) (one more platform capability) and [ADR-0144](0144-android-screen-modes-display-modes-and-gpu-scale2x.md) decision 4 (the insets of the window)

## Context

Android takes gestures of its own near the edges of the screen: a thumb that slides from a side goes back, one that slides from the bottom goes home. A touch button placed there leaves the game instead of playing, and nothing told a game how wide these areas are.

## Decision

1. **`SafeArea` of `platform-api` gives the insets of the system gestures inside the surface**: `getLeft`, `getTop`, `getRight`, `getBottom`, in device pixels, the unit of the surface size. What the surface already leaves on a side, such as the margin of a cutout, is taken off.
2. **It is a platform capability**, `platform.getCapability(SafeArea.class)`: given by `AndroidPlatform`, `null` on AWT, LWJGL and the headless platform, where a game takes the surface as free to its edges.
3. **The values follow the device without an event.** The main thread measures them at each change of the insets of the window or of the layout; the four are applied together at the next frame boundary. They are `0` below API 29 and until measured. They are those of the system, whether its bars are shown or hidden: no value is forced to `0` for a navigation with buttons.
4. **The game converts them** with `PresentationGeometry.toLogicalX` and `toLogicalY`, and reads them at each step or when it places its controls. The insets reserve nothing: the system gives the touches of these areas to the game until it recognizes its gesture.
5. **The gesture exclusion rectangles of Android (`setSystemGestureExclusionRects`) are left out**: a game moves its controls, it does not turn the gestures of the system off.
6. `FakeSafeArea` and the contract suite `SafeAreaContract` are in the test JAR of `platform-api`, with those of the other capabilities.

## Options considered

- **The insets in logical pixels.** Rejected: they would change with the scaling policy, and the presentation geometry already converts a position.
- **An event at each change.** Rejected: a game reads four numbers, and the layout of its controls already follows the size of the surface.
- **The surface kept inside the insets.** Rejected: the picture would lose the edges of the screen, where only the controls are concerned.

## Consequences

- Positive consequences: a touch control stays clear of the gestures on any device, after a rotation or another navigation mode.
- Costs / constraints: a game places its controls from the values read, not once at a fixed place.
- Impact on modules and APIs: one interface in `platform-api`, its implementation in `platform-android`.
- Impact on tests and documentation (including Android/DEX compatibility): the tests below; `WindowInsets.getSystemGestureInsets` (API 29) and the typed insets (API 30) behind version checks. Editor impact: none.

## Validation

`SafeAreaContract`, bound by `FakeSafeAreaTest` and, on the JVM, `AndroidSafeAreaTest`; example `SafeAreaExample` with `SafeAreaExampleTest`. The reading of the insets from the window, a rotation, a change of navigation mode and hidden bars were compiled and checked by lint, not run on a device.
