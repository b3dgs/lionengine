# ADR-0317 — Showcase frame filling the Android screen

- Status: ACCEPTED
- Date: 2026-12-10
- Decision makers: project owner (the report of 2026-12-10, third round: on Android the frame of every showcase game is shown at its smallest size with black around, not scaled to the screen); agent for the cause and the fix, under the default of [ADR-0006](0006-display-scaling-effective-result-and-fallback-orders.md) (`FIT`, the largest scale that keeps the aspect), a showcase change with no engine signature (`AGENTS.md` section 3), reversible by a superseding ADR
- Related requirements: `REQ-DISPLAY-004`, `REQ-DISPLAY-007`, `REQ-FE-001`, `REQ-DOC-001`
- Open questions resolved: none; opened: none
- Supersedes / superseded by: supersedes in part [ADR-0145](0145-showcase-games-on-android-touch-controls-and-android-measurements.md) decision 3 (the platform of `ShowcaseActivity` in `FULL_WINDOW` "with the integer scaling of the showcase"); [ADR-0104](0104-showcase-module-and-neon-rally.md) decision 4 (whole factors) still holds on the desktop

## Context

The owner ran the showcase games on an Android phone: they play, but the frame (640 by 360 pixels for every game) is drawn at its own size in the middle of the screen, black around it.

The display path was read from the start to the screen. `AndroidDisplay` is created with an empty surface (`setSurface(0, 0)`); the renderer of the GL surface posts each size it gets (`AndroidRenderer.onSurfaceChanged`, `AndroidPlatform.resized`) as a `SURFACE_RESIZED` event, which the loop delivers at its next frame to `AndroidDisplay.resize`: the shared `DisplayState` takes the new surface and resolves the request again, at the start and after each rotation or split of the screen. `GlRenderBackend.present` reads the surface size and the presentation geometry of the platform at every frame (`GlChain.present` sets the viewport from them), and `AndroidPointer` maps each touch with the geometry current at its delivery. Nothing keeps an old scale or viewport: the regression tests below show the scale resolved again for each surface.

The cause is the scaling policy the showcase asks for. `DisplayOptions.initialRequest(ScreenMode, int, int)` (`lionengine-showcase/src/main/java/com/b3dgs/lionengine/showcase/DisplayOptions.java`, line 135 before this decision: `new DisplayRequest(screen, mode, window, ScalingPolicy.INTEGER, filters)`) requests `INTEGER`, as ADR-0145 decision 3 chose, and every later request of the options did the same. Under ADR-0006, `INTEGER` takes the largest whole factor at which the frame fits, and falls back to `FIT` only when the surface is smaller than the frame (`FrameScaling.of`). A phone held upright is 1,080 pixels wide (or 720): less than twice the 640 pixels of the frame, so the factor is 1, and the frame keeps its own size, 640 by 360 on 1,080 by 2,400, centered with black around. The same holds for half of a split screen (1,200 by 1,080: factor 1). Held in landscape (2,400 by 1,080) the factor is 3 and the frame fills the height; the activities keep no fixed orientation (ADR-0145 decision 2), so a phone with the automatic rotation off starts them upright. The engine follows its contract; the request was the wrong one for a phone.

## Decision

1. **The showcase on Android scales with `FIT`.** `DisplayOptions.initialRequest(ScreenMode, int, int)`, the start of `ShowcaseActivity`, requests `ScalingPolicy.FIT`: the largest scale that keeps the aspect, the frame centered, the remainder black (ADR-0006, the default of the engine). On a landscape phone of 2,400 by 1,080 the scale is 3 (1,920 by 1,080 at x 240, as with `INTEGER`), held upright 1.6875 (1,080 by 608 at y 896), on half of a split screen 1.875 (1,200 by 675 at y 202). The scale follows each surface the platform reports, at the start and after each change.
2. **The requests of the options keep the policy of the start.** `DisplayOptions` reads the scaling policy of the request the platform was created with and keeps it in every request it makes (a screen mode, a resolution, the CRT, a settings file read): `FIT` on Android, `INTEGER` on the desktop, whose start (`initialRequest(int, int)`, a window twice the frame) is unchanged.
3. **No engine change.** `DisplayState`, `FrameScaling`, the Android platform, the OpenGL renderer and the Android pointer keep their behavior; regression tests pin it: `DisplayStateTest.testFullWindowFillsEachSurface` and `testIntegerKeepsTheFrameSizeBelowTwice` (`platform-api`), `AndroidDisplayTest.testFullWindowFillsTheSurface` (`platform-android`, JVM), `DisplayOptionsTest` (`lionengine-showcase`).

## Options considered

- A (retained): `FIT` for the showcase on Android. The frame fills the screen in either orientation; at the common landscape sizes the scale is the same whole factor as before (3 on 2,400 or 2,340 by 1,080, 4 on 2,560 by 1,600), so the pixels stay sharp there; upright and on a split screen the scale is not whole, and nearest sampling gives some pixel columns one more device pixel than others.
- B: change `INTEGER` in the engine (for example, fall back to `FIT` when the whole factor is 1 on a larger surface). Changes an owner decision of ADR-0006 and the look of every desktop game that opts in, for a choice of one game family; rejected.
- C: lock the activities to landscape (`screenOrientation`). Fills a phone at a whole factor, but a fixed orientation is ignored on large screens from Android 16 (ADR-0145 decision 2), a split screen still gives factor 1, and the player loses the choice; not taken: the owner chose on 2026-12-10 to keep the orientation free, the frame fitting both portrait and landscape.
- D: `FIT` on the desktop full screen and full window too. Not asked; the desktop keeps the sharp whole factors of ADR-0104.

## Consequences

- Benefits: the frame fills the screen of a phone or a tablet on start and after every rotation or split; the touches map back with the same scale and offset (`AndroidPointer` reads the current geometry).
- Costs / constraints: a scale that is not whole when the phone is upright or the screen split (uneven pixel widths with nearest sampling); upright, a 16:9 frame still leaves black bands above and below, as any aspect-keeping scale must.
- Impact on tests and documentation (including Android/DEX compatibility): the tests named in decision 3; [`../features/android-frontend.md`](../features/android-frontend.md), "Showcase on Android" and its state; no API, dependency or Android API change. In the cloud container, with the Android SDK of its image, `:platform-android:testDebugUnitTest` (the JVM tests of `AndroidDisplay`) and `:showcase:assembleDebug` passed; no emulator runs there, so the device check (`ShowcaseActivityTest` on an emulator or a phone, upright and in landscape) stays with the android CI job and the owner ([`../android-compatibility.md`](../android-compatibility.md), "Android verification job").

## Assumptions

- `FIT` rather than a whole factor on Android: the report asks for the frame scaled to the screen area, and ADR-0006 makes `FIT` the default that fills a surface while keeping the aspect.
- The desktop keeps `INTEGER` (not named in the report).
- No fixed orientation (option C): the owner decided on 2026-12-10 to keep the orientation free, as ADR-0145 decision 2 states; the frame fits the surface in portrait and in landscape.
