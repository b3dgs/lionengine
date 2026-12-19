# ADR-0445 — Game drawings over the level view of the editor

- Status: ACCEPTED
- Date: 2026-12-19
- Decision makers: agent, under the engine change request [#1389](https://github.com/b3dgs/lionengine/issues/1389) of a game (Lionheart Remake, batch G14), reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-015`; kept: `REQ-EDIT-009`, `REQ-EDIT-012`
- Open questions resolved: none
- Supersedes / superseded by: extends [ADR-0389](0389-level-tab-of-the-desktop-editor.md) and [ADR-0436](0436-level-tab-marks-markers-and-the-level-file-fidelity.md) (the overlay of the level tab); keeps [ADR-0342](0342-game-data-of-the-editor-registry-and-the-showcase-editor-launchers.md) (the game data of a launcher)

## Context

A game wants to see in the level tab what its objects do, from its own types: the path of a moving platform, the reach of a shooter, the area of a generator, for the selected object or for all of them. The engine draws the sprites of the objects of the object layers and its own debug families; a game has no way to add a drawing of its own over the view. The editor must stay headless in `editor` ([ADR-0330](0330-engine-editor-scope-and-organization.md)): no Swing type in its API.

## Decision

1. **The hook (`editor`).** `LevelDrawing`, a functional interface: `draw(Level level, LevelObject selected, LevelPen pen)`; the level as the view shows it, the selected object (the same instance as in the level, `null` if none), the pen valid during the call only. Given by the launcher with `EditorRegistry.getLevelHooks().addDrawing(drawing)` (several, called in the order added; `null` refused); `getDrawings()` returns them, unmodifiable. The issue's `view` argument is not given: the pen converts through the view, so a drawing needs only meters. The hooks of the level tab are grouped in `LevelHooks`, reached by `EditorRegistry.getLevelHooks()`, rather than added to `EditorRegistry` (the issue's `registry.addOverlay`): the registry is at the 50 methods Sonar allows a class (`java:S1448`), and the play from the cursor of [ADR-0446](0446-play-from-the-cursor-in-the-editor.md) joins it there.
2. **The pen (`editor`).** `LevelPen`: `setColor(argb)` (`0xAARRGGBB`, `LevelPen.DEFAULT_COLOR` opaque white at the start of each drawing, an alpha of `0` drawing nothing), `line`, `rectangle`, `fillRectangle`, `circle` and `text`, in meters of the level, Y up, converted through the view (its scroll and zoom); lines one pixel of the screen, texts in the font of the window; a negative size draws nothing; a pen used after its drawing returned throws `IllegalStateException`. Nothing drawn reaches a file or the engine's frame, so the render parity of the view is unchanged ([`desktop-editor.md`](../features/desktop-editor.md), "The engine draws").
3. **The window (`editor-swing`, package-private).** The overlay of the level tab calls the drawings at each paint, after its own drawing of the object layers and before the cell under the pointer, while the toggle `Game` of the bar of the tab is on (on at first, editor state for the life of the tab, like the grid). A drawing that throws `IllegalArgumentException`, `IllegalStateException`, `IndexOutOfBoundsException`, `DefinitionException` or `ResourceException` is skipped for that paint and its message shown at the top left of the view (`Drawing of the game failed: <message>`); the other drawings are drawn.
4. **The example.** `BombEditor.drawRuns` draws the run of each runner in one second (a line as long as its speed, ended by a circle), the selected runner in another color.

## Options considered

- **A Swing `Graphics2D` given to the game.** Rejected: a Swing type in the API of `editor`, and the game converting meters to pixels itself.
- **Drawings as render commands of the engine in the frame.** Rejected: they would change the frame the render parity compares, and the debug drawing of the engine is a family of the engine, not of a game.
- **Calling the drawing only for the selected object.** Rejected: the issue asks for all of them too; the game chooses with the `selected` argument.

## Consequences

- **Positive consequences:** a game shows over its levels what its types do, with no editor code beyond a lambda in its launcher.
- **Costs / constraints:** a drawing runs at every paint of the view on the Swing event thread: it must be quick and must not change the level.
- **Impact on modules and APIs:** `editor`: `LevelHooks` with `EditorRegistry.getLevelHooks`, `LevelDrawing`, `LevelPen`, `LevelHooks.addDrawing`, `getDrawings`; `editor-swing`: package-private `GameDrawings`, the toggle `Game` of `LevelControls`; `examples`: `BombEditor.drawRuns`, `RUN_COLOR`, `SELECTED_RUN_COLOR`, `RUN_END`. No dependency added.
- **Impact on tests and documentation (including Android/DEX compatibility):** `EditorRegistryLevelsTest.testLevelDrawings` (`editor`), `LevelDrawingsTest` (`editor-swing`, headless), `BombEditorTest.testDrawRuns` (`examples`); the editor modules are desktop only, nothing reaches the Android build.

## Validation

Accepted by the agent on 2026-12-19 under the engine change request #1389, the detail of every point above left to the request; reviewed in its pull request.
