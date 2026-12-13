# ADR-0391 — The level tab of the desktop editor: objects, shapes, values and the import menu

- Status: ACCEPTED
- Date: 2026-12-13
- Decision makers: project owner (2026-12-12: every recommended option of [`level-format.md`](../features/level-format.md), decisions 1 to 27); agent for the names and the details below that the page leaves to its batch 11 (owner decision of 2026-12-12), reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-012`, `REQ-EDIT-010`
- Open questions resolved: none
- Supersedes / superseded by: none; applies decisions 15, 18 and 22 (its object and shape tools) of [`level-format.md`](../features/level-format.md) over the level tab of [ADR-0389](0389-level-tab-of-the-desktop-editor.md), the groups of [ADR-0382](0382-operations-of-a-level-document-in-edit-live.md) and the importer of [ADR-0386](0386-importers-of-tiled-and-ldtk-levels-and-the-command-import.md)

## Context

Batch 10 gave the desktop editor the tab of a level file with its view, its layers and its tile tools ([ADR-0389](0389-level-tab-of-the-desktop-editor.md)). Batch 11 of [`level-format.md`](../features/level-format.md) adds to the same tab the object tools (select, move, place, remove), the shape tools (point, rectangle, polygon, polyline), the palette of the definitions of an object layer, the inspector of a selected object's values from the schema of its definition (decision 22), and to the menu of the window the import of a Tiled or LDtk level with the importer of the command `import` (decisions 15 and 18). The page states the tools, the snapping to half a tile unless the modifier of the system is held, one group per gesture, and the inspector (its definition, name, position and values, a value written only when changed, a reset removing it); it leaves the names and the other details to the batch. Every edit goes through the groups `LevelEdits` gives (batch 8); no engine or `editor` change is needed.

## Decision

1. **The tools.** `LevelTool` gains `SELECT`, `PLACE`, `POINT`, `RECTANGLE`, `POLYGON` and `POLYLINE` after the tile tools of batch 10, in the same combo box of the controls, `PAINT` staying the default. The tile tools act on the selected tile layer as before; the others are run by `ObjectTools`, each gesture one `LevelEdit` (one group of `LevelEdits` through the workspace, undone as one, a refused one shown as `Not applied: `).
2. **Select and move.** A click of `SELECT` picks what `LevelHits` finds under the pointer in the object layers shown, from the top one drawn: the objects first (from the last of the layer, within half a tile of its position on each axis, or within 6 pixels of the view when that is larger), then the shapes (a point within the tolerance, a rectangle or polygon inside or near its sides, a polyline near a segment); nothing on an empty place, the selection then cleared. Selecting an item selects its layer in the layer list. A drag moves the selected object (`LevelEdits.moveObject`), the selected shape (`moveShape`) or, pressed on one of its points, that point (`movePoint`; a rectangle has two, bottom-left and top-right), one group at the release; the overlay draws the item where it would go during the drag.
3. **Snapping.** Positions snap to half a tile of the level unless the menu shortcut key of the system is held (Ctrl, Cmd on macOS), the modifier the sheet tab already uses: an object and a point to their absolute position, a whole shape by its translation, so that a shape off the grid keeps its offset.
4. **Place and remove.** `PLACE` adds the definition selected in the palette at the pointer, in the selected object layer, then selects it (`LevelEdits.addObject`, no name, no values). `Delete` removes the selection (`removeObject` or `removeShape`) and `Escape` drops a shape in progress, both while the view has the focus (a click gives it the focus).
5. **The shapes.** `POINT` adds a point at a click; `RECTANGLE` the rectangle of a drag, once snapped (one of no width or no height adds nothing); `POLYGON` and `POLYLINE` a point at each click, the shape added by a double click once it has three or two points (fewer adds nothing, the points kept). A new shape is named by a question offered as `<kind> <N>` (the kind in lower case, `N` the count of shapes of the layer plus one); a cancel adds nothing; the shape is then selected.
6. **The definition palette.** While an object layer is selected, `DefinitionPalette` takes the place of the tile palette: the object files (`lionengine.object`) under the resource folder of the level by their keys, then the registry ids of the object kinds of the launcher (`EditorRegistry.getLevelObjectIds`); the first is selected, the selection kept by its label while the tab shows them again.
7. **The object inspector.** While an object is selected, `ObjectInspector` takes the place of the inspector of the level below the layers: its definition and its name (read only: `LevelEdits` gives no rename of an object), its position as two fields in meters (a typed position moves it, one group; a text that is not a number shown as `Not applied: Invalid position, number of meters expected: `), then a row per value of the schema of its definition (`ObjectValues`): for a registry id, each parameter of the kind's schema at `/<name>`; for an object file, each parameter of each trait the file names at `/<trait id>/<name>`, the value of the file shown when the object writes none. A row shows the value written by the object, else the definition's, else the schema's default, marked `(written)` when the object writes it; its text is the value as JSON, or as plain text for a text, a choice, a key, a registry id or a color. A text confirmed by Enter is written (`LevelEdits.setValue`) only when it differs from the text shown, one group; `Reset`, enabled on a written value, removes it (`resetValue`), one group. A value the definition refuses is shown as `Not applied: ` and changes nothing. A selected shape keeps the inspector of the level.
8. **The overlay.** `ObjectOverlay`, drawn by `LevelOverlay` over the grid, draws for the object layers shown: the shapes with their names, a circle at each object of a registry id with its name or id when the view draws no sprite for it, the selection (a square of one tile around an object, a shape with a handle at each point), and the gesture in progress.
9. **The import menu (decisions 15 and 18).** `File > Import level...`, enabled while a project is open, asks the Tiled map (`.tmj`) or the LDtk project (`.ldtk`), the identifier of the LDtk level for a project, the tile size in meters (`1.0` offered, `TileMap.DEFAULT_TILE_SIZE`) and the folder receiving the files (the folder of the source offered), then runs `LevelImporter` of `editor` with the import table of the launcher, as the command does. Its report is shown (`Imported <source> into <level>: N files written, M lines to review.`, then each line to review); a refusal is shown as an error, `Import refused, nothing written: ` followed by its message, and a tile size that is not a number is refused the same way (`Not a tile size: `). The workspace lists its files when the project opens, so after an import the project is opened again (the question on unsaved changes asked as for any opening), then the level written is opened in its tab.

## Options considered

### The tools of the level tab (decision 22)

- **The object tools, the shape tools, snapping unless the modifier is held, and the inspector of a placed object's values (A, chosen by the owner).**
- **Tiles only, objects and shapes edited in the inspector (B).** Rejected by the page.

### The details of batch 11 (owner decision of 2026-12-12: the agent chooses the most reasonable reversible option)

- **The tools appended after the tile tools, `PAINT` the default** (chosen) rather than a second tool bar: one list, as batch 10 prepared it.
- **The objects before the shapes, the top layer first** (chosen): an object drawn over a zone is what a click means to take; the layer of the item selected becomes the selected layer, so the palette and the place tool follow it.
- **A shape moved by its translation, a point and an object to their snapped position** (chosen): snapping a whole polygon's first point would move every other point off its grid offset.
- **The menu shortcut key as the modifier of free positions** (chosen) rather than `Alt` or `Shift`: the sheet tab already uses it for its second action, and `Alt` drags move windows on some desktops.
- **A shape named by a question, `<kind> <N>` offered** (chosen): the format requires a name, and the import names its shapes the same way the user reads them.
- **The name of an object read only** (chosen) rather than a rename built from a removal and an addition: `LevelEdits` gives no rename; a rename is a later engine change request if needed.
- **A value typed as JSON, plain text for text-like types** (chosen): every parameter type is typed in one field, and a text needs no quotes.
- **A value written only when its text changes** (chosen): pressing Enter on an unchanged field writes nothing over the definition.
- **The project opened again after an import** (chosen) rather than a new refresh of the workspace: the workspace of `editor` fixes its file list at opening, and opening again is the existing path; no `editor` change is needed.

## Consequences

- **Positive consequences:**
  - the objects and shapes of a level are placed, moved, named and removed in the view, each gesture one group undone as one; a value changed and reset, each one group; a polygon drawn is read back by the engine as drawn;
  - a Tiled or LDtk level is imported from the window with the same importer, report and refusals as the command, and opened.
- **Costs / constraints:**
  - the name of a placed object is not editable in the tab;
  - an import opens the project again, which asks about unsaved changes;
  - the scale of the examples' launcher is unchanged: `BombEditor` gives 16 pixels per meter, the meadow's tiles are 32 pixels on one meter (the gap of ADR-0387 and ADR-0389); the tests of the tab use 32 for the meadow and 16 for the hills, whose tiles are 16 pixels.
- **Impact on modules and APIs:** `editor-swing` gains the package-private `ObjectTools`, `LevelHits`, `LevelItem`, `LevelKeys`, `LevelSides`, `DefinitionPalette`, `ObjectInspector`, `ObjectValues`, `ObjectOverlay` and `LevelImports`, the new constants of `LevelTool`, `EditorMenus.IMPORT`, `EditorShell.importLevel()` and, in `Dialogs`, `chooseImport()`, `chooseImportFolder(File)`, `askText(String, String)` and `showReport(String)`; no engine module and no `editor` change.
- **Impact on tests and documentation (including Android/DEX compatibility):**
  - `LevelObjectsTest`, `LevelValuesTest` and `LevelImportsTest` (headless, AWT headless) and the platform `LevelWindowTest` (the hills imported from the menu of a window and opened) of `editor-swing`, over copies of the meadow and the hills of the examples;
  - `editor` and `editor-swing` are desktop only: no Android run.

## Validation

Accepted on 2026-12-13: decisions 15, 18 and 22 are the options the owner took on [`level-format.md`](../features/level-format.md) on 2026-12-12; the names and the details of decisions 1 to 9 are taken by batch 11 under the owner decision of 2026-12-12 and reviewed in its pull request.
