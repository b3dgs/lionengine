# ADR-0342 — Game data of the editor registry and the editor launchers of the showcase games

- Status: PROPOSED
- Date: 2026-12-10
- Decision makers: agent, for the points [ADR-0334](0334-desktop-editor-on-swing-and-flatlaf.md) decision 5 and [ADR-0341](0341-command-line-of-the-editor-schema-export-and-validate.md) leave to batch 3 of [`../features/editor-command-line.md`](../features/editor-command-line.md); to be reviewed by the owner in its pull request, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-010`, `REQ-EDIT-012`, `REQ-EDIT-001`, `REQ-EDIT-009`, `REQ-EDIT-002`
- Open questions resolved: none (the "Open points" of the feature page: where the editor extensions of the showcase games live)
- Supersedes / superseded by: none

## Context

Batch 1 of [`../features/editor-command-line.md`](../features/editor-command-line.md) left three engine formats out of `validate`, because their reader needs what a game gives: a sprite sheet (`lionengine.sheet`) reads its image through an image cache, a bindings file (`lionengine.bindings`) names the actions of the game, an auto-tiling rules file (`lionengine.autotile`) is read against the tile count of its tileset. The showcase games are compiled by the Android build (`android/showcase` copies `lionengine-showcase/src/main/java` but a list of desktop sources), which leaves the desktop-only `editor` out: a shared showcase source cannot name `EditorExtension`. The module rules say that no module depends on `showcase`. Batch 2 published the schemas of the format readers without closing them, closing being package-private to `core`.

## Decision

1. **Game data in the editor registry.** `EditorRegistry` holds, besides the formats and the trait factories, what a game gives to the engine readers: resource roots (`addRoot(folder)`), the actions of the game (`addAction(action)`), and the tile count of the tileset of each auto-tiling rules file (`addTileCount(rules, tileCount)`, the key of the rules file in its resources). One game per launcher: two games would declare the same action ids and rules keys, so `validate` runs each game launcher over the folder of its game.
2. **Resources of a data file.** A data file under a folder whose path ends with a registered root is read with the resources of that folder and its path below it as the key; any other file with the resources of its own folder and its name, as before. The root of a showcase game is the path of the package of its `Game` class (`com/b3dgs/lionengine/showcase/bog`), so a sheet finds its image and the rules file its key as the game loads them.
3. **The three formats.** `EngineExtension` registers `lionengine.sheet` (read by `SheetLoader` with an `ImageCache` over a headless texture store that keeps no pixel, and the `ImageIoDecoder` of `graphics-imageio` for `jpg`, `jpeg` and `bmp` besides the `png` and `gif` decoders of the engine; a missing or broken image is an error on the member `image`), `lionengine.bindings` (read by `Bindings.read` against the actions of the registry; with none, an action of the file is an error of the engine) and `lionengine.autotile` (read by `AutoTileRulesLoader.load` with the tile count of the registry; a rules file without one is an error naming its key), each with the schema its reader publishes. `editor` adds `input-api`, `tilemap`, `render-api` and `graphics-imageio` to its dependencies.
4. **Schemas closed when registered.** `Schema.close()` of `core` becomes public (`@since 11.0.0`): a holder that publishes a schema without a registry closes it; closing is idempotent and covers the nested objects. `EditorRegistry.addFormat(format, schema, reader)` closes the schema it registers, so the schemas of the engine formats are closed from their registration in an editor registry on; the readers still publish them open until their module closes them (left to a later engine change, outside the files of batch 3).
5. **Game launchers.** `EditorLauncher.run(args, extensions...)` launches with the standard streams in UTF-8 and exits with the exit code; the `main` of a game launcher is `EditorLauncher.run(args, new EngineExtension(), new GameEditor())`, and `EditorLauncher.main` calls it with `EngineExtension` alone.
6. **The showcase launchers live in a new desktop module `showcase-editor`.** `lionengine-showcase-editor` (Java 25, `jdk.version` 25, headless, root package `com.b3dgs.lionengine.showcase.editor`) holds one `EditorExtension` with its `main` per showcase game (`NeonRallyEditor`, `PearlPuffEditor`, `FoxHopEditor`, `StarMothEditor`, `GrimHollowEditor`, `BogAndBoneEditor`) and the test that validates every data file of `showcase` with them. It depends on `showcase`, `editor`, `core`, `resources`, `render-api` and `input-api`; nothing depends on it. The module rule "No module depends on `examples` or `showcase`" gains this one exception. A showcase game exposes what its extension needs through public static methods of its `Game` class (`getActions()`, and for Bog and Bone `getTileCounts(resources, textures)`), which the game code does not call, its behavior unchanged.
7. **The example of a per-game launcher** (`REQ-EDIT-012`) is `BombEditor` in the package `ecs` of `examples`, next to the object definition example whose trait factories it registers through the same code as the example (`ObjectDefinitionExample.register`); `examples` adds `editor` to its dependencies, as `examples` may use every module.

## Options considered

### A: a desktop module `showcase-editor` (chosen)

The Android build leaves it out by its `jdk.version` (the `sharedModules` filter of `android/settings.gradle.kts`) and `android/showcase` copies only the sources of `showcase`; `scripts/check-modules.py` checks its row. Cost: a module, and an exception to the rule that no module depends on `showcase`; the extensions sit in one package and reach the game through public accessors.

### B: desktop sources of `showcase` (next to its desktop launchers)

Rejected: `showcase` would depend on `editor`, and the list of desktop sources of `android/showcase/build.gradle.kts` would have to grow with each game, outside the files of the batch; `editor` would join the classpath of every showcase game.

### C: the test sources of `showcase`

Rejected: a test-scope dependency on `editor` is refused by rule 4 of `scripts/check-modules.py` (`showcase` does not depend on `editor` in main scope), and a launcher a developer runs is no test.

### D: one package per game in the new module (the package of each game)

Rejected: split packages, each needing a second `package-info.java`, against the package rule of [`../implementation-guide.md`](../implementation-guide.md) (no module creates a sub-package named like another module's root); it would have reached the package-private constants of each game.

## Consequences

- **Positive consequences:** every data file of `examples` and `showcase` that has an engine reader is validated, the sheets with their images, the bindings with the actions of the game, the auto-tiling rules with the tile count of their tileset; a game writes a launcher of a few lines; the Android build is unchanged.
- **Costs / constraints:** one game per launcher run; `validate` walks `*.json` only, so the `.autotile` files are checked when named on the command line ([`OQ-275`](../open-questions.md), opened); the showcase games carry public accessors for their editor launchers.
- **Impact on modules and APIs:** a new desktop module `showcase-editor` and its row; `editor` gains four dependencies; public `Schema.close()`; `EditorRegistry` `addRoot`, `getRoots`, `addAction`, `getActions`, `addTileCount`, `getTileCount`; `EditorLauncher.run`; `getActions()` on the six showcase `Game` classes and `getTileCounts` on that of Bog and Bone.
- **Impact on tests and documentation (including Android/DEX compatibility):** `SchemaTest.testClosedByHolder`, `GameFormatsTest`, `EditorRegistryTest`, `DataFileTest`, `BombEditorTest`, `ShowcaseDataTest`; desktop only, left out of the Android build, which compiles the showcase sources unchanged but for the accessors, written with the APIs the games already use.

## Validation

To be reviewed by the owner in the pull request of batch 3 of [`../features/editor-command-line.md`](../features/editor-command-line.md); until then the choices stand as PROPOSED and reversible.
