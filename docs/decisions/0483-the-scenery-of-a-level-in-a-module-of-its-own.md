# ADR-0483 — The scenery of a level in a module of its own, `lionengine-scenery`

- Status: ACCEPTED
- Date: 2026-12-23
- Decision makers: owner (answer "Apply all recommended" of 2026-12-22 to the options of `OQ-280` to `OQ-322`: option A of each question below) and agent (the details each batch chose, listed under "Details chosen by the batch" and left to the review of the pull request)
- Related requirements: changed: `REQ-DEF-005`, `REQ-RASTER-003`; kept: `REQ-DEF-004`, `REQ-SPRITE-012`, `REQ-SPRITE-015`, `REQ-RASTER-002`, `REQ-RASTER-006`, `REQ-RASTER-007`, `REQ-FLOOR-001`, `REQ-DEPTH-002`, `REQ-DEPTH-003`, `REQ-PERF-001`
- Open questions resolved: `OQ-287` (option A), `OQ-313` (option A), `OQ-314` (option A)
- Supersedes / superseded by: supersedes in part, for the module of a type only, [ADR-0136](0136-tile-contacts-contact-side-parallax-layers-and-tiled-objects.md) decision 3 (`ParallaxLayer`), [ADR-0250](0250-two-and-a-half-d-depth-a-shared-projection-depth-layers-and-parallax-by-depth.md) decision 1 (`DepthLayer`, the parallax by depth and the dependency of `graphics` on `camera`), [ADR-0252](0252-two-and-a-half-d-batch-2-depth-layer-and-parallax-by-depth-signatures-and-details.md) decisions 1 and 12 (the package of `DepthLayer`, the same dependency), [ADR-0256](0256-perspective-floor-a-line-table-with-two-sources-an-exact-walk-and-a-perspective-layer.md) decision 9 and [ADR-0258](0258-perspective-floor-batch-1-the-line-table-its-entry-and-stage-the-model-and-the-layer.md) decision 1 (`PerspectiveLayer`, `LineScroll`), [ADR-0439](0439-themes-of-a-level-the-theme-file-and-the-fade.md) decision 1 (the theme types; `ThemeColors` was package-private) and [ADR-0441](0441-theme-generator-and-the-theme-tab-of-the-editor.md) decision 1 (`ThemeGenerator`); supersedes in part [ADR-0357](0357-water-file-format-loader-and-water.md) decision 1 (the default values of a water file, and `line` optional) and [ADR-0461](0461-images-texts-and-scenery-drawn-through-one-shape.md) decision 17 (`Argb` internal). [ADR-0142](0142-screen-flash-and-fade-in-graphics.md) (the screen flash) and [ADR-0211](0211-particle-emitters-in-graphics.md) (the particles) keep their place in `graphics`

## Context

- `graphics` held two layers, the images and the sprites and, over them, the scenery of a level; `ParallaxLayer` and `DepthLayer` alone made every user of `graphics` depend on `camera` (`OQ-287`, finding GFX-5).
- A tool for a designer, `ThemeGenerator`, shipped in every game (`OQ-314`, GFX-25).
- A water file that left out `line` drew its water at the line 440 of any level, the one of Fox Hop, without an error (`OQ-313`, GFX-18).
- The parallax and perspective layers had setters without getters (GFX-19), `Shapes.fillRectangle` returned nothing, so no opacity could be chained (USE-12), and the editors formatted and parsed colors themselves, the helper of `graphics` being package-private (GFX-24).

## Decision

1. **A new optional module, `lionengine-scenery`**, package `com.b3dgs.lionengine.scenery`, on `graphics`, `camera`, `render-api`, `resources` and `core`. It holds the backgrounds, the parallax, perspective and depth layers, the line scroll, the waters and the themes, with their loaders, definitions and formats.
2. **`graphics` no longer depends on `camera`.** `scenery` sees the value object `Projection`, never a `Camera`, as before.
3. **The types keep their names; only their package changes.** What a game changes in its imports:

   | Before | Now |
   |---|---|
   | `com.b3dgs.lionengine.graphics.Background`, `BackgroundDefinition`, `BackgroundLoader` | `com.b3dgs.lionengine.scenery`, the same names |
   | `com.b3dgs.lionengine.graphics.ParallaxLayer`, `PerspectiveLayer` (with `PerspectiveLayer.Orientation`), `DepthLayer`, `LineScroll` | `com.b3dgs.lionengine.scenery`, the same names |
   | `com.b3dgs.lionengine.graphics.Water`, `WaterDefinition`, `WaterLoader` | `com.b3dgs.lionengine.scenery`, the same names |
   | `com.b3dgs.lionengine.graphics.Theme`, `ThemeDefinition`, `ThemeFade`, `ThemeLoader`, `ThemeView` | `com.b3dgs.lionengine.scenery`, the same names |
   | `com.b3dgs.lionengine.graphics.ThemeGenerator` | `com.b3dgs.lionengine.editor.ThemeGenerator` |

   The game adds the dependency `lionengine-scenery`, or gets it through `composition`; it declares `lionengine-camera` if it had it through `graphics` only.
4. **`ThemeGenerator` is in `editor`**, desktop only. On Android a game ships the theme file it generated. `FrameComparison` and `FrameDifference` stay public in `graphics`, beside the frame capture.
5. **A water file states its `line`**, and the other members default to a still and clear water: `band` `1`, `tide.lines`, `ripple.amplitude`, `tint.opacity` and `surface.opacity` `0`, both colors `#FFFFFF`. A file without `line` is refused with a `DefinitionException` (`Missing value`, field `line`). The version of the format stays `1`, since version 11 is not released, as [ADR-0476](0476-bodies-met-by-rays-the-same-bits-everywhere-and-a-floor-that-is-no-wall.md) did for the words of a body.
6. **`ParallaxLayer` and `PerspectiveLayer` have a getter for each value of their setters.**
7. **`Shapes.fillRectangle` returns the command buffer**, to chain the other fields of its entry: `shapes.fillRectangle(commands, x, y, width, height).alpha(0.5F)`. The other shapes may add several entries and still return nothing.
8. **`Argb` of `graphics` is public**: the text of a color as the definition files write it, its reading, and the product of two colors. The two editor modules use it in place of their own code.

## Details chosen by the batch

- Public members of `Argb`: `ALPHA_SHIFT`, `OPAQUE`, `multiply`, `toText` (`#RRGGBB` when opaque, else `#AARRGGBB`), `toRgbText` (the alpha dropped), `toArgbText` (always eight digits), `isColor` and `parse`, which refuses another text with an `IllegalArgumentException` (`Not a color #RRGGBB or #AARRGGBB: ...`). `core` keeps its package-private `ColorText`, which does the same.
- `ThemeColors` is public in `scenery`, a type for a tool, not for a game: the generator, now in another module, must round as the loader does. Members: `DEPTH_FULL` (`8`), `DEPTH_LOW` (`4`), `quantize` and `mix`; `mix` now refuses a whole that is not positive and a part outside `[0, whole]`.
- Getters of `ParallaxLayer`: `getFactorX`, `getFactorY`, `getOffsetX`, `getOffsetY`, `getDriftX`, `getDriftY` (the speeds), `isRepeatX`, `isRepeatY`, `getBandCount`, `getBandLines(band)`, `getBandFactor(band)`; `getLayer` was there.
- Getters of `PerspectiveLayer`: `getScaleTop`, `getScaleBottom`, `getNearFactor`, `getFactorY`, `getOffsetX`, `getOffsetY`, `getDrift` (the speed), `getOrientation`, `getLayer`, `isCentered` with `getVanishingX`, `0` while the vanishing point is the center of the width, which each render decides, and `getWidth`, `0` for the width of the frame.
- The surface line of a water counts as an effect, so it is off by default like the tide, the ripple and the tint.
- Four defaults that do nothing while the sizes are `0` are kept: see "Costs".
- The theme tab of the editor refuses a six-digit color with a wrong digit with its own message, `Not a color #rrggbb`, and shows a wrong color of the previewed document as black, where it threw.
- The field `exit` of the example `MeadowRun` is `exitArea` (Sonar S1845).

## Options considered

- **Sub-packages of `graphics`** (`OQ-287`, B). Not chosen: every user of `graphics` would still depend on `camera`.
- **One module and one package** (`OQ-287`, C). Not chosen, for the same reason.
- **Keep the water values of Fox Hop, without its name** (`OQ-313`, B). Not chosen: a forgotten `line` stays without an error.
- **An artifact of reference checks for the tests of a game** (`OQ-314`, B), **or leave the tools** (C). Not chosen: two small classes do not need an artifact, and a generator has no use in a game.
- **An invisible entry for an empty rectangle**, so that a chained field always has its entry. Rejected: `Shapes` promises that a shape of no area adds nothing.

## Consequences

- **Positive consequences:** `tilemap`, `ui` and `inventory-ui` no longer bring `camera`, nor the code of the scenery; a water file cannot take the line of another game; a designer's tool is not in a game.
- **Costs / constraints:**
  - the imports of every game with a scenery change;
  - a water file that relied on a default other than `line` changes its look without an error;
  - `tide.seconds` `6`, `ripple.length` `14`, `ripple.speed` `20` and `ripple.strip` `2` are still the numbers of Fox Hop: they have no effect while the size of their effect is `0`, and give a usable wave to a file that states a size only;
  - a group that gives only its color draws nothing, its opacity being `0`;
  - a water without any effect still adds its two entries, at the opacity `0`, and its line-scroll stage;
  - `Shapes.fillRectangle` adds no entry when the rectangle covers no pixel: a field chained on it, such as `alpha`, then changes the entry before it. The method documents it; do not chain on a rectangle that may be empty.
- **Impact on modules and APIs:** `composition`, `edit-live`, `editor`, the examples and the showcase depend on `scenery`; `editor-swing` has it through `editor`. No third-party dependency.
- **Impact on tests and documentation (including Android/DEX compatibility):**
  - the tests of the scenery moved with it; new: `ThemeColorsTest`, `ParallaxLayerAtlasTest`, `ShapesTest.testFillRectangleChained`, `ParallaxLayerTest.testGetters`, `PerspectiveLayerTest.testGetters`, `ArgbTest.testNotColor` and `testIsColor`, `WaterLoaderTest.testLineRequired`, `WaterTest.testNeutral`, `DebugShapesExampleTest.testGauge`;
  - no data file changed: the three water files of the repository state every member, and the recorded frames of the showcase are the same;
  - `scenery` is a shared module, built for Android as `graphics` is, with no new JDK API. The device test `ThemesTest.testGenerator` is replaced by `testGenerated`, since `editor` is not on a device: it checks `ThemeColors` and reads and draws a theme of the members the generator writes;
  - the benchmark of the depth layer runs from `lionengine-scenery`, which the benchmark command and its workflow name.

## Validation

The options are decided by the owner's answer of 2026-12-22, the new module among them; the details above await his review in the pull request. `mvn verify` passed on the batch.

- Left: `LevelThemeGrid.quantize` of `editor-swing` still copies `ThemeColors.quantize`; the points of GFX-19 other than the getters.
- `Argb` and `ThemeColors` have no compiled example: they are for the author of a tool.
- Not checked: the Gradle build, the Android lint and the emulator (the device tests were compiled against the Android classes, and `ThemesTest` ran on the JVM), a game on a screen, Sonar, and the water files of the games outside this repository.
