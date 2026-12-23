# Player editor

The in-game editor in the hands of a player: in any build, release included, a player changes what the game allows, and the changes are kept in the storage of the player and applied over the shipped data when the game loads it.

- State: Available
- Modules: `edit-live`
- Requirements: `REQ-EDIT-005`, `REQ-EDIT-004`, `REQ-EDIT-007`, `REQ-EDIT-002`, `REQ-SAVE-005`
- Decision records (the reasons, opened by number): ADR-0189, ADR-0331, ADR-0335, ADR-0345, ADR-0385, ADR-0408, ADR-0409, ADR-0410, ADR-0411, ADR-0412, ADR-0413, ADR-0468, ADR-0478

## What it does

- A game declares the files and the levels a player may change, and how: the values flagged `player-editable`, and objects of a list placed, moved or removed in a level.
- A player gets a level of their own, built from a shipped one.
- The changes are a patch per document, never written in the files of the game. After an update of the game, what still applies is kept, and what does not is reported.
- The front-end is that of the [in-game editor](in-game-editor.md), limited to what is allowed, with the texts of the game, for a mouse or a touch screen.

## Rules

### Scope

- `PlayerScope` is built by the game, then closed; the patches refuse a scope that is not closed. A key is a file or a level, not both.
- `allowFile(file)`: the values of the parameters its schema flags `player-editable`, and all that is below them.
- `allowLevel(level, definitions, operations, kinds)`: the operations allowed on the objects of the level whose definition, a file or a registry id, is in the list. An object that is not listed is never changed, nor are the cells, the shapes and the layers.
  - `PLACE`: an object added at the end of an object layer, one per group;
  - `MOVE`: its `x` and `y` replaced;
  - `REMOVE`: an object removed, alone in its group;
  - `VALUES`: its `player-editable` values, read in the schema its id has in the registry `kinds`. An object placed with values needs it too.
- `addPlayerLevel(key, template)`: a level of the player served under a key that no packaged file holds, made from a shipped level, not from another level of the player. Its operations are given by `allowLevel` for its key, without which the level is not served.
- `check(document, group)` refuses a group with one operation out of the scope, `Not allowed for a player: <op> <path>`. The `test` operations are always accepted.
- The scope is checked when the player makes a change and when a patch is read, so a patch file written by hand reaches nothing more.

### Patches

- The patch of the document `<key>` is a `lionengine.journal` file ([`edit-documents.md`](edit-documents.md)) at `edit/player/<key>` in the save store of the game (`PATCH_FOLDER`, `getPatchKey`), written whole with its backup.
- `getProvider()` is placed first in the `Resources` the game reads its data with. It serves the documents that have a patch and the levels of the player, with the patch applied over the shipped document at each opening, and leaves every other key to the next providers. The readers of the game change nothing.
- Each group applies in order when its base is the hash of the document before it, or else when its `test` operations pass. Else it is skipped. A group that the reader of the format refuses, that is of another document, or that is out of the scope on its own base, is refused; out of the scope on a changed document, it is skipped.
- `getReport(key)` gives the outcome of the last opening of a document, `null` before it: applied, skipped and refused groups with their reasons. The game tells the player. `getError(key)` gives the reason of a patch unreadable in both copies: the shipped data is then served.
- A save writes the groups that applied, then the new ones: a group that does not apply is dropped at the next save of its document, not before.
- `reset(key)` deletes the patch: the next load gives the shipped data.

### Editing

- `new LiveEditor(inbox, patches, strings, log)` creates an editor of the profile `EditProfile.PLAYER`. It exists only if the game creates it, writes no journal of the run, and a session of the desktop editor refuses it.
- A change is applied between two steps, through the inbox. A change out of the scope is refused as any refused group.
- `save()`, and closing the interface, write the patch of each document changed since the last save.
- An undo takes the group out of the patch, a redo puts it back.
- The inspector shows the `player-editable` parameters only, labelled by their label key in the strings of the game. A file that has none is not shown.
- The level mode offers the operations and the definitions of the scope. An object is placed with the values of its definition.
- The bar holds undo, redo and close; undo and redo act on the file shown, else on the last one changed. The world is paused while the interface is open.
- Keys of the strings the game provides: `edit.undo`, `edit.redo`, `edit.close`, `edit.refused`, `edit.remove`, `edit.place`, and `edit.object.<name>` for each definition, the name being its own, else the base name of its file, else its registry id.

### Fox Hop

- The menu offers to play, to edit and to reset "my meadow", a level of the player made from the shipped meadow, on the desktop and on Android. The monsters, the posts and the light crates of the level are its definitions, with every operation; the kind of a monster is flagged `player-editable`.
- When the level loads, one line counts the changes that do not apply.
- The game links `edit-live` in every build and `edit-session` in none that is released, which `scripts/package-showcase.sh` and the Gradle build of the Android showcase check.

## API

Module `edit-live`; signatures: [`lionengine-edit-live.txt`](../agent-pack/api/lionengine-edit-live.txt). Recipe: "Letting players change a game" of [`../game-development-guide.md`](../game-development-guide.md).

| Type | Role | Example |
|---|---|---|
| `PlayerScope`, `LevelOperation` | what the game allows | `PlayerScopeExample` |
| `PlayerPatches` | the changes of the player, stored and applied | `PlayerPatchExample` |
| `LiveEditor`, `EditProfile` | the editor of the player | `PlayerEditExample` |

## Lifecycle and threads

- The scope is closed before the patches are created, and only read after.
- The patches are read and written on the runtime thread, whole, at a load or at a save. Nothing is kept between two openings but the report and the groups that applied.
- The game closes the editor with its scene; closing the interface saves.

## Platforms

Shared code. On Android the store is the private storage of the application ([`save-data.md`](save-data.md)).

## Editor impact

This is the editor. It adds no format; a game flags the parameters of its own schemas `player-editable`. No parameter of an engine schema is flagged.

## Tests

- `PlayerScopeTest`: each operation allowed and refused. `PlayerPatchesTest`: the provider, a changed base, a group out of the scope, the backup, the template, the reset. `PlayerEditorTest`: the changes, the undo, the texts, the save read again.
- `PlayerScopeExampleTest`, `PlayerPatchExampleTest`, `PlayerEditExampleTest`; `PlayerMeadowTest` of Fox Hop, with a mouse and with touches.
- On a device: `PlayerDeviceTest` (a crate placed by taps is there after the activity is created again), commands in [`../android-compatibility.md`](../android-compatibility.md).

## Not done

- The values of an object of a level are not edited in the interface, `VALUES` serving the changes made another way.
- The traits of an object definition file are out of the scope of a player.
- The value of a choice is shown as written in the file, not as a text of the game. A list of objects is not shown.
- The replacement of a whole object of values is refused when it holds a member that is not `player-editable`, even unchanged.
- A patch stays on its device: nothing shares it.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 490
-->
