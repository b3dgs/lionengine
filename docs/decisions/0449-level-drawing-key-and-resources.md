# ADR-0449 — The key and the resources of the level given to a level drawing

- Status: ACCEPTED
- Date: 2026-12-19
- Decision makers: owner (answer "Fix the engine API" of 2026-12-19, over the alternatives of waiting for the move of the game's placements into the level, or doing that move first) and agent (the names and the details below), under the engine change request [#1395](https://github.com/b3dgs/lionengine/issues/1395) of a game (Lionheart Remake), reviewed in the pull request
- Related requirements: `REQ-EDIT-015`; kept: `REQ-EDIT-009`, `REQ-EDIT-012`
- Open questions resolved: none
- Supersedes / superseded by: supersedes decision 1 of [ADR-0445](0445-game-drawings-over-the-level-view.md) (the signature of the hook); its other decisions stand

## Context

[ADR-0445](0445-game-drawings-over-the-level-view.md) gave a game's drawing over the level view the level model, the selected object and a pen. Lionheart Remake keeps the actors of a stage in a placement file beside the level file, not in the object layer of the level, until a planned move. Without the key of the level file and the resources it is read with, its drawing cannot find the placement, the stage or the actor types, so it can draw nothing. The play-from-cursor hook ([ADR-0446](0446-play-from-the-cursor-in-the-editor.md)) already gives both.

## Decision

1. **The hook takes the level shown.** `LevelDrawing.draw(LevelShown shown, LevelPen pen)`. `LevelShown` is a record of `editor` with:
   - `key()`, the key of the level file in the resources;
   - `resources()`, the resources of the project, read in their state in the editor, unsaved changes included, as `PlayStart` gives them;
   - `level()`, the level as the view shows it;
   - `selected()`, the selected object, the same instance as in the level, or `null`.

   A `null` key, resources or level is refused. `draw(level, selected, pen)` is removed, with no compatibility kept (AGENTS.md section 2).
2. **The resources are built once per change of the level.** The window gives the drawings resources from `Workspace.getEditedResources`. It builds them again only when the level shown changes (a group applied, an undo or a redo), not at each paint, because building them reads the bytes of every open document.
3. **The window** (package-private `LevelSource` and `GameDrawings` in `editor-swing`) is otherwise unchanged. The `Game` toggle, the order of the drawings and the refusal shown over the view stay as in ADR-0445.

## Options considered

- **Waiting for the game to move its placements into the level.** Rejected by the owner: that game batch is large and not scheduled, and a drawing of another game may also need files beside the level.
- **Adding the key and the resources as two more parameters of `draw`.** Rejected: five parameters, and every later need would change the signature again. A record grows without breaking its callers' lambdas.
- **Building the resources at each paint.** Rejected: it reads every open document, dozens of times a second.

## Consequences

- **Positive consequences:** a drawing reads any file beside the level, as edited, so it draws what is placed in other files.
- **Costs / constraints:** a breaking change of a hook added in ADR-0445. The example `BombEditor.drawRuns` and the tests are adapted; no game had registered a drawing yet.
- **Impact on modules and APIs:** `editor` gains `LevelShown`, and `LevelDrawing.draw` changes. `editor-swing` gains the package-private `LevelSource`, and `GameDrawings` builds the `LevelShown`. In `examples`, `BombEditor.drawRuns(LevelShown, LevelPen)`. No dependency is added.
- **Impact on tests and documentation (including Android/DEX compatibility):** `EditorRegistryLevelsTest.testLevelShown`, `LevelDrawingsTest.testResources` (the level as edited, the resources kept while the level is the same and given again once it changes) and `BombEditorTest.testDrawRuns`. The editor modules are desktop only.

## Validation

The owner chose the option on 2026-12-19; the details are reviewed in the pull request of #1395.
