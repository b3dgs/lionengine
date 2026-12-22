# ADR-0461 — Images, texts and scenery drawn through one shape

- Status: ACCEPTED
- Date: 2026-12-22
- Decision makers: owner (the review request of 2026-12-22, which leaves each change to this run: a full review of the engine with the refactors worth their cost, breaking changes allowed before the release) and agent (every decision below), reviewed in the pull request
- Related requirements: changed: `REQ-TEXT-001`, `REQ-SPRITE-012`, `REQ-CAM-004`; kept: `REQ-SHEET-003`, `REQ-SPRITE-007`, `REQ-RASTER-003`, `REQ-RASTER-005`, `REQ-RASTER-006`, `REQ-PART-004`, `REQ-CAM-001`
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part [ADR-0111](0111-bitmap-font-and-key-capture.md) decision 1 and [ADR-0195](0195-proportional-text-bmfont-files-and-text-boxes.md) decision 5 (the drawing of a text, the layer of the font), [ADR-0142](0142-screen-flash-and-fade-in-graphics.md) decisions 2 and 4 (the curve of a flash), [ADR-0214](0214-particle-definition-files.md) decision 2, [ADR-0246](0246-raster-effects-batch-1-palette-program-and-table-signatures.md) decision 4, [ADR-0355](0355-background-file-format-loader-and-background.md) decisions 3 and 5, [ADR-0357](0357-water-file-format-loader-and-water.md) decisions 4 and 6 and [ADR-0439](0439-themes-of-a-level-the-theme-file-and-the-fade.md) decisions 1, 5 and 6 (static loaders, `advance`, the white image of a water, bands given by a file only), [ADR-0258](0258-perspective-floor-batch-1-the-line-table-its-entry-and-stage-the-model-and-the-layer.md) decision 9 (`advance`), [ADR-0249](0249-raster-effects-batch-4-the-opt-in-of-sprites-and-tile-maps-and-the-example.md) decision 4 (the raster of an animated sprite), [ADR-0252](0252-two-and-a-half-d-batch-2-depth-layer-and-parallax-by-depth-signatures-and-details.md) decision 11 (the distance of a parallax layer), and [ADR-0211](0211-particle-emitters-in-graphics.md) decision 10 (the place of the angle functions); completes [ADR-0156](0156-read-path-of-the-command-buffer-and-primitive-camera-reads.md) decision 5 (the conversions of `CameraView`)

## Context

The review of 2026-12-22 found that drawing without a `Sprite`, writing a text and showing the scenery of a level each had several shapes:

- the caller wrote the source rectangle of an image or a cell itself, by two opposite rules for a packed image: three engine examples and two classes of Lionheart Remake had it wrong (GFX-1, USE-11);
- the layer of a text was a field of the shared font, saved and restored by eight engine classes (GFX-3);
- four loaders were static where the others are instances (GFX-7), and four designs existed for one white pixel, one of them asking the game for a white image (GFX-9, USE-12);
- `CameraView`, the reader that allocates nothing, had no conversion, so games copied the formulas of its Javadoc (GFX-4, USE-4);
- a theme whose background could not be decoded kept its sky texture and its images loaded (GFX-2).

## Decision

### Images and cells

1. **`Image.draw(commands)`, `Image.draw(commands, x, y, width, height)`, `SpriteSheet.draw(commands, cell)` and `SpriteSheet.draw(commands, cell, variant)`** add the entry, whether the image is packed or not, and return the buffer, so that the caller chains the position and the other fields. A rectangle outside the image and a cell without pixels are refused with an `IllegalArgumentException`. `getTextureX` and `getTextureY` stay for tools.
2. **`Animation.getDuration()`, `getFrameAt(seconds)` and `getFrameAtProgress(progress)`** give the cell to show without an `Animator`, by the same rules for the three loop modes.
3. **`AnimatedSprite(SpriteSheet)`** is the short constructor; the normal map and the raster are set on `getSprite()` alone.
4. **`SheetLoader.read(key)`** gives the `SheetDefinition` of a file (image key, grid, pivot, animations, templates) without its image, for rules and tools that draw nothing.

### Texts

5. **A `BitmapFont` never changes.** `draw(commands, text, x, y, style)` takes a `TextStyle`, a small mutable object of the drawer: `align`, `scale`, `tint` and `layer`, each returning the style, with the defaults left, `1`, no tint and `0`. `TextBox` has its own `setLayer`, `0` by default.

### Scenery and effects

6. **A flash takes an `Easing`**, `FlashCurve` is deleted. A curve that is not monotone is refused, as by `Camera.zoomTo`. `ScreenFlash.flash(rgb, seconds, peak)` and `fade(rgb, seconds, from, to)` are the two usual calls.
7. **`Water(definition, lines, shapes)` draws through the `Shapes` of its creator**, who closes them after it; `render(commands, width)` asks for no image. A theme gives its water the shapes of its sky.
8. **`ThemeView`** is the common type of `Theme` and `ThemeFade`: a game keeps one field, the fade during a change and the next theme after it. The background is not in it, since a fade may draw two.
9. **`update(seconds)` is the one verb of time**: `ParallaxLayer`, `PerspectiveLayer`, `Background`, `Theme` and `ThemeFade` take it in place of `advance`.
10. **`ParallaxLayer.render(commands, projection, distance)`** takes the distance, in place of a state that one of its two modes ignored; `setBands(lines, factors)` is public, so code does what a background file does.
11. **Every loader of `graphics` is an instance**: `new XxxLoader(resources[, reader]).load(key)`; `getSchema()`, `FORMAT` and `VERSION` stay static. `RasterPaletteLoader` reads an image and takes no `JsonReader`.
12. **A `Theme` that cannot be built keeps nothing**, whatever the failure.

### Camera and angles

13. **`CameraView` converts**: `toScreenX`, `toScreenY`, `toWorldX`, `toWorldY` with the shake, `toPickingX` and `toPickingY` without it, all with the presentation factor and without allocation. `Camera.getViewTransform` is for tools and tests.
14. **`CameraFollow.setTarget(x, y)`** follows a point given at each step, without a lookup nor an invented key.
15. **`Projection.setFrame(width, height, viewWidth)`** follows a camera whose frame changes; `setCamera(camera, ...)` refuses a camera of another frame size.
16. **`Angles` of `core`** gives `sin`, `cos` and `normalize` of an angle in degrees, the same bits on every platform and without allocation; it was the package-private `ParticleAngles`.

### Internals

17. `SheetCells` is the one table of cells of a grid and of a frame sheet; `ImagePage` holds the pixels and the texture of every image, a single image being the only region of its page; `DepthStore` holds the objects of a `DepthLayer`; `Argb` the channels and the text of a color; `DefinitionValues` the reads the definition files share. The interpolations of colors are not shared: they do not round alike.

## Options considered

- **An `int layer` parameter of `BitmapFont.draw`** in place of `TextStyle`. Rejected: an eighth positional value, whose last four are the same at every call of one drawer.
- **`Water` owning a `Shapes`.** Rejected: a theme would hold two white textures; the owner of the shapes is stated in the class instead.
- **A sampled camera reader in place of `CameraView`, `ViewTransform` and `ViewRectangle`.** Left open (`OQ-288`): about thirty files import the records.
- **Move the scenery to a module of its own.** Left open (`OQ-287`).

## Consequences

- **Positive consequences:** a packed image is drawn right by construction; a text never changes the layer of another drawer; the showcase games lose their own drawing helpers.
- **Costs / constraints:** a sheet whose image became smaller after a development reload now throws at the drawing in place of reading outside the texture; `new AnimatedSprite(null)` is ambiguous. No file format changes.
- **Impact on modules and APIs:** `core`, `camera`, `graphics`; `composition`, `debug`, `ui`, `inventory-ui`, `edit-live`, `editor`, the examples and the showcase follow. No dependency is added.
- **Impact on tests and documentation (including Android/DEX compatibility):** `ThemeTest.testCorruptImage` and `testCacheLimit` failed before the correction; new: `ImageDrawTest`, `TextStyleTest`, `AnimationTimeTest`, `SheetDefinitionTest`, `ArgbTest`, `CameraViewTest`, `AnglesTest` (moved to `core`). The recorded checksums of the showcase frames are unchanged. No JDK API is added.

## Validation

Decided under the review request of the owner of 2026-12-22, accepted by the owner the same day (his answer in the session to the list of the decision records of the review: "mark all ACCEPTED") and reviewed in its pull request. Left to the owner: whether `Projection.setCamera(Camera, alpha, z)`, which only tests call, gets an example or is removed (GFX-22), and whether the shared reads of `DefinitionValues` become public in `core` and `resources` (GFX-8). Open questions: `OQ-287` (scenery module), `OQ-288` (camera), `OQ-289` (argument checks). Not checked in this batch: the showcase games on a screen, a 32-bit JVM and a physical Android device.
