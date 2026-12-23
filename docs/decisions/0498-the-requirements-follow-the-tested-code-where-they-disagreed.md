# ADR-0498 — The requirements follow the tested code where they disagreed

- Status: ACCEPTED
- Date: 2026-12-23
- Decision makers: owner (answer "do all recommended" of 2026-12-23 to the list of the rows that disagreed with the code, each with its recommended option) and agent (the check of each row against the code and its test, and the wording of each row)
- Related requirements: changed: `REQ-LOOP-005`, `REQ-LOOP-006`, `REQ-MAP-014`, `REQ-MAP-020`, `REQ-MAP-022`, `REQ-ECS-007`, `REQ-EDIT-008`, `REQ-EDIT-009`, `REQ-EDIT-012`, `REQ-MP-004`, `REQ-CORE-006`, `REQ-STD-009`, `REQ-STD-018`, `REQ-UI-004`, `REQ-RASTER-005`, `REQ-FLOOR-001`, `REQ-FLOOR-003`, `REQ-TECH-002`, `REQ-SUPPORT-001`, `REQ-NET-014`; not changed here: `REQ-MAP-015`, `REQ-MAP-019`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

The rewrite of the documents to the present state ([ADR-0497](0497-the-documents-state-the-present-and-the-records-are-opened-by-number.md)) found requirement rows that said something else than what the tested code does. A requirement is a contract of the owner, so none was corrected then: the owner received the list, with a recommended option for each row.

## Decision

1. **The rows below follow the tested code.** The code does not change. Each row keeps its identifier, its priority and its status.
2. **Two other rows go the other way.** For `REQ-MAP-015` and `REQ-MAP-019` the code changes, in a batch of its own whose record is [ADR-0499](0499-a-failed-load-of-a-map-leaves-the-sheet-group-unchanged.md). This record does not touch them.

| Row | It said | It says | Code and check |
|---|---|---|---|
| `REQ-LOOP-005` | the default loop combines frameskipping and extrapolation | the loop skips frames, draws with `alpha` between two steps and extrapolates nothing | `GameLoop`; `GameLoopTest.testCatchUp`, `testAlphaBounds` |
| `REQ-LOOP-006` | an extrapolation greater than 1 must not reduce the accuracy | the render receives only `alpha`, in `[0, 1)`, and the real elapsed time; no state computed for presentation is an input of the next step | `GameLoop`; `GameLoopTest.testIndependentOfCadence`, `testAlphaBounds` |
| `REQ-MAP-014`, `REQ-MAP-020` | slope heights in `[0, 1]` | slope heights in `[-1, 2]` | `Slope.isHeight`, `Tileset.setSlope`, `TilesetSchema`; `SlopeTest.testRange`, `TileMapSlopeTest`, `TilesetLoaderTest` |
| `REQ-MAP-022` | the range of the two rows above, widened | the range of the two rows above, which now state it too; the rest was right and stays | the same |
| `REQ-ECS-007` | events `onAdded` and `onRemoved` | events `onTraitAdded` and `onTraitRemoved` | `TraitListener`; `WorldEventTest` |
| `REQ-EDIT-008` | a level refers to particle emitters, lights, backgrounds and music | no light: the engine has no light file to name | `LevelReferences`; `LevelReaderTest` |
| `REQ-EDIT-009` | only `edit-live` and the editor modules depend on `edit` | `edit-session`, `showcase-editor` and `examples` too; `edit-session` is under the same rules as `edit-live` | the POMs; `scripts/check-modules.py` |
| `REQ-EDIT-012` | an extension registers document types, views, inspectors, tools, panels, validators and commands | an extension registers document types with their readers, which check the files, views, inspectors and the data of the game | `EditorRegistry`; `EditorRegistryTest`, `EditorRegistryLevelsTest`, `BombEditorTest` |
| `REQ-MP-004` | `multiplayer` does not depend on a platform, and nothing depends on it | it depends on `platform-api`, for the multicast lock of a host, on no platform implementation; the examples and the games depend on it | the POM, `Host`; `HostTest.testMulticastLock` |
| `REQ-CORE-006` | the default sink writes errors and warnings | the default sink writes every message of an enabled level, errors and warnings by default | `Log`, `SystemErrSink`; `LogTest.testDefaults`, `testIsEnabled`, `SystemErrSinkTest` |
| `REQ-STD-018` | a mover steps from the top of a slope onto a solid shape at most half its width above its bottom | from the slope onto a solid tile at most `k * (width / 2 + move) + 1e-6` m above its bottom | `TilePushOut.stepTop`; `SlopeCollisionTest.testWalkOverHills`, `SteepSlopeCollisionTest.testWalk` |
| `REQ-UI-004` | the focus hidden by a press without hover comes back at the next direction | `confirm` and a hovering pointer entering a focusable widget bring it back too | `UiScreen.update`, `PointerGesture`; `UiScreenTest.testFocusShown` |
| `REQ-RASTER-005` | a line scroll costs no more than one row copy per shifted line | one row copy and one edge fill per shifted line, plus one copy of the viewport when lines show other lines ([ADR-0280](0280-the-line-scroll-budget-counts-the-edge-fill-in-its-reference.md)); the benchmark reports a miss of the raster budgets beyond 20 % | `AwtLineScroll`; `AwtRasterBenchmarkTest`, `AwtLinesBenchmarkTest` |
| `REQ-FLOOR-001` | nothing is accumulated | the scroll is never accumulated; the drift term is kept from one frame to the next, wrapped | `PerspectiveLayer.update`; `PerspectiveLayerTest.testDrift`, `PerspectiveLayerPhaseTest` |
| `REQ-FLOOR-003` | no more than the same image drawn unscaled | the same, the benchmark reporting a miss of this comparison beyond 20 %; the 0.2 ms have no tolerance | `AwtLinesBenchmarkTest` |
| `REQ-TECH-002` | Maven 3 or higher | Maven 3.9.0 or later | the enforcer rule of `b3dgs-parent` |
| `REQ-SUPPORT-001` | the macOS and Windows ARM64 jobs block | they block when they run their build, and are optional when GitHub gives them no runner ([ADR-0399](0399-a-full-build-job-without-a-runner-is-optional.md)) | the job `required` of `build.yml` |
| `REQ-STD-009` | the order of the batches of the further traits, those done included | what `traits` provides, then the order of the traits that are not built | `CollisionSystem`, `Collidable`, `Steerer`; the tests of the rows it names |
| `REQ-NET-014` | a `PacketProtection` stage is planned, not declared yet | the packets are not encrypted, and that stage is not declared | the module `network`; `NetworkChecksTest`, `NetworkJoinTest` |

## Options considered

- **The rows follow the tested code (chosen):** the feature pages, the code and its tests already agree with one another.
- **The code follows the rows:** kept for `REQ-MAP-015` and `REQ-MAP-019` only. For the others it would take away what the engine does and tests, or ask for parts that no batch plans.
- **The rows left as they were:** an agent that starts from a requirement would build against the engine.

## Consequences

- Positive consequences: a requirement, its feature page, the code and the tests say the same thing.
- Costs / constraints: a light in a level, and the tools, panels and commands of an editor extension, are no longer required. The records that planned them ([ADR-0333](0333-engine-native-level-format.md), [ADR-0334](0334-desktop-editor-on-swing-and-flatlaf.md)) stay as they are, and the "Not done" sections of `level-format.md` and `desktop-editor.md` name what is missing.
- Impact on modules and APIs: none.
- Impact on tests and documentation (including Android/DEX compatibility): no test changes. The rows, their traceability, and the documents that repeated the former words: `overview.md` (the loop), `contracts.md` (the default log sink) and `modules.md` (`showcase-editor` depends on `edit`). No Android impact.

## Validation

Decided by the owner's answer of 2026-12-23. Each row was read against the code and the test named above; no build was run for this record, which changes documents only.

- Not covered by a test of its own: the exact bound of the step off a slope (`REQ-STD-018`; the walks over the hills only pass through it), and the hidden focus brought back by a hover (`REQ-UI-004`; the test covers a direction and `confirm`).
