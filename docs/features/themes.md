# Themes of a level

A file that gives a level its look (sky, colors of the tiles by height, tints, background, water), a fade from one theme to another, and a generator of themes in the editor.

- State: Available
- Modules: `scenery`, `editor`, `editor-swing`
- Requirements: `REQ-RASTER-006`, `REQ-RASTER-007`
- Decision records (the reasons, opened by number): ADR-0245, ADR-0249, ADR-0355, ADR-0357, ADR-0439, ADR-0441, ADR-0461, ADR-0480, ADR-0483

## What it does

- Draws a sky in bands of colors, and gives the tiles colors that change with the height in the level.
- Gives a tint for each group of drawn objects a game names, and owns the background and the water it names.
- Fades from a theme to another, over a time or as the camera moves, without allocating.
- Limits the colors to 4 bits per component when the file asks.
- In the editor: a tab with the colors, a preview over a level, a fade slider and a generator from a few key colors.

The tab "Themes" of the editor window (light and dark) is another thing.

## Rules

Units: colors are `0xRRGGBB`, opaque; times are seconds. A frame line counts from the top of the logical frame, a level line is a row of pixels from the top of the level, both downwards.

### Colors

- `colorDepth` is `8` or `4`. At `4`, each component of every color read, interpolated or generated is rounded to the nearest multiple of `17`.
- Between two stops, each component is interpolated linearly and rounded to the nearest; before the first stop the first color, after the last the last one. The color of a band is taken at its first line.

### A theme

- `new Theme(definition, cache, textures, lines)`: `lines` is the number of lines of the line programs of the game, the height of the frame. `Theme` and `ThemeFade` are both a `ThemeView`: a game keeps one field, the fade during the change, the second theme after it.
- `update(seconds)` advances the background and the time `getTime()`, with which the game resolves the water `getWater()`.
- `render(commands, scrollX, scrollY, width, height)` draws the sky, then the background. The sky is one tinted rectangle of the width of the frame per band, on the layer `Theme.SKY_LAYER`, under every other one; its last band reaches the bottom of the frame.
- With the anchor `HORIZON`, the lines of the sky count from the horizon of the background, from the top of the frame without background.
- `apply(program, cameraY)` writes the bands of the gradation into the line program of the tiles, anchored to the world: the same colors stay on the same rows of the level when the camera moves, and the last band continues below. A tile map draws them with `getLinePalette()` ([`raster-effects.md`](raster-effects.md)). Without gradation, it writes nothing and the palette is `null`.
- `getTint(group)` is the color transform of a group, `ColorTransform.NONE` for a group the theme does not list.

### A fade

- `new ThemeFade(first, second)`: refused with an `IllegalArgumentException` when the themes have another number of lines, when one only has a gradation, or when the source colors of their palettes differ.
- `start(duration)`, a duration above `0`, then `update(seconds)` moves the weight from `0` to `1` in that time. `follow(from, to, position)` sets it from a position between two others, clamped, so walking back fades back; equal or non-finite positions are refused. It stops a fade by time. `update` advances the two themes too.
- The weight is rounded to the `steps` of the first theme. The colors of the sky, the rows of the gradation and the tints of every step are computed when the fade is made, at the color depth of the first theme.
- The bands of the sky and of the gradation are those of the first theme, their number too: a stop of the second theme below the last band of the first is seen only after the fade. A sky of one theme only is drawn at the opacity of its theme; a tint of one theme only keeps its color and its amount goes from or to `0`.
- When both themes name the same background file, the one of the first theme is drawn; otherwise both, at the opacities `1 - weight` and `weight`.
- The water and its time are those of the second theme from the half of the fade.

### The generator

- `ThemeGenerator` takes the colors `skyTop`, `skyHorizon`, `light` and `shade`, a contrast in `[0, 1]` (default `0.5`) and a color depth (default `8`), and `generate(palette, sources, skyLines, levelLines)` returns the bytes of a theme file.
- The sky goes from `skyTop` at line `0` to `skyHorizon` at `skyLines`. Each source color of the palette is moved toward `light` at the top of the level and toward `shade` at `levelLines`, by the contrast times `ThemeGenerator.MAX_SHIFT_PERCENT` (50 percent). No tint. The same inputs give the same bytes.
- It is a desktop tool: a game ships the file it wrote.

## API

Modules `scenery` and `editor`; signatures: [`lionengine-scenery.txt`](../agent-pack/api/lionengine-scenery.txt). `ThemeGenerator` is in `editor`.

| Type | Role | Example |
|---|---|---|
| `ThemeLoader`, `ThemeDefinition` | the file | `ThemeFadeExample` |
| `Theme`, `ThemeView`, `ThemeFade` | the look of a level, and its change | `ThemeFadeExample`, `ThemeChangeExample` |
| `ThemeColors` | quantization and interpolation | |
| `ThemeGenerator` | theme from key colors | `ThemeGenerateExample` |

## Files and formats

`"format": "lionengine.theme"`, version `1`, one theme per file, read by `new ThemeLoader(resources).load(key)`. Each member is optional but those marked required.

- `colorDepth`: `8` (default) or `4`. A color that is not a multiple of 17 is accepted at `4`, and rounded.
- `steps`: the steps of a fade from this theme, `2` to `64`, default `16`.
- `sky`: `anchor`, `TOP` (default) or `HORIZON`; `band`, the height of a band in lines, at least `1`, default `1`; `stops`, required, at least one `{line, color}`, the lines strictly increasing.
- `gradation`: `palette`, required, the key of a raster palette image whose first row gives the source colors of the tileset; `band`, at least `1`, default `16` level lines; `colors`, a list of `{source, stops}`, the lines from `0`. A source color without entry keeps its color.
- `tints`: a list of `{group, color, amount}`: a name of 1 to 32 characters, unique; `amount` in `[0, 1]`, default `0.5`.
- `background`, `water`: the keys of a `lionengine.background` and of a `lionengine.water` file ([`background-file.md`](background-file.md)), read with the theme.

A mistake is a `DefinitionException` with the file, the line and the field: a stop not after the one before, a source that is not in the palette or given twice, a group given twice, a color depth other than `4` and `8`, an unknown member.

The parallax groups of `lionengine.background` have an optional list `bands` of `{lines, factor}`: horizontal bands of the image, each at its own horizontal factor.

## Lifecycle and threads

- Runtime thread only.
- A theme owns its background, its water, its line palette and the shapes of its sky; `close()` releases them, once; a closed theme or fade throws an `IllegalStateException` when it is updated, drawn, applied or asked for a tint, a palette or the water. A theme that cannot be built keeps nothing loaded.
- A fade owns its line palette only: the two themes stay open for the code that made them. The owner of a tile map gives it the line palette of the new view when the view changes.
- Drawing, applying, tinting and fading allocate nothing.

## Platforms

`scenery` is the same on the desktop and on Android; the generator is on the desktop only.

## Editor impact

- The format is registered with its schema: `validate` and `apply` handle its files and they round trip.
- The tab of a theme shows its inspector, a grid of its colors (the stops of the sky, the source colors, their color in each band), and a preview drawn as a game draws it: over a level the user chooses, faded to a second theme by a slider, the camera moved by dragging. The level, the second theme, the camera and the weight are not in the file.
- The preview follows the files its theme, its level and its second theme name, as edited. A theme that cannot be built leaves the view as it was and shows the refusal.
- The generator dialog asks the palette, the four key colors, the contrast, the depth and the two last lines, and applies the result as one undoable group: `colorDepth`, `sky`, `gradation` and `tints` are replaced, the other members stay.

## Tests

- `ThemeLoaderTest`, `ThemeColorsTest`, `ThemeSchemaContractTest`: the members, their defaults, each refusal, the 4-bit rounding.
- `ThemeTest`, `ThemeFadeTest`: the frames at the start, the half and the end of a fade, the rows of the gradation, by time and by position, no allocation.
- `ThemeGeneratorTest`; `LevelThemePreviewTest` and `LevelThemeTabTest`: the preview, the slider, the dialog undone as one, the files followed.
- `ThemeFadeExampleTest`, `ThemeChangeExampleTest`, `ThemeGenerateExampleTest`; on an Android device or emulator, `ThemesTest` of `android/verification`.

## Not done

- Reloading a theme in the in-game editor while the game runs.
- A fade between more than two themes at once: a game chains the fades.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 535
-->
