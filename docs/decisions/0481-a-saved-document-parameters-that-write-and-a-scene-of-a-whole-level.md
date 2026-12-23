# ADR-0481 — A saved document over the save store, parameters that write, and a scene of a whole level

- Status: ACCEPTED
- Date: 2026-12-23
- Decision makers: owner (answer "Apply all recommended" of 2026-12-22 to the options of `OQ-280` to `OQ-322`: option A of each question below) and agent (the details each batch chose, listed under "Details chosen by the batch" and left to the review of the pull request)
- Related requirements: changed: `REQ-SAVE-005`, `REQ-SAVE-006`; kept: `REQ-SAVE-007`, `REQ-EDIT-002`, `REQ-SCENE-001`, `REQ-MAP-005`, `REQ-MAP-008`, `REQ-DEPTH-001`, `REQ-DOC-001`
- Open questions resolved: `OQ-297` (option A), `OQ-310` (option A), `OQ-322` (option A)
- Supersedes / superseded by: supersedes in part [ADR-0048](0048-composition-dependencies-and-skeleton-declaration.md) decision 1 (the dependencies of `composition`, which gains `resources`), [ADR-0151](0151-world-scene-game-wiring-and-the-platformer-demonstrator.md) decisions 1, 5 and 6 (one tile map, set at the creation, drawn at the origin under the layers of the game), [ADR-0193](0193-save-data-batch-4-showcase-games-keep-their-settings.md) decisions 4 and 6 (`SettingsFile` and `SaveOnBackgroundExample` as lifecycle listeners, a failed write logged at each save) and [ADR-0443](0443-the-next-level-preloaded-and-changed-in-one-step.md) decision 1 (a game that changes its level draws its maps itself); completes without changing them [ADR-0189](0189-save-data-writable-storage-json-writer-and-save-store.md) decision 6 (the save store), [ADR-0331](0331-parameter-schemas-of-definition-factories.md) decision 1 (a parameter declared once), [ADR-0250](0250-two-and-a-half-d-depth-a-shared-projection-depth-layers-and-parallax-by-depth.md) decision 4 and [ADR-0471](0471-shared-helpers-adopted-and-the-file-header-declared-once.md) decision 11 (`Projection.setCamera(Camera, alpha, z)`, which stays)

## Context

- The showcase and Lionheart Remake wrote the same class around `SaveStore`, and `SaveOnBackgroundExample` held a third copy: encode, write when the bytes changed, write when the application goes to the background, take the defaults for a file that cannot be read (`OQ-310`, finding USE-9). A schema declared a member for its read only, so a game wrote its file by hand beside it, and one bad member lost the whole file.
- A save folder that cannot be created was an exception in each launcher, then a store that was `null` in the game (USE-5, the part on saves).
- A level of the engine format gives one tile map per tile layer, and `WorldScene` held one map, set at its creation (`OQ-297`, KIT-7).
- `Projection.setCamera(Camera, alpha, z)` was called by its tests only (`OQ-322`, GFX-22).
- To-do of the review report: `Parameter` and `ParameterBuilder` held the same 25 fields, and the reading helpers were in the declaration class (FOUND-13).

## Decision

### A file a game keeps

1. **`SavedDocument<T>` (`composition`) is a file of a `SaveStore` held as a value**: read once, in its constructor, then `get()`, `set(value)` and `save()`. `save()` encodes the value and writes it only when its bytes differ from those last read or written. A file that is missing, or refused in both its copies, gives the defaults with one warning; a read from the backup is logged. The game never stops on its file.
2. **`attach(platform)` saves the document when the application goes to the background**, until `detach()`: the document is a `LifecycleListener`.
3. **`SaveCodec<T>` (`resources`) is the `SaveDecoder<T>` with `encode(value)`.** Two equal values must give the same bytes.
4. **`composition` depends on `resources`**, for these types.
5. **`SettingsFile` of the showcase is a `SaveCodec`** and its `keep` returns the `SavedDocument`; `SaveOnBackgroundExample` holds one too. The settings files keep their bytes.

### A folder that cannot be used

6. **`SaveStore.openOrOff(gameId, log)` and `openOrOff(folder, log)` always give a store.** When the folder cannot be created or written, the store is off: one warning tells the cause, the saves are kept in memory until the game ends, and the game runs the same code. It is the shape of `JavaSoundBackend.openOrSilent` ([ADR-0464](0464-audio-api-and-mixer-hardening.md) decision 4).
7. **`SaveStore.isOff()` tells it**, for a game that shows "saving is off". A folder that stops accepting files later does not turn it on: `write` throws, as before.

### Parameters

8. **`Parameter.write(writer, value)` writes the member that `read` reads back equal**: its name and its value, in the object open in the `JsonWriter`. A value the read would refuse is refused before anything is written.
9. **`Parameter.readOr(configuration, fallback, log)` is the lenient read**: where `read` throws a `DefinitionException`, it gives the fallback and logs one warning.
10. **A parameter and its builder share one `Declaration`**, package-private, that holds what the parameter is and its constraints; its description and its flags are in an immutable `Presentation`. `ValueReaders` holds the readers of lists, ranges, maps, keys and registry ids, and `ValueChecks` owns the messages. No public declaration changes, and the 27 JSON Schemas the editor exports are the same files.

### A scene and a depth

11. **`WorldSceneBuilder.level(maps, ground, collision)` and `WorldScene.setLevel(maps, ground)` show every tile layer of a level**, in the order of the level, with the layers of the game over the layer named as the ground. The ground and its marks are handed to the collision system while the scene is in the stack. `setLevel` replaces the maps of the scene between two steps, after a `LevelChange` for example.
12. **`WorldScene` draws a tile map where it is placed** (`TileMap.setPlacement`), where it drew it at the origin. A map at the origin is drawn as before.
13. **`Projection.setCamera(Camera, alpha, z)` stays and has its compiled example**, `DepthCameraExample`: a scene in depth that follows the 2D camera of a game with its shake and its zoom.

## Details chosen by the batch

### The lenient read and the write of a parameter

- Kept by `readOr`, with nothing logged: every member the strict read accepts, and the declared default of an optional member that is missing.
- Replaced by the fallback, whole: a member of the wrong type, a value outside its constraints, a required member that is missing. One bad element of a list or a map replaces that list or map, not the rest of the file.
- Reported: one `WARNING` per refused member, `Value not read, fallback used: <name>`, with the `DefinitionException` (source, line, column, path, reason).
- A member that no parameter reads is ignored as long as the game does not call `checkAllRead()`. The fallback is not checked and may be `null`.
- `write` checks the value as when read, by reading back the JSON value it made. A refused one is an `IllegalArgumentException` whose cause is the `DefinitionException`.
- Not checked by `write`: `notBelow` and `sameCount`, which need the other member.
- `null` writes no member for an optional parameter without default, and is refused for any other. The default is written as any value.
- Forms: a color `#RRGGBB` when opaque, else `#AARRGGBB`; a range of two equal numbers as one number; an object (`Configuration`) as it was read. A map that skips its comment refuses the key `comment`.

### The saved document

- Messages, each followed by the path of the file, at the level `WARNING`: `File not read, defaults used: `, `File read from its backup: `, `File not saved: `. The showcase said `Settings not read, defaults used: `, `Settings read from their backup:` and `Settings not saved: `. A first start logs one warning, as before.
- Any unchecked exception of the codec refuses a copy, and so does a codec that returns `null`.
- A write that fails is logged once until a save succeeds; `save()` answers `false` each time. It was logged at each checkpoint.
- A file read from its backup, or refused, is not written again at once: only when the value changes.
- `attach` on a document already attached is an `IllegalStateException`. The key of a backup (`.bak`) is refused.
- `SaveCodec` is beside `SaveDecoder`, not in `composition`: a game may give it to the store directly.

### The store that is off

- The warning: `No folder to save in: saving is off, the saves are lost when the game ends`, with the cause. A `SavedDocument` does not log the missing file of such a store again.
- The folder is checked by a file written in it and deleted (`check*.part`, never listed): the permissions alone do not tell a read-only volume or an administrator on every system.
- A `null` folder, which Android gives while its storage is not available, is off. A game id that is not valid still throws.

### The scene

- Entries are still presented by ascending render layer: `TileMap.setLayer` wins over the order of the level.
- `setLevel` acts at once when the scene is in the stack, else when it enters. It does not close the maps it replaces. An unknown ground is an `IllegalArgumentException`, nothing changed.
- There is no `level(maps, ground)` without a collision system: `setLevel` on a scene without one does it.
- The marks and the ground are taken back on exit only when the collision system still has them.

## Options considered

- **`Parameter.write` alone** (`OQ-310`, B) or **nothing** (C). Not chosen: each game writes the same class again.
- **`WorldScene` stated as the scene of a game of one map** (`OQ-297`, B). Not chosen: a level drawn in the editor has several layers.
- **Remove `setCamera(Camera, alpha, z)`** (`OQ-322`, B). Not chosen: a game would read the center of the view, the shake and the zoom at each frame.
- **The declared default as the only fallback of `readOr`.** Rejected: a required member has none.
- **A store that is off and ignores the writes.** Rejected: a save and a load within one session would no longer work.
- **`Files.isWritable` for the check of the folder.** Rejected: it does not tell a read-only volume reliably.

## Consequences

- **Positive consequences:** the settings of a game are a record, a codec and three calls; each member of the file is named and bounded once; one bad member costs that member; a level with a foreground is shown and changed by the ready-made scene.
- **Costs / constraints:** a game that uses `composition` brings `resources`, which `graphics` already brought. `Parameter.write` allocates: for a save, not for a frame.
- **A change of behavior:** a map with a placement, given to `WorldScene`, moves on the screen to its place.
- **Impact on modules and APIs:** additions only in `core`, `resources` and `composition`; no public member is removed. In the showcase, `SettingsFile.keep` returns another type.
- **Impact on tests and documentation (including Android/DEX compatibility):** new: `ParameterWriteTest`, `SaveStoreFolderTest`, `SavedDocumentTest`, `WorldSceneLevelTest` with its allocation test, `DepthCameraExampleTest`, `SaveOnBackgroundExampleTest.testBadMember`, `LevelSceneExampleTest.testRestoreTiles`. Examples: `SaveOnBackgroundExample`, `SaveStoreExample`, `LevelSceneExample`, `DepthCameraExample`. `FileStorageProvider` calls `File.createTempFile` and `Files.delete`, both below the Android minimum.

## Validation

The options are decided by the owner's answer of 2026-12-22; the details above await his review in the pull request, the meaning of the lenient read first. `mvn verify` passed, and the schemas exported before and after the change were compared file by file.

- Left: the launchers do not call `SaveStore.openOrOff` yet. The desktop launcher of the showcase and its Android activity still catch the exception and give no store; a later batch of this run owns the launchers.
- Left: no game shows "saving is off" to its player. It takes a text in the six languages of a game.
- Left: `SettingsReader` of the showcase keeps its own lenient reads, its games declaring no schema for their settings; and the copy of Lionheart Remake is in its repository.
- Not checked in this batch: the Android build, a device, the platform tests, JDK 25 and Sonar.
