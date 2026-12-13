# ADR-0390 — Fox Hop on the level format

- Status: ACCEPTED
- Date: 2026-12-13
- Decision makers: project owner (2026-12-12: every recommended option of [`level-format.md`](../features/level-format.md), decisions 1 to 27); agent for the names and the details below that the page leaves to its batch 13 (owner decision of 2026-12-12), reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-008`, `REQ-EDIT-003`
- Open questions resolved: none
- Supersedes / superseded by: none; applies decision 27 of [`level-format.md`](../features/level-format.md) (option A) to Fox Hop ([ADR-0133](0133-fox-hop-the-platform-game-showcase.md)); builds on the importer of [ADR-0386](0386-importers-of-tiled-and-ldtk-levels-and-the-command-import.md), the builder of [ADR-0383](0383-objects-of-a-level-in-composition.md), the tile maps of a level of [ADR-0381](0381-tile-maps-of-a-level.md), the tileset file of [ADR-0388](0388-tileset-file-of-the-engine.md) and the game data of levels of [ADR-0384](0384-level-and-tileset-formats-in-the-editor.md)

## Context

Decision 27 of the page converts Fox Hop's meadow: imported with the command `import` and the import table of its launcher, its object kinds registered by the game with their schemas (a monster's `kind` a choice), the game loading the level and building its objects with the builder of batch 5, played the same (its headless tests unchanged and green), its Tiled map and tileset removed. The page leaves to the batch which objects of the meadow become objects of the level and which stay shapes, where the kinds live, how the game wires the reader, the maps and the builder, and the names.

## Decision

1. **The import.** The meadow was imported once with `FoxHopEditor import levels/meadow.tmj levels` (exit `0`, 2 files written, 0 lines to review): the level `levels/meadow.json` (`lionengine.level`: the tile layer `tiles`, then the object layer `objects`) and the tileset file `levels/meadow-tiles.json` (`lionengine.tileset`), the names the importer gives, kept as it wrote them. `levels/meadow.tmj` and `levels/meadow.tsj` leave the game; the provenance record of the folder tells the conversion.
2. **Objects and shapes.** Objects of the level, built by `LevelObjects`: the 12 monsters, the registry id `foxhop:monster` with their value `kind`, and the 4 rigid bodies, the object files `levels/post.json` and `levels/light-crate.json` they named by their property `definition`. Shapes, read by the game by their name as it read the Tiled types: `start` (a point), `den`, the 41 `coin` and 2 `heart` cells, `plank`, `lift`, `crate` and `loop` (rectangles). The props, the coins, the hearts, the den and the loop stay shapes because the game uses their rectangle (the course of a plank or a lift, the cell of a coin, the size of a loop) and an object of a level has a position only.
3. **The object kinds, registered by the game.** `meadow.LevelKinds` (package-private) builds the `Registry<LevelObjectKind>` of the level: `foxhop:monster`, its schema one required choice `kind` of `hedgehog`, `beetle`, `bee` and `bat` (the names of `Kind` in lower case), its factory reading the kind and returning a kind that creates the monster through a spawner of the life (`Actors.addMonster`, which now returns the ID). `Game.getLevelObjects()` (public, with `Game.MONSTER`) gives the same ids and schemas to the editor, its kinds refusing to create an object.
4. **The import table, in the launcher.** `FoxHopEditor` gives the editor the kinds (`setLevelObjects(Game.getLevelObjects())`) and three entries: type `monster` to `foxhop:monster`; type `body` with `definition` `post` to `levels/post.json`, with `light-crate` to `levels/light-crate.json`. No level property schema and no sprite of a kind (the folder holds no sheet file).
5. **Loading.** `Level.load` reads `levels/meadow.json` with `LevelReader.load`, no level property and the check of the builder (`LevelObjects.check`, `Physics.check`: the trait factories of the bodies over a world of their own and the kinds above, creating nothing), creates its map with `LevelMaps.create` in the sheet group of the assets and keeps the map of `tiles`, closed by `Assets.release` as before. The game `Level` reads its model: the cells as designed, the spawns, the bodies (their file names) and the definition files read once, the shapes by name.
6. **Building.** At each life, where the monsters were created, the builder creates the monsters and the bodies in the world of the life (`Level.build` over `LevelObjects`, the trait registry of `Physics`, which now registers `lionengine:transformable` beside `lionengine:rigid-body` as the builder requires), then the props, the loops and the den as before; `Physics.add(Level, long[])` keeps the IDs and the files of the bodies for the in-game editor. The bodies are now created before the props; nothing the tests observe changes.
7. **Tests.** Fox Hop's tests run unchanged on the new files but for the two that built their input as Tiled objects (`LevelTest.testRefused`, `PhysicsTest.testMissingDefinition`): they build the same input as a level model, their assertions unchanged. `Level.getStart()` and `getDen()` return the record `Level.Area` (`x`, `y`, `width`, `height`, `getCenterX`, `getCenterY`) in place of `TiledObject`. In `editor`, `ImportedLevelsTest.testShowcase` no longer imports Fox Hop's map, which is gone; the others stay.

## Options considered

### Which objects become objects of the level

- **Option A, the monsters and the bodies (chosen).** The objects the game creates in its world from one position; the import table needs three entries.
- **Option B, the props as object kinds too.** Rejected: a kind is created from a position only, and a plank and a lift need the rectangle of their course; the importer gives no size to an object of an entry.

### Where the kinds are declared

- **Option A, by the game, given to the launcher through `Game.getLevelObjects()` (chosen).** One schema for the game and the editor, as decision 27 asks.
- **Option B, in the launcher.** Rejected: the game would declare its kind a second time.

### Where the builder runs in a life

- **Option A, in place of the creation of the monsters (chosen).** The monsters keep their order and their IDs right after the fox.
- **Option B, after the props.** Equal for the tests; A keeps the monsters first, as the level lists them.

## Consequences

- **Positive consequences:**
  - the meadow is a level file of the engine, checked by `validate` with its launcher, round tripped by the editor, and the in-game editor of batch 14 can reload it;
  - Fox Hop exercises the reader, the tile maps, the tileset file, the check and the builder of phase E5 in a played game.
- **Costs / constraints:**
  - the level can no longer be opened in Tiled; it is edited with the level tab of the editor (batches 10 and 11) or by hand;
  - the definition files of the bodies are read twice when the level loads: by the check of the reader and by the game `Level`, which keeps the check that a missing file is refused when the level is read.
- **Impact on modules and APIs:** `showcase` gains the dependency `level` ([`level-format.md`](../features/level-format.md), "Dependencies"); `Game.getLevelObjects()` and `Game.MONSTER` in the showcase (no engine API). The Android showcase receives `level` through `composition` and `edit-live`, with no change of its Gradle build.
- **Impact on tests and documentation (including Android/DEX compatibility):**
  - `ShowcaseRoundTripTest` counts one `lionengine.level` and one `lionengine.tileset`; `ShowcaseDataTest.testFoxHopLevel` (the level validated alone with its launcher, a monster of an unknown kind refused at its value); `ShowcaseGameDataTest.testFoxHopLevel` (the kinds, the choice and the import table);
  - the showcase is a shared source of the Android showcase application: `level` is a shared module built by the Android verification job, so the meadow loads the same on Android.

## Validation

Accepted on 2026-12-13: decision 27 is the option the owner took on [`level-format.md`](../features/level-format.md) on 2026-12-12; the details of decisions 1 to 7 are taken by batch 13 under the owner decision of 2026-12-12 and reviewed in its pull request.
