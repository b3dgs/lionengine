# ADR-0450 — Sprite frames drawn by a level drawing

- Status: ACCEPTED
- Date: 2026-12-19
- Decision makers: owner (answer "Accept all A" of 2026-12-19 to the five decisions of batch E11 of Lionheart Remake, recorded in "Decisions of the owner" of [`level-editor-blocks-stage-map-and-picture-import.md`](../features/level-editor-blocks-stage-map-and-picture-import.md)) and agent (the details below), under the engine change request [#1397](https://github.com/b3dgs/lionengine/issues/1397) of a game (Lionheart Remake), reviewed in the pull request
- Related requirements: `REQ-EDIT-015`; kept: `REQ-EDIT-009`, `REQ-EDIT-012`
- Open questions resolved: none
- Supersedes / superseded by: none; extends [ADR-0445](0445-game-drawings-over-the-level-view.md) (the pen of a drawing) and [ADR-0449](0449-level-drawing-key-and-resources.md) (the level shown)

## Context

A game draws over the level view of the editor what its objects do with a `LevelDrawing` ([ADR-0445](0445-game-drawings-over-the-level-view.md)), and reads the files beside the level through `LevelShown` ([ADR-0449](0449-level-drawing-key-and-resources.md)). Lionheart Remake keeps its placed objects in a placement file of its own, not in the object layer of the level, so the kind sprites of the view (`EditorRegistry.addKindSprite`) do not draw them, and `LevelPen` draws only lines, rectangles, circles and texts. The owner wants each placed object drawn with a frame of its sheet at its start point, under the data the drawing draws.

## Decision

1. **The call** (owner decision 1, option A). `LevelPen.sprite(ObjectSprite sprite, int frame, double x, double y, boolean mirror)` draws the frame at index `frame` of the animation of the sheet of `sprite`, its pivot at `(x, y)` in meters of the level, Y up, mirrored horizontally about its pivot when asked. One pixel of the sheet is one logical pixel of the game: it covers `1 / pixelsPerMeter` meters, and the view draws it at its zoom, as the kind sprites. A `null` sprite is an `IllegalArgumentException`, so the drawing is skipped and its message shown, as for the other refusals of the pen. A call outside a drawing is an `IllegalStateException`. The color of the pen does not apply to a frame.
2. **The sheet** (owner decision 2, option A). The sheet is read with the resources of the level shown (`LevelShown.resources()`) by the loader of the engine (`SheetLoader`). The decoders are the engine's for `png` and `gif` and `ImageIoDecoder` for `jpg`, `jpeg` and `bmp`, as the views of the editor read them. The view keeps the sheet while those resources are the same and reads it again when they change: the window builds them again when the level shown changes, [ADR-0449](0449-level-drawing-key-and-resources.md) decision 2. The image is copied into an AWT image once, and the image of the engine is released at once.
3. **Missing** (owner decision 3, option A). A sheet that is missing or not valid (`ResourceException`, `DefinitionException`, `ImageDecodingException`), an animation the sheet lacks, or a frame outside `[0, frameCount)` draws nothing. Each case is logged as a `WARNING` once per message for the life of the view. The other calls of the drawing and the other drawings go on, and no refusal is shown over the view. A sheet that cannot be read is not read again until the resources change.
4. **Order** (owner decision 4, option A). A frame is drawn where the call is made among the lines, fills and texts of the drawing. A game draws its frames first, then its data over them.
5. **Headless** (owner decision 5, option A). `sprite` is an abstract method of `LevelPen`, like the others. A recording pen of a test implements it and records the call and its arguments, as `BombEditorTest.testDrawRuns` does.
6. **The window** (agent). `GameDrawings` (`editor-swing`) implements `sprite` with the package-private `PenSprites` (the sheets read, by key, and the messages logged) and `PenSheet` (a sheet read with an image cache of its own over textures that hold nothing, its image copied, the cell drawn with `Graphics2D.drawImage` at nearest-neighbor interpolation, flipped by swapping its left and right). The cell is taken from the texture of the image less the place of the image in it, so a packed image draws the right pixels. The log is the window's (`GameDrawings.getLog()`), its sink the error stream.
7. **The example** (agent). `BombEditor.drawRuns` draws each runner with the frame `BombEditor.RUNNER_SPRITE`: the animation `idle` of the new sheet file `composition/level/runner.json` of the examples. The sheet stands beside the level of the runners, so the resources of that level read it. Its one cell is the hero of `composition/hills/hero.png`, its pivot at the middle of its feet, as `LevelSceneObjects` places a runner.

## Options considered

- **`LevelPen.cell(ResourceKey sheet, int cell, double x, double y)`, a cell with no animation** (decision 1, option B). Rejected: a game names its frames by animation, as `ObjectSprite` does for the kind sprites, and would have to read the sheet itself to find a cell.
- **Reading the sheet at each drawing** (decision 2, option B). Rejected: the view repaints dozens of times a second.
- **An exception shown over the view for a missing frame** (decision 3, option B). Rejected: one object of a stage with a wrong sheet would hide the drawing of all the others.
- **Every frame under every line** (decision 4, option B). Rejected: a game could not draw one object's frame over another's data, and the order of the calls is the rule of the pen.
- **Not recording `sprite` in a headless pen** (decision 5, option B). Rejected: the tests of a game check its drawing through a recording pen.
- **Drawing the frame through the render backend of the view, into the frame of the engine.** Rejected: the drawings of the game are drawn by AWT after the engine's frame, and a frame drawn there could not be ordered among the lines and texts.

## Consequences

- **Positive consequences:** a game draws the objects it places in its own files with their frames, and its data over them.
- **Costs / constraints:** `LevelPen` gains an abstract method, so a class that implements it outside the editor (a recording pen of a test) adds it. No game had implemented the pen.
- **Impact on modules and APIs:** `editor` gains `LevelPen.sprite`. `editor-swing` gains the package-private `PenSprites` and `PenSheet`, and `GameDrawings` implements `sprite`. In `examples`, `BombEditor.RUNNER_SPRITE` and the sheet file `composition/level/runner.json`, recorded in the `provenance.json` of its folder. No dependency is added.
- **Impact on tests and documentation (including Android/DEX compatibility):** `LevelDrawingSpritesTest` of `editor-swing` covers the frames of an animation of three at the place of their pivot, at two zooms and mirrored, the order with the fills, the color ignored, each missing sheet, animation and frame logged once over two paints, a `null` sprite refused, the pen refused outside a drawing, and the sheets kept while the level is the same and read again once it changes. In `examples`, `BombEditorTest.testDrawRuns` records the frame of each runner, `testRunnerSprite` checks the sheet, and `testExamplesLevels` validates it with the other data files, as `ExamplesDataTest` and `RoundTripTest` of `editor` do. The editor modules are desktop only.

## Validation

The owner validated the five decisions on 2026-12-19 ("Accept all A"); the details are reviewed in the pull request of #1397.
