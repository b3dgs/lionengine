# ADR-0389 — The level tab of the desktop editor: the view, the layers and the tiles

- Status: ACCEPTED
- Date: 2026-12-12
- Decision makers: project owner (2026-12-12: every recommended option of [`level-format.md`](../features/level-format.md), decisions 1 to 27); agent for the names and the details below that the page leaves to its batch 10 (owner decision of 2026-12-12), reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-012`, `REQ-EDIT-006`
- Open questions resolved: none
- Supersedes / superseded by: none; applies decisions 22 (its tile tools) and 23 of [`level-format.md`](../features/level-format.md) over the level view of [ADR-0387](0387-level-view-of-the-desktop-editor.md), the groups of [ADR-0382](0382-operations-of-a-level-document-in-edit-live.md), the tabs of [ADR-0375](0375-object-tab-of-the-desktop-editor.md) and the controls of the views of [ADR-0364](0364-views-of-the-engine-in-the-desktop-editor.md)

## Context

Batch 10 of [`level-format.md`](../features/level-format.md) gives the desktop editor the tab of a level file (`lionengine.level`): the view of the level of batch 9 under a Swing overlay (the grid, the cell under the pointer), the list of the layers, the inspector of the level, the tile palette of the selected tile layer, the tile tools (paint, erase, fill, pick) with the flips and rotations of the tile, the auto-tiling toggle (decision 23) and the resize of the level, every gesture one group of the level document through the workspace (decision 22). Batch 11 adds the objects, the shapes, the values and the import menu to the same tab. The page names `LevelTab`, `LevelControls`, `LevelOverlay`, `LayerList` and `TilePalette`, package-private in the root package of `editor-swing`, and leaves the other names and the details to the batch.

## Decision

1. **The tab.** `TabContents` opens a file of the format `lionengine.level` in a `LevelTab` (a `PreviewTab`): at the left, in a vertical split, the `LayerList` above the inspector of the shell's document (the generic inspector of the level file, as the other tabs give it); in the middle the view of a `LevelPreview` (`PreviewViews.level`) under the bar of `LevelControls`, with its `LevelOverlay` and its scroll bars (`LevelCanvas`), above the refusal of the last reload or gesture; at the right the `TilePalette`, through `TabContents.createSplit`. The view is iterated by the shell's `ViewTimer` while the tab is shown and closed with it, as in the other view tabs.
2. **One group per gesture.** Every gesture is a `LevelEdit`, a function from the `LevelEdits` of the document at its current revision to its group (`null` when nothing changes), applied by `Workspace.apply` and undone as one. A group the document or the workspace refuses (an `IllegalArgumentException` of `LevelEdits`, a `DefinitionException` or `ResourceException` of the workspace) changes nothing and is shown below the view as `Not applied: ` followed by its message. After each group, undo or redo, the tab gives the view the document (`LevelPreview.reload`), then shows the layers, the palette and the scroll bars again; a reload the view refuses shows its refusal and the tab stays open.
3. **The layers.** `LayerList` lists the layers from the top one drawn down to the bottom one (the last of the file first), each with its kind (`(tiles)`, `(objects)`) and `, hidden` when hidden. Add a tile layer (its tileset key chosen among the tileset files under the resource folder of the level, the button disabled when there is none) or an object layer: above the selected one (at the bottom with no selection), named `layer N` by default, then selected. Remove (the layer below then selected), rename, `Up` (drawn above the next one) and `Down`: each one group of `LevelEdits`. The selection is kept by its index across the reloads.
4. **Hiding a layer, the editor's own state.** `Hide in view` hides the selected layer in the view only: the document is not changed. `LevelPreview` gains `setLayerVisible(String name, boolean visible)` and `isLayerVisible(String name)` (an accessor the Swing tab cannot give itself, since the view draws its layers): a hidden layer, by its name, is not drawn (its tile map or the sprites of its objects), the debug outlines of the objects still drawn; the state is kept across reloads and a rename keeps it.
5. **The tile palette.** `TilePalette` shows the tiles of the tileset of the selected tile layer (`TileCells`: the image of its sheet enlarged by a whole factor up to 32 pixels a cell, each cell outlined with its index as `SheetOverlay` draws them, the selected tile filled and outlined), a click selecting one; another tileset selects tile 0, the same map keeps the selection. The orientation is a choice in the letters of the level file (`None`, `h`, `v`, `hv`, `d`, `dh`, `dv`, `dhv`, each with what it does); the auto-tiling toggle is off by default (decision 23). An object layer shows `No tile layer selected`, the palette disabled.
6. **The tile tools (decision 22).** `LevelTool` holds `PAINT`, `ERASE`, `FILL` and `PICK`, chosen in a combo box of the controls (batch 11 adds its tools to it). `TilePainter` runs a gesture of the left button on the selected tile layer: paint and erase take every cell the pointer crosses, a line of cells between two positions of a drag so that a fast drag leaves no gap; fill takes the rectangle of cells from the press to the last position, cut to the level; at the release the cells become one group of `LevelEdits.setCells`, the selected tile with its orientation or an empty cell. Pick selects in the palette the tile and orientation of the cell pressed, nothing for an empty cell. Cells outside the level are left out; a gesture on an object layer does nothing.
7. **Auto-tiling (decision 23).** With the toggle on, the cells of a paint, an erase or a fill go, in their order, through the map's own `TileMap.place` (a tile) or `destroy` (an empty cell) on the map the view draws for the layer (`AutoTiledCells`), and the group carries every cell whose tile or orientation then differs from the layer shown, read back from the map; the map is set back to the layer shown before the group is applied, the view showing the cells once the document has them. The engine places the tiles upright, so the selected orientation is not used with auto-tiling on. The cells are computed when the group is made, so a refusal of the map is shown as `Not applied: `.
8. **The overlay.** `LevelOverlay`, a `LayerUI` over the view, draws through the conversions of the `LevelPreview` as the last frame drew the level: the bounds of the level, its grid of cells when the `Grid` toggle is on (on by default) and its cells are at least 4 pixels wide, the cells of the gesture in progress (the cells crossed, or the rectangle of a fill), and the cell under the pointer. The markers, the shapes and the selection are batch 11's.
9. **Navigation.** `LevelNavigation` puts a horizontal and a vertical scroll bar beside the view, counting the pixels of the logical frame at the current zoom: they move the center of the view over the whole level; a drag with the middle button moves the level with the pointer; the zoom is the spinner of `ViewControls`; the center never leaves the level. The level view keeps no background toggle: `ViewControls` takes no background then, the level drawing its own backgrounds.
10. **The resize.** The `Resize` button asks the size as one text, `width x height`, offered with the current size; a text that is not two whole numbers separated by `x` is refused (`Invalid size, width x height expected: `), a cancel does nothing; the size goes to `LevelEdits.resize`, anchored at the bottom-left, one group.

## Options considered

### The tools of the tab and auto-tiling (decisions 22 and 23)

- **The tile tools, the layer list, the palette and the resize, each gesture one group; a toggle of auto-tiling off by default (A, chosen by the owner for each).**
- **Tiles only, objects in the inspector (22 B); no auto-tiling (23 B).** Rejected by the page.

### The details of batch 10 (owner decision of 2026-12-12: the agent chooses the most reasonable reversible option)

- **The layers listed from the top one** (chosen) rather than in the order of the file: the list reads as the view stacks the layers, as in common level editors; `Up` draws a layer above the next one.
- **A new layer above the selected one, then selected** (chosen): the layer drawn on next is the one just added.
- **Hiding by layer name in the view, an accessor of `LevelPreview`** (chosen) rather than a field written in the file: hiding is a view state the game never reads (decision 22 lists it among the layer actions, not as a value of the format); the Swing tab cannot skip a layer the engine draws, so `editor` gains the two methods.
- **Auto-tiling through the map of the view, set back afterwards** (chosen) rather than a copy of the map: the map holds the tileset and rules the game uses, and a copy would load the tileset again; the cells read back are exactly what `place` and `destroy` change, so the file holds what the game shows.
- **The orientation in the letters of the file** (chosen) rather than a set of buttons: the palette names the orientation as the file writes it.
- **The size asked as one text** (chosen) rather than two spinners: `InspectorDialogs` asks one text, as the other questions of the tabs do.
- **The tool in a combo box of the controls** (chosen) rather than a tool bar: batch 11 adds its tools to the same list.
- **The grid on by default, hidden below 4 pixels a cell** (chosen): a grid denser than that hides the tiles.
- **The scroll bars in logical pixels at the zoom, the center kept in the level** (chosen): the bars move the camera of the view, which `LevelPreview.setPosition` takes in meters, and a level never scrolls out of sight.
- **Pick on an empty cell does nothing** (chosen) rather than selecting no tile: the palette always has a tile selected.

## Consequences

- **Positive consequences:**
  - a level file opens in its tab with its view, its layers and its tiles; a drag painting a row is one group undone as one; the auto-tiled cells are those the game's map gives;
  - batch 11 adds its tools, its palette of definitions and its inspector to the same tab, the tool list and the overlay.
- **Costs / constraints:**
  - the level view draws the backgrounds whose layers are above 0 over the tile maps, as in a game that sets none ([ADR-0387](0387-level-view-of-the-desktop-editor.md)): the meadow of the examples shows its tiles under the mountains of `valley.json` (the engine change request of ADR-0387, unchanged);
  - the scale of the game (`EditorRegistry.getPixelsPerMeter()`) must match the cell size of a tileset over its tile size for the grid to meet the tiles: the examples' launcher `BombEditor` gives 16 pixels per meter, while the meadow's tileset has cells of 32 pixels on tiles of one meter (the gap of ADR-0387, unchanged); the tests of the tab use 32, as `LevelPreviewExample` does;
  - with auto-tiling on the selected orientation is not used.
- **Impact on modules and APIs:** `editor` gains the public `LevelPreview.setLayerVisible(String, boolean)` and `LevelPreview.isLayerVisible(String)`; `editor-swing` gains the package-private `LevelTab`, `LevelControls`, `LevelCanvas`, `LevelOverlay`, `LevelNavigation`, `LayerList`, `TilePalette`, `TileCells`, `TilePainter`, `AutoTiledCells`, `LevelEdit` and `LevelTool`, with `PreviewViews.level`, `ProjectPaths.getResourceFolder` and `ProjectPaths.getKeys` (moved from `SpriteChoice`), `ViewPanel.toComponentX` and `toComponentY`, and `ViewControls` without a background button when it is given none; no engine module changes.
- **Impact on tests and documentation (including Android/DEX compatibility):**
  - `LevelPreviewTest` of `editor` (a hidden layer); `LevelTabTest`, `LevelLayersTest` (headless, AWT headless) and `LevelWindowTest` (platform) of `editor-swing`, over a copy of the meadow of the examples and a small auto-tiled path;
  - `editor` and `editor-swing` are desktop only: no Android run.

## Validation

Accepted on 2026-12-12: decisions 22 and 23 are the options the owner took on [`level-format.md`](../features/level-format.md) that day; the names and the details of decisions 1 to 10 are taken by batch 10 under the owner decision of 2026-12-12 and reviewed in its pull request.
