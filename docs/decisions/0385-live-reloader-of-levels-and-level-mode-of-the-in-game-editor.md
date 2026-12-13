# ADR-0385 — The live reloader of levels and the level mode of the in-game editor: the game's callbacks, the objects of a level built again, placing in the game

- Status: ACCEPTED
- Date: 2026-12-12
- Decision makers: project owner (2026-12-12: every recommended option of [`level-format.md`](../features/level-format.md), decisions 1 to 27); agent for the names and the details below that the page leaves to its batch 12 (owner decision of 2026-12-12), reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-004`; keeps `REQ-EDIT-007`, `REQ-EDIT-009`
- Open questions resolved: none
- Supersedes / superseded by: none; applies decisions 25 and 26 (option A) of [`level-format.md`](../features/level-format.md) and [ADR-0335](0335-in-game-editor-for-developers-and-players.md) decisions 1 to 3, over [ADR-0349](0349-edit-live-module-and-changes-between-steps.md), [ADR-0354](0354-in-game-editor-selection-inspector-and-controls.md) and [ADR-0382](0382-operations-of-a-level-document-in-edit-live.md); extends decision 6 of [ADR-0354](0354-in-game-editor-selection-inspector-and-controls.md) for a game that sets a level

## Context

[ADR-0335](0335-in-game-editor-for-developers-and-players.md) decision 2 has a live reloader per format, the levels' rebuilding their objects; decisions 1 and 3 let the developer place, move and remove objects in the running game, on the desktop and by touch. Decision 25 of [`level-format.md`](../features/level-format.md) brings them with the level format in this phase, and decision 26 decides how a running game follows its level: the changed cells set in the maps the game created, the objects of the last build removed and built again by the builder the game gives, a change of the layers, a tileset or the size refused and reported. The groups of the gestures are those of `LevelEdits` ([ADR-0382](0382-operations-of-a-level-document-in-edit-live.md)). The maps of a level are `TileMap`s of `tilemap` created by `LevelMaps` of `level` ([ADR-0381](0381-tile-maps-of-a-level.md)); the builder is `LevelObjects` of `composition` ([ADR-0383](0383-objects-of-a-level-in-composition.md)). The row of `edit-live` in [`../architecture/modules.md`](../architecture/modules.md) allows `level` but neither `tilemap` nor `composition`, and the batch adds no edge. The page leaves the names and the rules of detail to its batch 12.

## Decision

1. **The game's callbacks.** `LevelGame` (public interface of `edit-live`): `setCell(String layer, int tx, int ty, int tile, int orientation)` sets a cell in the map of a tile layer (`maps.getMap(layer).set(tx, ty, tile, orientation)`, tile `-1` and orientation `0` for an empty cell), `long[] build(Level level)` creates the objects of a level and returns their IDs in its order (`LevelObjects.build(level)`), `setLevel(Level level, long[] objects)` gives the game the level shown and the IDs of its objects (its shapes, properties and references are the game's to follow; a game that lists its objects for the interface lists them again here). So `edit-live` depends neither on `tilemap` nor on `composition`, and a game with its own maps or builder follows its levels the same way.
2. **The reloader.** `LevelReloader implements LiveReloader` (public, final): `LevelReloader(ResourceKey key, Level level, long[] objects, Schema properties, World world, LevelGame game)`, over the level the game loaded, the IDs its build returned (copied), the schema of its level properties (`null` for none), its world; `getLevel()` and `getObjects()` (a copy). The game registers it for `LevelReader.FORMAT`. At the start of a turn, for the document of its key only, `reload` reads the new level (`LevelReader.read(root, properties, null)`), then:
   - **Refused structure.** A level of another width, height or tile size, another number or order of layers, a layer of another name or kind, or a tile layer of another tileset is refused with an `IllegalArgumentException` whose message starts with `Level size, layers or tilesets changed, load the scene again: ` and ends with the key; nothing reaches the game, the reloader keeps its level and objects, and the editor reports it ([ADR-0349](0349-edit-live-module-and-changes-between-steps.md) decision 7). The game loads its scene again to show such a change.
   - **Cells.** Each cell that differs from the cells the reloader set last is given to `setCell`, layer by layer from the bottom, row by row from the bottom. The reloader keeps its own copy of the cells, built from the level at its creation and updated after each cell the game accepted, so a cell a map refused is given again by the next change.
   - **Objects.** When the records of the objects of the level differ from those of the last build (definition, name, position, values, in the order of the level), `build` is called first; then the objects of the last build still alive or pending are removed from the world and the world is flushed; the new IDs are kept. No other object of the world is touched. A build refused (its exception reported) or returning `null` (an `IllegalArgumentException`) leaves the objects of the last build in place and the reloader's level unchanged, the cells already set staying set, so the next change builds again. A change of the cells, shapes, properties or references only builds nothing: painting keeps the objects and the frame steady.
   - **The level given.** Then `setLevel(level, ids)`, a copy of the IDs, at every reload of its document.
3. **The level of the interface.** `LiveObjects.setLevel(ResourceKey key, List<LevelObject> definitions)`, with `getLevel()` and `getDefinitions()` (unmodifiable copy, empty before): the game sets the key of its level file and the definitions it offers to place, before `openInterface`, and lists each object of the level with the key of the level and, as id, the index of the object in the order of the level (the order of the IDs of its build), its box centered on it. An object moved keeps its index, so a list built again after each reload keeps the selection.
4. **The level mode** (package-private `LevelMode` of the interface). With a level set, a press of the pointer that no screen took:
   - on an entry of the level selects it and shows the **page of the level** in the inspector, instead of the page of its file; held and moved more than `ListBox.DRAG_DISTANCE` (4) pixels on an axis from the press, it drags: the outline of the selection follows the pointer; the release posts one group, `LevelEdits.moveObject`, to the position of the object plus the distance the pointer moved, converted to meters through the view of the camera, not snapped; the outline goes back to its entry at the next update;
   - on no entry sets the **point of placing**, drawn as a square of `LiveObjects.EFFECT_SIZE` (16) pixels in the outline color, and shows the page of the level (without a level, the press clears the selection, as [ADR-0354](0354-in-game-editor-selection-inspector-and-controls.md) decision 6);
   - on an entry of another file selects it as before, and forgets the point.
   The page of the level holds a label of its key, a label of the selected object (its name, else the key of its file, else its registry id), a `REMOVE` button, enabled with an object selected, which posts `LevelEdits.removeObject` and clears the selection, a `PLACE` label, and one button per definition offered, labeled as an object and enabled with a point, which posts `LevelEdits.addObject` of the definition (its file or registry id, name and values) at the point, at the end of the **last object layer** of the level, so that no object changes its index. Rows past the capacity of a page go to its next pages, as the page of a file. Each gesture is one group of the document of the level, built over a `LevelEdits` kept for the revision of the document, posted to the inbox, applied between two steps, kept in the journal of the run and followed by the `LevelReloader`; a group that cannot be built (no object layer, an index the level no longer holds) is reported and posts nothing. With a mouse and on touch alike: a tap selects or sets the point, a finger held and moved drags.
5. **Package-private changes.** `ObjectPicker` draws the outline at an offset (`setOffset`, `getId`); `PageBuilder.fill` is package-private for the page of the level; the `Inspector` shows the page of the level for its key and gives it the buttons it does not handle; `LiveInterface` creates the mode, calls it after the selection, refreshes it each update and draws the point. The class documentation of `LiveEditor` describes the mode; no public signature of `LiveEditor` changes.
6. **Threads and allocation.** Runtime thread only, with the world, the maps and the editor. The reloader allocates at the rate of the changes (the level read again, the IDs of a new build); the mode allocates a group per gesture and the label of the selected object when the selection or the revision changes, nothing per update and frame otherwise.
7. **Example.** `LevelEditExample` (package `examples.edit`, its level `edit/level/yard.json` with its provenance): a headless loop over a level of the examples, its map created by `LevelMaps`, its two crates built by `LevelObjects`, a player that is not part of the level; after step 10 the runtime thread builds a move of the first crate and a cell set over the document, a worker thread posts them; before step 11 the crate is built again at its new position, the cell set in the map, the player untouched; the journal of the run replays on the level file.

## Options considered

### A: the game's callbacks, `edit-live` without new edge (chosen)

The game gives what sets a cell and what builds the objects, as decision 26 says ("the builder the game gives"). `edit-live` keeps the edges of its row; a game with other maps or another builder follows its level the same way. Cost: the game writes three short methods.

### B: `edit-live` gains `tilemap` and `composition`

The reloader would take the `LevelMaps` and the `LevelObjects` directly. It adds two edges to the row of `edit-live` (an architecture change, [ADR-0330](0330-engine-editor-scope-and-organization.md) decision 7), and ties the in-game editor to one builder. Rejected; reversible by a later ADR if every game uses them.

### C: the whole scene loaded again for each change

Decision 26, option B: rejected by the page (the player and the camera reset at each change).

### The details of batch 12 (owner decision of 2026-12-12: the agent chooses the most reasonable reversible option)

- **The objects built again only when their records changed** (chosen) rather than at every change: a painted cell then keeps the objects in place.
- **Build, then remove, then flush** (chosen) rather than remove first: a build the game refuses leaves the objects of the last build where they were.
- **The tile size is part of the size** that is refused (chosen): the maps are placed with it ([ADR-0381](0381-tile-maps-of-a-level.md)).
- **The reloader's own copy of the cells** (chosen) rather than reading the maps: `edit-live` has no map, and a cell a map refused is given again.
- **Placed in the last object layer** (chosen) rather than in the layer of the selection or a layer the game names: appending to the last object layer changes no index of the objects listed, so the selection and the IDs of the game stay valid until the reload; a level without object layer is reported.
- **The drag threshold of the list boxes** (chosen): `ListBox.DRAG_DISTANCE`, the distance at which a press becomes a drag in `ui`, the same with a mouse and a finger; no snapping in the game, the level tab of the desktop editor snapping to its grid.
- **The definitions offered as `LevelObject` templates** (chosen): the game gives its object kinds and files with their names and values, the position replaced by the point.
- **The level set before the interface opens** (chosen): the mode is built with the interface, as its pages.

## Consequences

- **Positive consequences:**
  - a running game follows its level between two steps: cells painted without rebuilding, objects built again with the game's builder, a structural change refused with a message that says to load the scene again;
  - the developer selects, drags, places and removes the objects of the level in the game with a mouse or a finger, each gesture one undo step of the level document and one entry of the journal.
- **Costs / constraints:**
  - an object of the level is a new object of the world after each change of the objects: the game finds its objects through `setLevel`, not through IDs kept before;
  - a change of the size, layers or tilesets needs the scene loaded again.
- **Impact on modules and APIs:** `edit-live` gains the public types `LevelGame` and `LevelReloader` and the methods `LiveObjects.setLevel`, `getLevel` and `getDefinitions`; no module edge and no signature of another module changes.
- **Impact on tests and documentation (including Android/DEX compatibility):**
  - `LevelReloaderTest` (cells, objects built again with another object of the world untouched, each refused structure, a refused build, an object already gone, another file, the arguments, a change through the editor applied only at the delivery of the inbox), `LevelModeTest` (select, drag with its threshold, place, remove, with a mouse and on touch, the refusals, another entry, no level, no allocation) of `edit-live`, and `LevelEditExampleTest` of `examples`;
  - shared code at the Java 21 level: `ArrayList`, `List.copyOf` (verified on API 26), `instanceof` with a pattern, a lambda of a private functional interface; no API above API 26. The Android verification job builds and dexes `edit-live`; its device test is unchanged.

## Validation

Accepted on 2026-12-12: decisions 25 and 26 are those the owner took on [`level-format.md`](../features/level-format.md) that day, over the accepted [ADR-0335](0335-in-game-editor-for-developers-and-players.md); the names and the details of decisions 1 to 7 are taken by batch 12 under the owner decision of 2026-12-12 and reviewed in its pull request.
