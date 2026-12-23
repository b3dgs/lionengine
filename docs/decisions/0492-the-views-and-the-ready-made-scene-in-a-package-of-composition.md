# ADR-0492 — The views and the ready-made scene in a package of `composition`

- Status: ACCEPTED
- Date: 2026-12-23
- Decision makers: owner (answer "Apply all recommended" of 2026-12-23 to the seven open questions: the recommended option of the question below) and agent (the details the batch chose, listed under "Details chosen by the batch" and left to the review of the pull request)
- Related requirements: kept: `REQ-CORE-005`, `REQ-SCENE-001`, `REQ-MP-001`, `REQ-CAM-009`, `REQ-DOC-001`
- Open questions resolved: `OQ-332` (option A)
- Supersedes / superseded by: supersedes [ADR-0485](0485-one-clock-one-read-of-an-entry-and-the-levels-in-a-package-of-composition.md) decision 2 (the views stay in the root package) and, in part, [ADR-0151](0151-world-scene-game-wiring-and-the-platformer-demonstrator.md) decision 1 (the package of `WorldScene` and `WorldSceneBuilder` only); keeps [ADR-0031](0031-runtime-defaults-loop-calibration-inbox-scenes-platform-lifecycle.md) section 3 (`View` in the module `composition`) and [ADR-0037](0037-package-tree-per-module-callbacks-and-canonical-names.md) section 1

## Context

[ADR-0485](0485-one-clock-one-read-of-an-entry-and-the-levels-in-a-package-of-composition.md) gave the levels of `composition` their package and left the views in the root: `WorldScene` uses them, the option chosen then kept it in the root, and a package may use itself and its ancestors only (ADR-0037 section 1). `OQ-332` asked whether the scene should move with the views.

## Decision

1. **The package `com.b3dgs.lionengine.composition.view` holds the views and the ready-made scene**: `View`, `Views`, `ViewFrame`, `ViewRenderer`, `SplitLayout`, `WorldScene`, `WorldSceneBuilder` and the package-private `SceneMaps`.
2. **The root package holds only what wires a game**:
   - the wiring: `GameWiring`, `LoopHook`, `BackgroundAudioPause`;
   - the launch: `GameLaunch`, `LaunchOptions`, `GameFactory`, `GameContext`;
   - the saved document: `SavedDocument`;
   - the adapters over a world: `WorldFollowLookup`, `DepthObjects`.
3. **The three packages are independent**: the code of the root, of `composition.view` and of `composition.level` uses none of the two others. Their Javadoc links across.
4. **Only the package changes**: no member became public, and no signature and no behavior changed.

### What a game changes

Its imports, nothing else:

| Before | Now |
|---|---|
| `com.b3dgs.lionengine.composition.SplitLayout` | `com.b3dgs.lionengine.composition.view.SplitLayout` |
| `com.b3dgs.lionengine.composition.View` | `com.b3dgs.lionengine.composition.view.View` |
| `com.b3dgs.lionengine.composition.ViewFrame` | `com.b3dgs.lionengine.composition.view.ViewFrame` |
| `com.b3dgs.lionengine.composition.ViewRenderer` | `com.b3dgs.lionengine.composition.view.ViewRenderer` |
| `com.b3dgs.lionengine.composition.Views` | `com.b3dgs.lionengine.composition.view.Views` |
| `com.b3dgs.lionengine.composition.WorldScene` | `com.b3dgs.lionengine.composition.view.WorldScene` |
| `com.b3dgs.lionengine.composition.WorldSceneBuilder` | `com.b3dgs.lionengine.composition.view.WorldSceneBuilder` |

## Details chosen by the batch

- `SplitLayout`, which the option does not name, moved too: `Views` uses it.

## Options considered

- **The views stay in the root with `WorldScene`** (`OQ-332`, B). Not chosen: the root would keep two unrelated groups, and the move after the release would break every game that uses a view.

## Consequences

- **Positive consequences:** each package of `composition` has one subject, and the build refuses a use of `composition.view` or `composition.level` by the root, or of one by the other.
- **Costs / constraints:** a game that uses a view or `WorldScene` changes its imports. The wiring can no longer use the ready-made scene: a class that needs both belongs to `composition.view` or to the game.
- **Impact on modules and APIs:** `composition` only; no dependency between modules changes.
- **Impact on tests and documentation (including Android/DEX compatibility):** the six test classes of the views and of the scene moved with them, unchanged; eight classes of the examples change their imports; no file of the showcase or of `android/` names a moved class. No JDK API is added. Editor impact: none, one Javadoc text of `editor`.

## Validation

The option is decided by the owner's answer of 2026-12-23; the detail above awaits his review in the pull request. `mvn verify` passed on the batch. Not run by the batch: the platform tests, JDK 25, Sonar and the Android build.
