# Edit live

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Change the definition files of a running game between two steps in a development build, follow the changes in the emitters and objects built from them, pause, step and slow its world, and keep the journal of the run

- Module: `edit-live`
- Types: `LiveEditor`, `EditProfile`, `LiveReloader`, `ParticleReloader`, `ObjectReloader`, `SheetReloader`, `BackgroundReloader`, `WaterReloader`
- Example: `LiveEditExample`, `SheetReloadExample`, `BackgroundReloadExample`
- Since: 11.0.0

On the runtime thread, `new LiveEditor(loop.getInbox(), resources, List.of(editFormats), new SaveStore(storage), log)`; put `editor.getProvider()` first in the resources the loaders read, so that what is built after an edit is right by itself, and `register(format, reloader)` per format. The reloaders give a change to what is alive: `ParticleReloader.add(key, emitter)`, `ObjectReloader(resources, registry, world).add(key, objectId)`, `SheetReloader(resources).add(key, sheet, sprite)`, `BackgroundReloader.add(key, background)`, `WaterReloader.add(key, water)`; take out what you close with `remove`. A change they cannot follow (other cells, other layers or images) is refused for all. From any thread, `post(key, group[, merge])`, `postUndo(key)`, `postRedo(key)`, applied before the next step; a refusal is `getLastRefusal()` and a warning in the log. Step the world only when `beginStep()`, called once per step, is `true`: `pause()`, `step()`, `resume()`, `setSlowdown(LiveEditor.HALF)`. `save()` and `close()` write the journal, which the command `apply` of the editor writes to the project files. More: `features/in-game-editor.md`

## Select an object or an effect of a running game by the pointer, through the view of its camera, and change the values of its file in an inspector built from the schemas, with a mouse or a finger, with a controls bar to pause, step, slow, undo, redo, save and close

- Module: `edit-live`
- Types: `LiveEditor`, `LiveObjects`, `LiveFrontEnd`
- Example: `LiveEditExample`
- Since: 11.0.0

List what the editor may select in `new LiveObjects(traitRegistry)`: `addObject(file, objectId, x, y, width, height)` (a box by center and size in meters) and `addEffect(file, id, x, y)`, kept current with `move(index, x, y)` or `clear()`. `editor.openInterface(theme, cache, textures, objects, LiveFrontEnd.MOUSE, width, height)` (the logical frame, at least 320 by 180; `TOUCH` for a finger: basic parameters, larger rows) opens it over the game and pauses its world. Once per step, before `beginStep()`, `editor.update(uiInput, view, seconds)` with a `CameraView` sampled by the game: `true` when the pointer is the editor's. Once per frame, `editor.render(commands, view, layer)`. `closeInterface()` saves the journal and resumes. More: `features/in-game-editor.md`

## Build the change of one gesture on a level file as a checked group of patches, for the in-game editor and the desktop level tab: cells painted or erased, the level resized, objects and shapes placed, moved and removed, the values of an object set and reset, layers added, removed, moved and renamed, the marks of cells painted, entries, checkpoints and exits placed, changed and removed

- Module: `edit`
- Types: `LevelEdits`, `LevelEdits.Cell`, `LevelEdits.Mark`
- Example: `LevelEditExample`
- Since: 11.0.0

`new LevelEdits(document.getRoot())` (package `edit.level`) over a level document at one revision; each method returns the `OperationGroup` of one gesture, to apply (`EditDocument.apply`, `Journal.apply`) or to post (`LiveEditor.post`). Cells: `setCells(layer, List.of(new LevelEdits.Cell(tx, ty, tile, orientation)))` (tile `-1` empties), `setMarks(layer, List.of(new LevelEdits.Mark(tx, ty, mask)))`, `resize(width, height)` from the bottom-left corner. Objects: `addObject`, `removeObject(layer, index)`, `moveObject(layer, index, x, y)` (meters), `setValue(layer, index, "/game:health/points", jsonValue)`, `resetValue`. Shapes: `addShape`, `removeShape`, `moveShape`, `movePoint`. Layers: `addLayer`, `removeLayer`, `moveLayer(from, to)`, `renameLayer`. Entries, checkpoints and exits: `addEntry`, `setEntry`, `removeEntry` and the like. Each change follows a `test` of the old value, so a journal replayed on a changed level applies only where it still fits. More: `features/level-format.md`

## Follow the level of a running game while its in-game editor changes it: the changed cells set in the game's tile maps, the objects of the level built again with the game's builder, a change of the size, layers or tilesets refused; select, drag, place and remove the objects of the level in the game, with a mouse or a finger

- Module: `edit-live`
- Types: `LevelReloader`, `LevelGame`, `LiveObjects`
- Example: `LevelEditExample`
- Since: 11.0.0

The game implements `LevelGame`: `setCell(layer, tx, ty, tile, orientation)` sets a cell of its map (tile `-1` for an empty cell), `build(level)` creates the objects of a level and returns their IDs in its order (`levelObjects.build(level)`), `setLevel(level, ids)` takes the level shown, `setMarks(...)` the marks of a cell. Then `editor.register(LevelReader.FORMAT, new LevelReloader(levelKey, level, ids, propertiesSchema, world, game))`: it sets the changed cells, builds the objects again when they changed and removes the old ones; a change of the size, tile size, layers or tilesets is refused: load the scene again. For the interface, `liveObjects.setLevel(levelKey, List.of(definitions))` before `openInterface`, each object listed with `addObject(levelKey, index, x, y, width, height)`, its index in the order of the level: a press selects it, a drag moves it, a definition button places one at the last point pressed, `REMOVE` removes it. More: `features/level-format.md`

## Lay out the interface pages of a running game where they are drawn, its menu following their file

- Module: `edit-live`, `ui` (package `ui.file`)
- Types: `PagesReloader`, `LiveObjects`, `Pages`
- Example: `PagesEditExample`
- Since: 11.0.0

For a menu created with `PagesLoader`, in the development profile only: `reloader.add(key, pages)` on a `PagesReloader` registered with `editor.register(PagesDefinition.FORMAT, reloader)`, the edit format of the pages among those of the editor (`new EditFormat(PagesDefinition.FORMAT, PagesDefinition.getSchema(), (root, resources, key) -> PagesDefinition.read(root))`), and `objects.setPages(key, pages)` before `openInterface`. While the interface is open, draw the screen of the menu below the editor and do not update it. A drag moves or resizes a widget, confirm selects the next one, the directions move it by a pixel. `pages.follow(definition)` alone gives a menu new places and texts, never other widgets

## Follow from outside the game what its in-game editor applies, post the groups of the desktop editor to it, and show a line of the session over the game, in a development build

- Module: `edit-live`
- Types: `LiveEditor`, `LiveListener`
- Example: `LiveListenerExample`
- Since: 11.0.0

`editor.addListener(listener)` on the runtime thread: `onApplied(document, journalGroup, remote)` after each group applied, `onRefused(key, group, refusal)` for each remote group refused. `editor.postRemote(new JournalGroup(path, revision, baseHash, group))` from any thread posts a group made outside the game, applied by the replay rule of the journal at the start of the next turn; a format without reloader is refused. `getDocuments()`, `getJournalGroups()`, `getReloadedFormats()`; `setNotice(text)` shows a line in the controls bar. A `GameSession` does all of this for the desktop editor. More: `features/editor-attachment.md`

## Let the players of a released game change only what it allows: the `player-editable` parameters of the files it names and the operations it declares on the objects it lists in its levels, checked when a player makes a change and when a patch is read

- Module: `edit-live`
- Types: `PlayerScope`, `LevelOperation`
- Example: `PlayerScopeExample`
- Since: 11.0.0

`new PlayerScope()` on the runtime thread: `allowFile(key)` opens the `player-editable` parameters of a file; `allowLevel(levelKey, List.of(definitions), EnumSet.of(LevelOperation.PLACE, LevelOperation.MOVE), kindsRegistry)` opens operations (`PLACE`, `MOVE`, `REMOVE`, `VALUES` for the `player-editable` values) on the objects listed, never on the cells, shapes, layers, size or properties; `addPlayerLevel(key, template)` gives the player a level built from a shipped one; then `close()`: no later change. `check(document, group)` throws an `IllegalArgumentException` naming the first operation out of scope; `isAllowed`, `isLevel`, `getPlayerLevels`. More: `features/player-editor.md`

## Keep the changes of a player in the storage of the game, one patch per document, and serve the shipped data with them replayed when the game loads it, what no longer applies after a game update skipped, reported, then dropped at the next save

- Module: `edit-live`
- Types: `PlayerPatches`
- Example: `PlayerPatchExample`
- Since: 11.0.0

`new PlayerPatches(new SaveStore(storage), shippedResources, List.of(editFormats), closedScope)`; the game reads its data with `new Resources(patches.getProvider(), shippedProviders...)`: a file with a patch, or a level of the player, is served with its changes replayed, every other one from the next providers, so the loaders change nothing. After a game update, a change whose base differs is skipped when it no longer fits, and dropped at the next save. `getReport(key)` (a `ReplayResult`), `getError(key)` (an unreadable patch: the shipped file is served), `hasPatch(key)`, `reset(key)` deletes the patch. More: `features/player-editor.md`

## Let a player change their game in it, through the in-game editor limited to what the game allows, in the game's language, the changes saved into the patches of the player and found again after a restart

- Module: `edit-live`
- Types: `LiveEditor`
- Example: `PlayerEditExample`
- Since: 11.0.0

`new LiveEditor(inbox, patches, strings, log)`, the resources of the game holding `patches.getProvider()` first; then the interface of the rows above, limited by the scope: the `player-editable` parameters labelled in the `StringTable` of the game, the operations allowed on the level, a bar with undo, redo, close and a status line. `save()`, `closeInterface()` and `close()` rewrite the patch of each document changed. A change out of scope is refused (`getLastRefusal()`). The strings files of the game give `LiveEditor.STRING_UNDO` (`edit.undo`), `STRING_REDO`, `STRING_CLOSE`, `STRING_REFUSED`, `STRING_REMOVE`, `STRING_PLACE`, and `STRING_OBJECT` followed by the name of each definition (`edit.object.crate` for `objects/crate.json`). More: `features/player-editor.md`
