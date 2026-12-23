# ADR-0485 — One clock, one way to read a render command, and the levels in a package of `composition`

- Status: ACCEPTED
- Date: 2026-12-23
- Decision makers: owner (answer "Apply all recommended" of 2026-12-22 to the options of `OQ-280` to `OQ-322`: option A of each question below) and agent (the details the batch chose, listed under "Details chosen by the batch" and left to the review of the pull request); the lead of the run decided to leave the views where they are and to ask again (decision 2, `OQ-332`)
- Related requirements: kept: `REQ-LOOP-007`, `REQ-NET-017`, `REQ-TEST-001`, `REQ-SPRITE-010`, `REQ-SPRITE-017`, `REQ-RASTER-008`, `REQ-EDIT-008`, `REQ-EDIT-014`, `REQ-SCENE-009`, `REQ-PERF-001`, `REQ-DOC-001`
- Open questions resolved: `OQ-294` (option A), `OQ-300` (option A, for the levels; the views are `OQ-332`), `OQ-319` (option A)
- Supersedes / superseded by: supersedes [ADR-0156](0156-read-path-of-the-command-buffer-and-primitive-camera-reads.md) decision 3 (the checked getters kept). Supersedes in part, for the reads of the command buffer: [ADR-0156](0156-read-path-of-the-command-buffer-and-primitive-camera-reads.md) decision 2 (the values of `read` stated by the getters), [ADR-0196](0196-blend-modes-of-render-command-entries.md) decision 2 (`getBlend(entry)`), [ADR-0223](0223-normal-maps-batch-3-signatures-light-height-and-backend-details.md) decision 1 (`getNormalMap(entry)`) and [ADR-0452](0452-guard-band-around-the-logical-frame-for-a-line-scroll.md) decisions 1, 4 and 6 (`GuardBand`, the getters without the guard, the guard as a component). Supersedes in part, for the name and the place of the time source only: [ADR-0037](0037-package-tree-per-module-callbacks-and-canonical-names.md) section 4 (`Clock` in `runtime`), [ADR-0038](0038-network-model-server-authority-snapshots-prediction.md) section 16, [ADR-0039](0039-network-protocol-transport-sessions-and-defaults.md) section 1, [ADR-0101](0101-network-transports-addresses-time-and-simulated-conditions.md) decisions 7 and 8, [ADR-0103](0103-network-sessions-join-liveness-tokens-and-statistics.md) decision 1, [ADR-0110](0110-network-server-information-lan-discovery-and-multicast-lock.md) decision 2, [ADR-0402](0402-edit-session-module-protocol-and-pairing.md) decision 8, [ADR-0403](0403-the-workspace-attached-to-a-running-game.md) decision 1, [ADR-0407](0407-fox-hop-attached-to-the-desktop-editor-on-android.md) decision 1 and [ADR-0466](0466-what-a-peer-can-make-a-server-do.md) decision 14 (`NetworkTime`). Supersedes in part [ADR-0383](0383-objects-of-a-level-in-composition.md) decisions 2 and 3 (the root package of `composition`). Completes [ADR-0482](0482-one-public-class-of-argument-checks.md) decision 5

## Context

- `composition` held in one package the wiring of the loop, the views, the levels, two adapters and `WorldScene`, clusters that do not use each other but for `WorldScene`, which uses the views (`OQ-300`, finding KIT-23).
- `runtime.Clock` and `network.NetworkTime` were the same interface under the same contract: monotonic nanoseconds, only differences meaningful, never a smaller value, called on the runtime thread (`OQ-319`, finding NET-15).
- `CommandBuffer` was read in two ways: `read(rank, RenderCommand)`, the path of the backends, and `getEntry(rank)` with 21 getters by entry, for tests, tools and examples. The zoom, the line table and the raster had no such getter, and the 50 methods of Sonar had pushed the guard band out of the class (`OQ-294`, finding PLAT-10).
- [ADR-0482](0482-one-public-class-of-argument-checks.md) left the hand-written argument checks of the render, editor and edit modules, of `composition`, `resources`, the examples and the showcase to a later batch.

## Decision

### The levels of `composition`

1. **The package `com.b3dgs.lionengine.composition.level` holds the levels**: `LevelChange`, `LevelObjectKind`, `LevelObjects`, `LevelOffset` and `LevelProgress`. It uses nothing of the root package, which does not use it. The module stays whole, and no member became public by the move.
2. **The views stay in the root package.** `WorldScene`, `WorldSceneBuilder` and `SceneMaps` use them, and the option keeps `WorldScene` in the root, where a package may use itself and its ancestors only, never a sub-package ([ADR-0015](0015-single-version-and-package-dependency-rule.md), [ADR-0037](0037-package-tree-per-module-callbacks-and-canonical-names.md) section 1). `composition.view` was tried and the build refused it (8 uses). What to do with them is `OQ-332`.

### One clock

3. **`com.b3dgs.lionengine.Clock`, in `core`, is the one time source**, `long nanoTime()`: the loop, the network, the edit session and the editor take it. `runtime.Clock` and `network.NetworkTime` are removed. A game gives `System::nanoTime`, or one clock to both the loop and the network, which then share one time line.
4. **The two test fixtures keep their names and their test JARs**, `ControllableClock` (`runtime`) and `ControllableNetworkTime` (`network`), and implement it.

### One way to read a render command

5. **`CommandBuffer.readEntry(int entry, RenderCommand target)`** reads an entry whole by its index in the order of submission, beside `read(int rank, RenderCommand target)`, which reads it in the order of drawing. `getEntry(rank)` and the 21 getters by entry are removed. Neither read allocates.
6. **A `RenderCommand` means the same with both reads: `getViewportX()` includes the guard.** This changes the contract of the removed `getViewportX(entry)`, which gave the viewport as set. Without a guard, the default, nothing differs; with one, subtract `getGuard()` to find the value set.
7. **The guard band is a value of the buffer**, `setGuard(int)` and `getGuard()`; the class `GuardBand` is removed. Its range, its default, its refusal and its lifetime (kept by `clear()`, lowered by `resize`) do not change.
8. **`getLogicalWidth()` and `getLogicalHeight()`** give the size of the logical frame of the buffer.

### The argument checks

9. **The modules left by ADR-0482 call `Checks`** under its rules: `render-api`, `render-awt`, `render-opengl`, `editor`, `editor-swing`, `edit`, `edit-live`, `edit-session`, `composition`, `resources`, `examples` and `showcase`. The same values are refused with the same exception; the texts take the form of ADR-0482.

### What a game changes

| Before | Now |
|---|---|
| `com.b3dgs.lionengine.composition.LevelChange`, `LevelObjectKind`, `LevelObjects`, `LevelOffset`, `LevelProgress` | the same names in `com.b3dgs.lionengine.composition.level` |
| `com.b3dgs.lionengine.runtime.Clock` | `com.b3dgs.lionengine.Clock` |
| `com.b3dgs.lionengine.network.NetworkTime` | `com.b3dgs.lionengine.Clock` |
| `clock::nanoTime` given to the network | `clock` (the former still compiles) |
| `commands.getX(entry)`, and the 20 other getters by entry | `commands.readEntry(entry, command)`, then `command.getX()`, the same name without argument |
| `commands.getX(commands.getEntry(rank))` | `commands.read(rank, command)`, then `command.getX()` |
| `commands.getEntry(rank)` alone | none: compare the values read at the rank |
| `commands.getViewportX(entry)` with a guard | `command.getViewportX() - commands.getGuard()` |
| `commands.getGuardBand().setColumns(n)` | `commands.setGuard(n)` |
| `commands.getGuardBand().getColumns()` | `commands.getGuard()` |

## Details chosen by the batch

- The Javadoc of `Clock` joins the uses of the two former interfaces; nothing of either contract is lost.
- The two fixtures stay two classes: `ControllableNetworkTime` can start at a given value, near `Long.MAX_VALUE` for example, `ControllableClock` starts at `0`.
- The names `readEntry`, `setGuard`, `getGuard`, `getLogicalWidth` and `getLogicalHeight`. The refusal of a guard keeps its text, `Guard outside [0, 320]: 321`.
- `LitEntries.read` reads whole entries, and stops at the first one above the layer of the last lighting stage.
- `RecordedCommand` of `test-support` still gives the left edge of a viewport without the guard, as the game set it.
- Every argument check of a `float` widens it: `Alpha must be in [0, 1]: 1.100000023841858` for `1.1F`.
- `LevelEdits` checks its two coordinates at once: `Position must be finite: x, y`.
- `LevelThemeGrid` of `editor-swing` calls `ThemeColors.quantize` of `scenery` in place of its copy.
- `DrawnEntries` (package `examples`): a helper of the examples that show what they have drawn, which makes a new holder at each read. A game does not read its command buffer.

## Options considered

- **Keep both reads of the buffer** (`OQ-294`, B). Not chosen: each new value of an entry had to be missing from one of them.
- **A viewport without the guard in `readEntry` only.** Rejected: one `RenderCommand` with two meanings.
- **Two interfaces of time** (`OQ-319`, B). Not chosen: a game wrapped its clock for the network.
- **One package in `composition`** (`OQ-300`, B). Not chosen.
- **`composition.view` with `WorldScene` in it.** Not done: it contradicts the words of the option the owner chose; asked as `OQ-332`.

## Consequences

- **Positive consequences:** one clock for a game, its sessions and its editor; every value of an entry read in one way, and a buffer with room for its next setters; `GuardBand` gone.
- **Costs / constraints:**
  - a game changes its imports and its calls by the table above;
  - code that reads the left edge of a viewport under a guard finds it moved;
  - in a frame that has a lighting stage, `LitEntries` now reads each entry whole up to the layer of the last lighting, or to the first normal map a lighting reads, where it called two or three getters. Not measured; it allocates nothing;
  - a game or a test that compares the text of an engine `IllegalArgumentException` changes it.
- **Impact on modules and APIs:** `core` gains `Clock`; `render-api` loses 23 methods of `CommandBuffer` and `GuardBand`, and gains five methods; `composition` gains a package. No dependency between modules changes.
- **Impact on tests and documentation (including Android/DEX compatibility):**
  - 1,253 calls of the tests rewritten by a script to 526 reads, 41 by hand; a test that compared the index given by `getEntry` compares the values of the entry; new: `RenderCommandExampleTest.testReadFirst`;
  - for the checks, 419 calls in 118 files take the place of 234 hand-written `throw`s and 18 check methods; one test changed the text it expects (`ImportCommandTest.testArguments`);
  - 14 files of `android/` follow the new names. No JDK API is added.
  - Editor impact: `GameAttachment` takes a `Clock`; the editor modules follow, their behavior unchanged.

## Validation

The options are decided by the owner's answer of 2026-12-22; the details above await his review in the pull request. `mvn verify` passed on the batch, and the platform tests of `render-awt` and `render-opengl` under a virtual display, on the tree of the reads.

- `OQ-300` is, after `OQ-307` ([ADR-0480](0480-level-gestures-without-a-toolkit-one-inspector-and-views-of-the-edited-state.md)), the second question whose chosen option the package rule did not allow whole. Open: `OQ-332`, the views.
- Left, the simple checks of the modules no batch took, about 35: the platform, input and codec implementations, `audio-javasound`, `graphics-imageio`, `test-support` and the Android modules. So are those of `Parameter`, `ParameterBuilder`, `JsonWriter` and `AsyncRequest` of `core`, named by ADR-0482.
- Left on purpose, the checks `Checks` has no form for: a message that holds more than the name and the value (`EditorRegistry`, `Views`, `LevelData`, `LiveObjects`, `Problem`...), a pair of `double` that must be positive or three values and more (`PerspectiveLayer`, `Shapes`, `DepthLayer`, `LineScroll`), and a condition beside the `null` test (`Operation`, `ReplayResult`, `InputStates`...).
- Not checked: the Android build by Gradle, its lint and the emulator (the files of `android/` were compiled with `javac`), JDK 25 and Sonar.
