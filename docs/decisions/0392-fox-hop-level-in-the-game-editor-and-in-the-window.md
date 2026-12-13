# ADR-0392 — Fox Hop's level edited in the game and in the window; the recipes of the guide

- Status: ACCEPTED
- Date: 2026-12-13
- Decision makers: project owner (2026-12-12: every recommended option of [`level-format.md`](../features/level-format.md), decisions 1 to 27); agent for the names and the details below that the page leaves to its batch 14 (owner decision of 2026-12-12), reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-004`, `REQ-EDIT-012`, `REQ-DOC-001`
- Open questions resolved: none
- Supersedes / superseded by: none; applies decisions 25 and 26 (option A) of [`level-format.md`](../features/level-format.md) to Fox Hop ([ADR-0133](0133-fox-hop-the-platform-game-showcase.md)), over the reloader and the level mode of [ADR-0385](0385-live-reloader-of-levels-and-level-mode-of-the-in-game-editor.md) and the level on the level format of [ADR-0390](0390-fox-hop-on-the-level-format.md); the window part uses the level tab of [ADR-0389](0389-level-tab-of-the-desktop-editor.md) and [ADR-0391](0391-level-tab-objects-shapes-values-and-import.md)

## Context

Batch 13 put Fox Hop on the level format: its meadow is `levels/meadow.json`, its monsters and rigid bodies are objects of the level built at each life by `LevelObjects`, its start, den, coins, hearts, props and loop are named shapes. Batch 12 gave the in-game editor the `LevelReloader` and the level mode of its interface, which a game wires through `LevelGame` and `LiveObjects.setLevel`. Batch 14 of the page wires them in Fox Hop's in-game editor ([`in-game-editor.md`](../features/in-game-editor.md), "The showcase game"), looks at the meadow in the desktop editor, and writes the recipes of the guide. The page leaves to the batch which objects Fox Hop lists, what the game does with a changed level, the definitions it offers, the scale question of `BombEditor` raised by batches 9 to 11, and the recipes.

## Decision

1. **The follower.** `meadow.LiveLevel` (package-private) implements `LiveReloader` and `LevelGame` for Fox Hop. The in-game editor registers it for `lionengine.level` and gives the editor the level edit format, `LevelReader.read` checked by the builder's check of the game (`Physics.check`: the trait factories of the bodies and the object kinds of `LevelKinds`), so the document of the level opens and each group is checked as the game reads the file. It builds a `LevelReloader` over the level the game follows and the IDs of the last build, in the world of each life (a new reloader when the stage starts over). `setCell` sets the cell in the map of the layer `tiles` (any other layer refused); `build` follows the level then creates its monsters and bodies with the game's builder in the world of the life; `setLevel` keeps the new IDs. The reloader's refusal of a changed size, layers or tileset is reported by the editor and changes nothing.
2. **What the game does with a changed level.** `Level.follow(level)` makes the new level the level of the game: its objects, spawns, bodies, definition files, start, den, coins, hearts, props and loops are read again from it, its cells become the cells as designed that `restore()` puts back. It builds a level beside the current one first, so a level the game refuses (no start, two dens, an unknown monster kind, a body of another folder) changes nothing; the map is not touched by it, the editor having set the changed cells. The cells and the objects take effect at once (the monsters and the bodies built again, the other objects of the world untouched: the fox, the hearts, the den, the props and the loops), the shapes at the next life, which the stage builds from the level followed. `Physics` keeps the IDs of every object of the last build (`getLevelIds()`) and replaces the bodies it lists (`replace`), so the reloader of the body definition files of the editor is bound again to them.
3. **The level of the file comes back.** The changes of the editor are the editor's: nothing is written to the project, and the journal of the run is saved to the writable storage as before. When the play scene ends and the editor closes, `LiveLevel.close()` gives the game the level of the file back, so the next run starts from the file, as its documents do.
4. **What the interface lists.** The monsters of the level, with the key of the level and their index in it, at the place of their object in the world, their box that of the object (a monster defeated or gone is not listed); they come after the rigid bodies and before the effects, so a press on a monster selects the monster and the dust at the feet of the fox still wins over the puff of its landing. The rigid bodies stay listed by their definition files, as before this batch, so a press on a crate still opens the page of `levels/light-crate.json`, whose half width changes in the game; the level tab of the desktop editor moves and removes a body.
5. **What it offers to place.** Six definitions: a monster of each kind (`hedgehog`, `beetle`, `bee`, `bat`: the registry id `foxhop:monster`, the value `kind`, the name the kind's name, so that the four buttons tell themselves apart) and a rigid body of each definition file (`levels/post.json`, `levels/light-crate.json`). A definition placed in the level is built at once; a body so placed is listed by its file like the others.
6. **Fox Hop in the window.** `FoxHopEditor` is unchanged: its scale (32 pixels a meter) is that of the cells of `levels/meadow-tiles.json`, so the grid of the level tab falls on the tiles (a test says it), its object kinds and import table are those of batch 13. The meadow opens in the level tab with its tiles drawn as the game draws them, the monsters as markers labeled `foxhop:monster` (the launcher gives no sprite for a kind: the folder of Fox Hop holds no sheet file, and a marker does not show the value `kind`, which the inspector of the selected object does), the coins and the other shapes outlined with their names, and the palette of the definitions (the two body files and `foxhop:monster`). The sky and the parallax background of the game are not drawn: the level format has no render layer (the gap of batches 9 and 10, left to a later change of the format).
7. **The scale of `BombEditor` (batches 9 to 11).** Kept at 16 pixels a meter, not raised to 32. The hills of the examples (`composition/level/hills.json`, tileset cells of 16 pixels) and the sprite of the hero are drawn at 16; a launcher gives one scale to its whole project, so 32 would draw them twice as large as their game does, and the grid of the hills would stop meeting their tiles to meet those of the meadow files of the examples (`level/meadow.json`, `tilemap/tileset/meadow.json`, cells of 32), whose own tests and `LevelPreviewExample` give 32. A test (`BombEditorTest.testScaleMeetsHills`) states both sizes. A scale for each level (a member of the level format, or a launcher answering by file) would be an engine change request; none is raised.
8. **The recipes of the guide.** "Extending the editor for a game" gains the game data of levels (the schema of the level properties, the object kinds and their schemas, the import table, the scale that meets the tiles, the check of a launcher with `validate` and `import`) and the in-game side (the follower of a level, `LiveObjects.setLevel`); a new recipe loads a level of the engine's format and builds its objects (`LevelReader.load`, `LevelMaps.create`, `LevelObjects`, with `LevelFileExample`, `LevelSceneExample` and Fox Hop).

## Options considered

### How the game follows a changed level

- **Option A, the level the game holds becomes the new one, checked first (chosen).** The next life is built from what the editor shows; one place reads a level (the constructor), `follow` reuses it.
- **Option B, only the cells and the objects of the world follow.** Rejected: the next life would build the level of the file again, a monster moved in the editor returning at the first death.
- **Option C, the whole scene loaded again for each change.** Rejected by decision 26 of the page.

### What the interface lists

- **Option A, the monsters as level objects, the bodies by their files (chosen).** Keeps the pages of the body files the in-game editor already offered ([`in-game-editor.md`](../features/in-game-editor.md) batch 6); the objects a game creates from a registry id are the ones the level mode moves and removes.
- **Option B, every object of the level with the key of the level.** Rejected: a body would lose its definition page, which the pointer could no longer reach (the entries are picked last listed first).
- **Option C, both entries for a body.** Rejected: the two boxes are one on top of the other, so one entry is unreachable.

### The scale of `BombEditor`

- **Option A, 16, kept (chosen).** See decision 7.
- **Option B, 32.** Rejected: the hills and the hero would be shown at twice their size.
- **Option C, a scale for each level file.** An engine change request; not needed by a showcase game or an example, which have one scale each.

## Consequences

- **Positive consequences:**
  - the meadow is edited in the game as in the window: a cell painted, a monster moved, placed or removed in the running game is seen at the next turn, undone, kept in the journal that `apply` replays, and the next life starts from it;
  - Fox Hop exercises the reloader, the level mode and the level edit format of the engine in a played game, with headless tests;
  - the guide shows both halves of a game's levels.
- **Costs / constraints:**
  - the level the game holds is mutable in a development build (`Level.follow`), its derived data replaced as a whole;
  - a monster or a body built again restarts at its place: the bodies of the level all do, even for the change of a monster;
  - a body is not moved or removed with the pointer in the game, only in the window or by a group posted to the level;
  - the shapes take effect at the next life, not at once.
- **Impact on modules and APIs:** the showcase only: `LiveLevel` (package-private), `Level.follow`, `Level.getModel`, `Level.build(level, world, traits, kinds)`, `Physics.replace`, `Physics.getLevelIds`, `LevelKinds.getName`; no engine API, no module edge (`showcase` already depends on `edit-live`, `level` and `composition`). `FoxHopEditor` unchanged. `BombEditor.PIXELS_PER_METER` documented, unchanged.
- **Impact on tests and documentation (including Android/DEX compatibility):**
  - `LiveLevelTest` (the monsters and bodies built again and the fox kept, a cell painted and undone, a monster removed and one placed, a shape moved, a refused resize, the level of the file given back, a drag of a monster by the pointer), `LiveEditTest.testExposed` (the monsters listed, the definitions), `ShowcaseGameDataTest.testFoxHopLevelScale` and `BombEditorTest.testScaleMeetsHills`;
  - the in-game editor is development-only and the showcase is shared with the Android application: `LiveLevel` uses `Arrays` and the engine's own types only; the touch front-end reaches it through the same `LiveEditing`;
  - the window of Fox Hop checked under `xvfb-run` with a screenshot, and the game launched with `--debug` with its editor open, looked at (checks, not tests);
  - the guide, the page `level-format.md`, the area "Editor" of [`../engine-features.md`](../engine-features.md) and [`../features/editor.md`](../features/editor.md) updated.

## Validation

Accepted on 2026-12-13: decisions 25 and 26 are the options the owner took on [`level-format.md`](../features/level-format.md) on 2026-12-12; the details of decisions 1 to 8 are taken by batch 14 under the owner decision of 2026-12-12 and reviewed in its pull request.
