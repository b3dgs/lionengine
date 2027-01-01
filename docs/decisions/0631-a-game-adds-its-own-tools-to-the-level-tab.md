# ADR-0631 — A game adds its own tools to the level tab

- Status: ACCEPTED
- Date: 2027-01-01
- Decision makers: project owner (asked for the editor of Lionheart Remake to place objects and checkpoints, to draw its ground with a brush and to edit its colors with a live preview, on 2026-12-31), agent for the details below
- Related requirements: `REQ-EDIT-012`, `REQ-EDIT-006`
- Open questions resolved: none
- Supersedes / superseded by: extends [ADR-0363](0363-editor-swing-module-and-the-shell-of-the-desktop-editor.md) (the launcher), [ADR-0367](0367-game-launchers-open-the-desktop-editor-window.md) (the inspectors of a game), [ADR-0389](0389-level-tab-of-the-desktop-editor.md) (the level tab) and [ADR-0445](0445-game-drawings-over-the-level-view.md) (the pen)

## Context

A game draws over the view of a level and plays from a point of it, but the mouse belongs to the tools of the engine. A game whose objects, checkpoints or ground are in files of its own edits them as lists of numbers beside the picture. The inspector of a game is created again at each change, so a color dragged in it loses the mouse at the first step.

## Decision

1. A `GameTool` of `editor-swing` is a tool of the level tab: a name, an icon, a key, a palette, properties, the gestures of the left button and a drawing. The launcher gets one `GameToolFactory` per tool, `SwingLauncher.run(args, inspectors, tools, extensions...)`, which creates one tool per level opened, or none.
2. The tools of the game come before those of the engine in the strip, and their keys win. The first one is selected when a level opens.
3. A tool changes files through its `GameToolContext` only, one group per gesture: the level, and other files of the project, which the tab then undoes, saves and closes with the level, in the order of the gestures.
4. An exception of a tool is shown below the view and stops nothing else.
5. The pen draws a tile of a tileset, `LevelPen.tile`, so that a tool shows the tiles it would write.
6. The inspector of a whole document may return the component it returned before: it stays in place, with the focus and the drag in progress. It is as wide as the inspector.

## Options considered

- **A tab of the game for its levels.** Each game would write again the view, the layers, the undo and the saves.
- **The tools in `editor`, without a toolkit**, as `LevelDrawing`. A palette is made of components: a description of them would be a second toolkit.
- **A tool that writes its files itself.** Its changes would have neither undo, nor check, nor question at the closing.

## Consequences

- Positive: a game edits its own data on the picture of its level, with the undo and the saves of the editor.
- Costs / constraints: a launcher that gives no tool is unchanged. An implementation of `LevelPen`, in a test, adds the method `tile`.
- Impact on modules and APIs: `GameTool`, `GameToolFactory`, `GameToolContext`, `GameToolPress` and the fourth `SwingLauncher.run` (`editor-swing`), `LevelPen.tile` (`editor`), `EditDocument.getUndoCount` (`edit`). No dependency, no data format changed.
- Impact on tests and documentation: [`features/level-format.md`](../features/level-format.md), "Tools of a game". Android/DEX: `edit` gains one method without a new API; the rest is desktop only.

## Validation

`GameToolTest`, `LevelDrawingSpritesTest`, `InspectorPanelTest` (`editor-swing`), `CoinToolTest` (`examples`).
