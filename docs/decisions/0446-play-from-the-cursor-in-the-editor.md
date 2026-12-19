# ADR-0446 — Play from the cursor in the editor

- Status: ACCEPTED
- Date: 2026-12-19
- Decision makers: agent, under the engine change request [#1388](https://github.com/b3dgs/lionengine/issues/1388) of a game (Lionheart Remake, batch G14), reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-015`; kept: `REQ-EDIT-009`, `REQ-EDIT-012`, `REQ-EDIT-013`
- Open questions resolved: none
- Supersedes / superseded by: extends [ADR-0389](0389-level-tab-of-the-desktop-editor.md) (the level tab) and [ADR-0342](0342-game-data-of-the-editor-registry-and-the-showcase-editor-launchers.md) (the game data of a launcher); beside [ADR-0420](0420-the-playtest-scripts-and-report-of-the-editor.md) (the playtest hook, headless, unchanged)

## Context

A designer wants to test a passage of a level without playing the whole stage: start the game at the cell under the cursor of the level view, with the objects of the stage. The playtest hook `PlaytestGame` runs a level headless from its start, for scripts; the window has no command to start a play at a point. Writing a start object into the level was refused by the game: it changes the data under edit.

## Decision

1. **The hook (`editor`).** `PlayFrom`, a functional interface, `play(PlayStart start)`, given by the launcher with `EditorRegistry.getLevelHooks().setPlayFrom(hook)` (`null` refused, a second call replaces it); `getPlayFrom()` returns it, `null` when the game gives none. `PlayStart` is a record: the key of the level file, the resources of the project in their state in the editor (`Workspace.getEditedResources`, so a change not saved is played), and the point in meters, Y up (`null` and non-finite values refused). The issue's `(level, x, y)` takes the resources too, since the game must read the level as edited.
2. **The point.** The middle of the bottom edge of the cell under the pointer: `x = (column + 0.5) * tileSize`, `y = row * tileSize`, where a character standing on the cell below has its feet.
3. **The window (`editor-swing`, package-private).** The item `Game > Play from cursor`, key `F5`, on the level tab shown: the cell is the last cell of the level under the pointer of its view, kept when the pointer leaves the view so that the menu still knows it. The hook is called on the Swing event thread and returns at once: the game opens its play its own way (a window and a thread of its own); the editor does not wait, stop or read the play. A missing hook, no cell yet, or a hook that throws `IllegalArgumentException`, `IllegalStateException`, `DefinitionException` or `ResourceException` is shown below the view as `Not played: ` and the reason; nothing is written into the level.
4. **The example.** `BombEditor.playFrom` reads the level through the resources given and checks the point inside it, where a game would build its play scene.

## Options considered

- **A start object written into the level.** Rejected by the game: it changes the data under edit.
- **Extending `PlaytestContext` with a point.** Rejected: the playtest hook runs headless on the editor's platform for scripts, the play from the cursor is a window of the game; one hook would serve two lifecycles.
- **The editor running the game in a view of its own.** Rejected for now: the editor would own the loop and the window of the game; the game keeps that choice.

## Consequences

- **Positive consequences:** a passage is tested from the point a designer looks at, with the level as edited.
- **Costs / constraints:** the game must not block the Swing event thread; two plays started one after the other are the game's to handle.
- **Impact on modules and APIs:** `editor`: `PlayFrom`, `PlayStart`, `LevelHooks.setPlayFrom`, `getPlayFrom` (through `EditorRegistry.getLevelHooks`); `editor-swing`: package-private `PlayCursor`, `LevelCanvas.getCursor`, `LevelTab.playFromCursor`, `EditorShell.playFromCursor`, `EditorMenus.PLAY_FROM`; `examples`: `BombEditor.playFrom`. No dependency added.
- **Impact on tests and documentation (including Android/DEX compatibility):** `EditorRegistryLevelsTest.testPlayFrom` (`editor`), `LevelPlayFromTest` (`editor-swing`, headless), `BombEditorTest.testPlayFrom` (`examples`); the editor modules are desktop only.

## Validation

Accepted by the agent on 2026-12-19 under the engine change request #1388, the detail of every point above left to the request; reviewed in its pull request.
