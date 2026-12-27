# Themes of a level

A file that gives a level its look (sky, colors of the tiles by height, tints, background, water), a fade from one theme to another, a cycle of themes such as the hours of a day, a light over them such as that of the weather, and a generator of themes in the editor.

- State: Available
- Modules: `scenery`, `editor`, `editor-swing`
- Requirements: `REQ-RASTER-006`, `REQ-RASTER-007`, `REQ-RASTER-009`, `REQ-RASTER-011`
- Decision records (the reasons, opened by number): ADR-0245, ADR-0249, ADR-0355, ADR-0357, ADR-0439, ADR-0441, ADR-0461, ADR-0480, ADR-0483, ADR-0503, ADR-0511

## What it does

- Draws a sky in bands of colors, and gives the tiles colors that change with the height in the level.
- Gives a tint for each group of drawn objects a game names, and owns the background and the water it names.
- Fades from a theme to another, over a time or as the camera moves, without allocating.
- Lets themes follow each other in a ring with the time, at any speed: the hours of a day, the seasons.
- Tints at each frame, with the hour, what a game draws and the layers of its background.
- Dims or colors all of it by one light that changes at any frame: a cloudy sky, a lightning, the glow of the snow.
- Limits the colors to 4 bits per component when the file asks.
- In the editor: a tab with the colors, a preview over a level, a fade slider and a generator from a few key colors.

The tab "Themes" of the editor window (light and dark) is another thing.

## Rules

Units: colors are `0xRRGGBB`, opaque; times are seconds. A frame line counts from the top of the logical frame, a level line is a row of pixels from the top of the level, both downwards.

### Colors

- `colorDepth` is `8` or `4`. At `4`, each component of every color read, interpolated or generated is rounded to the nearest multiple of `17`.
- Between two stops, each component is interpolated linearly and rounded to the nearest; before the first stop the first color, after the last the last one. The color of a band is taken at its first line.

### A theme

- `new Theme(definition, cache, textures, lines)`: `lines` is the number of lines of the line programs of the game, the height of the frame. `Theme`, `ThemeFade` and `ThemeCycle` are each a `ThemeView`: a game keeps one field, the fade during the change, the second theme after it.
- `update(seconds)` advances the background and the time `getTime()`, with which the game resolves the water `getWater()`.
- `render(commands, scrollX, scrollY, width, height)` draws the sky, then the background. The sky is one tinted rectangle of the width of the frame per band, on the layer `Theme.SKY_LAYER`, under every other one; its last band reaches the bottom of the frame.
- With the anchor `HORIZON`, the lines of the sky count from the horizon of the background, from the top of the frame without background.
- `apply(program, cameraY)` writes the bands of the gradation into the line program of the tiles, anchored to the world: the same colors stay on the same rows of the level when the camera moves, and the last band continues below. A tile map draws them with `getLinePalette()` ([`raster-effects.md`](raster-effects.md)). Without gradation, it writes nothing and the palette is `null`.
- `getTint(group)` is the color transform of a group, a mask toward its color, `ColorTransform.NONE` for a group the theme does not list. A mask is baked into an image ([`sprite.md`](sprite.md)): it is for what is baked once per theme.
- `getTintColor(group)` is the same tint as a color to multiply with, `0xFFRRGGBB`, for what is tinted at each frame: `Sprite.setTint`, `Shapes.color`, `CommandBuffer.tint`, or `setTint` of a layer. Each component is `255 + (component - 255) * amount`, rounded to the nearest, never quantized; `CommandBuffer.NO_TINT` for a group that is not listed. White becomes the same color as by the mask; a multiplication never lightens, and black stays black.

### The tint of a background

- `ParallaxLayer.setTint(argb)` and `PerspectiveLayer.setTint(argb)` multiply the colors and the opacity of the image, `CommandBuffer.NO_TINT` by default. The tint is not in the background file, and a new definition keeps it.
- No tint is applied by itself: the game gives each layer the tint of the group it chooses, before it renders the view: `background.getParallax("hills").setTint(view.getTintColor("hills"))`. The alpha of the tint shows a layer by the hour, such as a layer of stars.

### A fade

- `new ThemeFade(first, second)`: refused with an `IllegalArgumentException` when the themes have another number of lines, when one only has a gradation, or when the source colors of their palettes differ.
- `start(duration)`, a duration above `0`, then `update(seconds)` moves the weight from `0` to `1` in that time. `follow(from, to, position)` sets it from a position between two others, clamped, so walking back fades back; equal or non-finite positions are refused. It stops a fade by time. `update` advances the two themes too.
- The weight is rounded to the `steps` of the first theme. The rows of the gradation and the tints of every step are computed when the fade is made, the colors of the sky when their step is drawn, at the color depth of the first theme. At the step `0`, the colors are those of the first theme; a source color that neither theme changes is never rounded.
- The bands of the sky and of the gradation are those of the first theme, their number too: a stop of the second theme below the last band of the first is seen only after the fade. A sky of one theme only is drawn at the opacity of its theme; a tint of one theme only keeps its color and its amount goes from or to `0`.
- When both themes name the same background file, the one of the first theme is drawn; otherwise both, at the opacities `1 - weight` and `weight`.
- The water and its time are those of the second theme from the half of the fade.

### A cycle

- `new ThemeCycle(phases)` takes a list of `ThemeCycle.Phase(theme, hold, fade)`, at least one: the theme is shown alone for `hold` seconds, at least `0`, then fades to the theme of the next phase in `fade` seconds, above `0`; the last phase fades to the first. The period is the sum of these times. A theme may be in several phases, and a ring of one phase shows its theme.
- Each pair of neighbours, the last and the first included, follows the rules of a fade and is refused the same way.
- The time in the cycle, `getCycleTime()`, is in `[0, getPeriod())` and starts at `0`, the start of the first phase. `setCycleTime(seconds)` takes any finite time, wrapped into the period; `getStart(phase)` is the time a phase starts at.
- `update(seconds)` advances each theme once by the time given (the drift of the background, the time of the water) and the cycle by that time multiplied by `setSpeed(factor)`, `1` by default, `0` to stop the hour. So the hours run faster than the clouds.
- In a hold, the cycle shows what the theme alone shows; in a fade, what a `ThemeFade` between the two themes shows at that weight, rounded to the `steps` of the theme it leaves, on its bands and at its color depth. The time in the cycle is not rounded.
- `getIndex()` is the phase the cycle is in, `getNextIndex()` the one after it, `getWeight()` the weight of the next theme, `0` in a hold. `getPresence(phase)` is the part of one phase in what is shown, `0` when it is neither of the two: the opacity of the stars, the strength of a torch. A sun is placed from `getCycleTime()`.
- `getLinePalette()` is one palette for the life of the cycle: a tile map takes it once. The band `i` is the row `1 + i` at every time, and its colors change with the step: they are read by `LinePalette.getColor(line, color)`, as the rows of its raster palette hold the source colors only.
- The colors of the sky and of the gradation are computed when `render` or `apply` finds another step, in arrays kept for the life of the cycle, never when the cycle is made; only the tints of every step are. `apply` tells the texture store of the new colors by itself: `LinePalette.resolve` returns `true` only when a line takes another row.
- When every theme names the same background file, the background of the first theme is the only one drawn, opaque, and `getBackground()` gives it, to tint its layers with the hour. Otherwise `getBackground()` is `null`, two neighbours draw theirs as in a fade, and the game tints the layers of each theme.
- The water is that of the theme the cycle leaves, then, from the half of the fade, that of the next one: themes that name the same water file show no change.
- So that nothing jumps at the end of a fade, the themes of a cycle use the same bands and the same anchor of the sky, the same `band` and last line of the gradation, and the same `colorDepth`. A slow fade uses `64` steps: over 30 seconds, a step lasts half a second.
- A cycle is made in code, over theme files.

### The light

- `setLight(argb)` of a `ThemeView`, a theme, a fade or a cycle, is a color that multiplies the colors the view gives, component by component, each product divided by `255` and rounded to the nearest. `CommandBuffer.NO_TINT`, white, is no light, the default, and changes no color. The alpha is ignored; `getLight()` is `0xFFRRGGBB`.
- It is set at any time: `getTintColor` follows at once, the sky and the line palette at the next `render`, the line palette also at the next `apply`. A game sets it before it draws the frame.
- Under the light: the bands of the sky, whose opacity is kept; every line of the line palette, the lines without row included; `getTintColor(group)`, a group that is not listed giving the light itself.
- Not under the light: `getTint(group)`, a mask baked once; the water, whose colors are those of its file; the rows of the raster palette of the line palette.
- A layer of the background with the line palette of the view (`ParallaxLayer.setRaster`) is lit through it. A layer with a tint is lit by the tint of `getTintColor` the game gives it at each frame; with both, it is lit twice: a layer with the raster takes no tint of the view. A layer with neither is not lit.
- At the color depth `4`, the product is rounded again to 4 bits, in the sky and in the line palette, a source color the theme keeps included. A tint is never rounded.
- The light belongs to its view: a fade and a cycle neither read nor change the light of their themes, and the game gives its light to the new view when the view changes. A theme drawn beside a cycle, for a lightning, takes the light and an `apply` of its own.
- The colors of every line are computed again when the light or the step changed since the last frame. In another frame, only those of the lines whose row changed are: none when the lines did not scroll.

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
| `ThemeCycle` | themes that follow each other with the time | `ThemeCycleExample` |
| `ThemeView.setLight` | a light over any of them | `ThemeCycleExample` |
| `ThemeColors` | quantization and interpolation | |
| `ThemeGenerator` | theme from key colors | `ThemeGenerateExample` |

In the showcase, Crimson Fell runs through dawn, day, dusk and night in a cycle of four minutes.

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
- A theme owns its background, its water, its line palette and the shapes of its sky; `close()` releases them, once; a closed theme, fade or cycle throws an `IllegalStateException` when it is updated, drawn, applied or asked for a tint, a palette or the water. A theme that cannot be built keeps nothing loaded.
- A fade and a cycle own their line palette only: the themes stay open for the code that made them, which closes them after. The owner of a tile map gives it the line palette of the new view when the view changes.
- Drawing, applying, tinting, lighting, fading and moving in a cycle allocate nothing.

## Platforms

`scenery` is the same on the desktop and on Android; the generator is on the desktop only.

## Editor impact

- A cycle, a light and the tint of a layer are code: they have no file, no schema and no view.
- The format is registered with its schema: `validate` and `apply` handle its files and they round trip.
- The tab of a theme shows its inspector, a grid of its colors (the stops of the sky, the source colors, their color in each band), and a preview drawn as a game draws it: over a level the user chooses, faded to a second theme by a slider, the camera moved by dragging. The level, the second theme, the camera and the weight are not in the file.
- The preview follows the files its theme, its level and its second theme name, as edited. A theme that cannot be built leaves the view as it was and shows the refusal.
- The generator dialog asks the palette, the four key colors, the contrast, the depth and the two last lines, and applies the result as one undoable group: `colorDepth`, `sky`, `gradation` and `tints` are replaced, the other members stay.

## Tests

- `ThemeLoaderTest`, `ThemeColorsTest`, `ThemeSchemaContractTest`: the members, their defaults, each refusal, the 4-bit rounding.
- `ThemeTest`, `ThemeFadeTest`: the frames at the start, the half and the end of a fade, the rows of the gradation, by time and by position, no allocation.
- `ThemeCycleTest`: in each hold, in each fade and at the wrap, what the matching theme or fade shows; any time, the speed, rings of one, two and four phases, one background or several, each refusal, no allocation. `ParallaxLayerTest`, `PerspectiveLayerTest`, `BackgroundTest`: the tint of a layer.
- `ThemeLightTest`: a theme, a fade and a cycle in a hold and in a fade under a light, against colors computed by hand; in 4 bits; a light removed; lines that scroll; one update of the texture store per change and none without; no allocation. `RasterBackgroundExampleTest`: the pixels of a layer under a light on the CPU renderer.
- `ThemeGeneratorTest`; `LevelThemePreviewTest` and `LevelThemeTabTest`: the preview, the slider, the dialog undone as one, the files followed.
- `ThemeFadeExampleTest`, `ThemeChangeExampleTest`, `ThemeCycleExampleTest`, `ThemeGenerateExampleTest`; on an Android device or emulator, `ThemesTest` of `android/verification`.

## Not done

- Reloading a theme in the in-game editor while the game runs.
- A file of a cycle, and its preview in the editor.
- A theme mixed from more than two themes at once.
- A mask toward a color at each frame, as a fog: a light multiplies, so it never lightens.
- A light over the water.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 535
-->
