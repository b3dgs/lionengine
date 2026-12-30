# Scenery

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Draw a background in parallax: sky, mountains, clouds scrolling slower than the world

- Module: `scenery`, `graphics`, `render-api`
- Types: `ParallaxLayer`, `Image`, `CommandBuffer`
- Example: `ParallaxExample`
- Since: 11.0.0

`new ParallaxLayer(image)`, `setFactor(x, y)` (part of the scroll followed: `0` still, `1` with the world, the default), `setOffset(x, y)` (pixels, Y down), `setDrift(x, y)` (pixels per second, Y up), `setRepeat(x, y)` (X only by default), `setLayer(layer)`, `setTint(argb)`, `setRaster(indexMap, linePalette)`. Each frame `layer.update(seconds)` for the drift and `layer.render(commands, view.getPixelX(), view.getPixelY(), width, height)` with the `CameraView` sampled for the frame. `setBands(lines, factors)` cuts the image into bands of rows from its top, each following its own part of the horizontal scroll (`ParallaxExample.runBands`). The caller keeps the image loaded

## Draw a floor or a ceiling in perspective: each row of an image at its own horizontal scale and speed, without seam at any scroll

- Module: `scenery`, `graphics`, `render-api`
- Types: `PerspectiveLayer`, `Image`, `CommandBuffer`
- Example: `PerspectiveFloorExample`
- Since: 11.0.0

`new PerspectiveLayer(image)` over an image drawn in perspective by its artist, the far edge first, kept loaded by the caller. `setScale(top, bottom)` (frame pixels per texel at the far and near edges: their ratio is the depth), `setFactor(near, y)` (the speed of the near edge relative to the scroll), `setOffset(x, y)`, `setDrift(pixelsPerSecond)` with `update(seconds)`, `setVanishingX(x)`, `setOrientation(PerspectiveLayer.Orientation.FLOOR or CEILING)`, `setWidth(pixels)`, `setLayer(layer)`. Each frame `render(commands, scrollX, scrollY, width, height)`, one layer per view. To change the scale or the factor in play without moving the plane, give the scroll of the last frame shown: `setScale(top, bottom, scrollX)`, `setFactor(near, y, scrollX)`. `getRowScale(row)`, `getRowStart(row)` place something on a row

## Build a background of parallax layers and planes in perspective from a definition file, and give it new values while it runs

- Module: `scenery`, `graphics`, `core`, `render-api`
- Types: `BackgroundLoader`, `BackgroundDefinition`, `Background`, `ParallaxLayer`, `PerspectiveLayer`, `Unit`
- Example: `BackgroundExample`
- Since: 11.0.0

A `lionengine.background` file, version 1: `horizon` (pixels, Y down); `parallax`, a list of layers (`name`, `image`, `factor` {`x`, `y`} in `[0, 2]`, `follow` the name of a plane whose far edge it follows, `x`, `y`, `anchor` `TOP` or `HORIZON`, `align` `TOP` or `BOTTOM`, `drift`, `repeat`, `layer`, `bands` [{`lines`, `factor`}]); `perspective`, a list of planes (`name`, `image`, `orientation`, `factor` {`near`, `y`}, `scale` {`far`, `near`}, `x`, `y`, `anchor`, `drift`, `vanishing`, `width`, `layer`); only the names and the images are required. `new BackgroundLoader(resources).load(key)`, then `new Background(definition, cache)`; each frame `update(seconds)` and `render(commands, scrollX, scrollY, width, height)`: the layers then the planes, in the order of the file. `getParallax(name)`, `getPerspective(name)`; `setDefinition(next)` applies a definition of the same names and images in place; `close()` releases the images

## Draw a water from a definition file: a surface moved by a tide, the rows of the water in a line program, a wave, a tint and a surface line, given new values while it runs

- Module: `scenery`, `graphics`, `render-api`
- Types: `WaterLoader`, `WaterDefinition`, `Water`, `LineProgram`, `LineScroll`, `CommandBuffer`
- Example: `WaterExample`
- Since: 11.0.0

A `lionengine.water` file, version 1: `line`, required (the rest line of the surface, a level line from the top, Y down); each effect is off until the file gives its size: `band` (lines per band), `tide` {`lines`, `seconds`}, `ripple` {`amplitude`, `length`, `speed`, `strip`}, `tint` {`color`, `opacity`}, `surface` {`color`, `opacity`}, `layer`. `new WaterLoader(resources).load(key)`, `new Water(definition, frameHeight, shapes)`. Each frame `resolve(cameraLine, time)`; then, after the game wrote its segments and `setCameraY(cameraLine)` on its `LineProgram`, `apply(program, deepRow, firstRow, count)` (rows of the palette: the deepest one from the surface down, `count` bands over it); then `render(commands, width)` after the layers it covers. `getSurface()`, `getWaterLine()`, `getShift(line)`; `setDefinition(next)`; `close()` before the `Shapes`

## Give a level a theme from a definition file (a sky in bands of colors, the colors of the tiles by level line, tints by group, a background and a water), and fade to another theme by time or as the camera moves, in 8 or 4 bits per component

- Module: `scenery`, `graphics`, `render-api`
- Types: `ThemeLoader`, `ThemeDefinition`, `Theme`, `ThemeFade`, `ThemeView`, `LineProgram`, `LinePalette`, `ColorTransform`
- Example: `ThemeFadeExample`, `ThemeChangeExample`
- Since: 11.0.0

A `lionengine.theme` file, version 1, every member optional: `colorDepth` (`8` or `4`), `steps` of a fade (16), `sky` {`anchor`, `band`, `stops` [{`line`, `color`}]}, `gradation` {`palette` the key of a raster palette image, `band`, `colors` [{`source`, `stops`}]} in level lines, `tints` [{`group`, `color`, `amount`}], `background` and `water` the keys of their files. `new ThemeLoader(resources).load(key)`, then `new Theme(definition, cache, textures, frameHeight)`. Each frame `update(seconds)`, `render(commands, scrollX, scrollY, width, height)` (the sky, then the background), `apply(program, cameraY)`, `getLinePalette().resolve(program)`, the line palette given once to the tile map with `TileMap.setRaster`; `getTint(group)`, `getWater()` resolved with `getTime()`. `new ThemeFade(first, second)` goes from one to the other: `start(seconds)` then `update(seconds)`, or `follow(from, to, position)`; both themes have the same source colors of gradation, or none. `Theme` and `ThemeFade` are `ThemeView`s: keep one field of that type (`ThemeChangeExample`)

## Let themes follow each other in a loop with the time, such as the hours of a day (dawn, day, dusk, night), and tint the sprites and the background with the hour

- Module: `scenery`, `graphics`, `render-api`
- Types: `ThemeCycle`, `Theme`, `ThemeView`, `ParallaxLayer`, `PerspectiveLayer`, `Background`, `Sprite`
- Example: `ThemeCycleExample`
- Since: 11.0.0

`new ThemeCycle(List.of(new ThemeCycle.Phase(theme, hold, fade), ...))` over open `Theme`s, in seconds (`fade` above `0`; each neighbour compatible as for a `ThemeFade`). Each step `update(seconds)`; `setSpeed(factor)` (`0` stops the hours, not the clouds), `setCycleTime(seconds)`, such as `getStart(phase)`. It draws as a theme, a `ThemeView`, its `getLinePalette()` the same for its whole life. `getIndex()`, `getNextIndex()`, `getWeight()`, `getPresence(phase)` tell the hour. `getTintColor(group)` gives a color for `Sprite.setTint`, `Shapes.color`, `ParallaxLayer.setTint` or `PerspectiveLayer.setTint`; themes that all name the same background file draw one, `getBackground()`, whose layers the game tints before `render`. It owns its line palette, not the themes

## Dim or color a whole theme, sky, background and tints, by the weather or for a lightning: one light over a theme, a fade or a cycle

- Module: `scenery`, `graphics`, `render-api`
- Types: `ThemeView`, `ThemeCycle`, `ThemeFade`, `Theme`, `CommandBuffer`
- Example: `ThemeCycleExample`
- Since: 11.0.0

`view.setLight(0xRRGGBB)` of any `ThemeView`, before the frame is drawn, at any frame; the alpha is ignored, white (`CommandBuffer.NO_TINT`, the default) removes it; `getLight()`. It multiplies the bands of the sky (`render`), every line of `getLinePalette()` (`apply` then `resolve`, so every layer and sprite with that palette) and `getTintColor(group)`, which is the light itself for a group that is not listed. Not `getTint(group)` nor the water. A layer with the raster of the view takes no tint of the view besides: it would be lit twice. What the game draws with its own colors takes `Argb.multiply(color, view.getLight())`. A fade and a cycle do not read the light of their themes; a new view starts without light. Computed only when the light or the step changes, without allocation

## Recolor the layers of a background and the props of a stage line by line of the screen, with the hour: a palette per line on a parallax layer, on a layer of a background file and on the sprites of a depth layer

- Module: `scenery`, `graphics`
- Types: `ParallaxLayer`, `Background`, `DepthLayer`, `ThemeCycle`, `ImageCache`, `IndexMap`, `LinePalette`, `RasterPalette`
- Example: `RasterBackgroundExample`
- Since: 11.0.0

Once, with `palette` the `RasterPalette` of the image the themes name and `cycle` any `ThemeView`: `ParallaxLayer hills = cycle.getBackground().getParallax("hills")`, `IndexMap map = cache.bakeIndexMap(hills.getImage(), palette)`, `hills.setRaster(map, cycle.getLinePalette())`; the same for a sprite of a `DepthLayer`. Each frame before the present: `program.clear()`, `cycle.apply(program, 0)` (the line `0` of the gradation at the top of the frame), `cycle.getLinePalette().resolve(program)`, then render as usual. Any `LinePalette` works, without a theme. A new definition of the background keeps the raster, and the tint applies after it. Release each `IndexMap` when the scene ends. A `PerspectiveLayer` and a `DepthFloor` take a tint only

## Fill the offsets and the source rows of a line scroll: a wave, steps travelling from strip to strip, a reflection

- Module: `scenery`, `render-api`
- Types: `LineScroll`, `CommandBuffer`
- Example: `RasterEffectsExample`
- Since: 11.0.0

`new LineScroll(lines)` for the height of the logical frame. Each frame `clear()`, then by ranges of frame lines (world lines after `setCameraY`): `wave(fromLine, toLine, amplitude, wavelength, phase, linesPerStep)`, `steps(fromLine, toLine, stripHeight, strips, amplitude, step)`, `fill` and `set` for raw offsets in pixels, positive to the right; `mirror(fromLine, toLine, axisLine)` for a reflection, `rows` and `setRow` for the line each line shows. Then `render(commands, layer)`, once per frame, moves what is drawn up to that layer. The edge pixel repeats at the borders: to shift real pixels in, `commands.setGuard(n)` with the largest shift, draw the layers under the scroll and the scroll in `new Viewport(-n, 0, width + 2 * n, height)` with the camera `n` columns further left, then `resetViewport()` for the heads-up display

## Fill what a camera shows with a rain, a snow or a drifting mist, at the same density wherever it moves and however it zooms, leaning with the wind

- Module: `scenery`, `graphics`, `camera`
- Types: `Precipitation`, `ParticleEmitter`, `CameraView`, `Projection`
- Example: `PrecipitationExample`
- Since: 11.0.0

`new Precipitation(emitter)` over a `ParticleEmitter` of the game: a definition with a `gravity` and a `drag` (it falls at `gravity / drag`), a life longer than the time to cross the view, `.aligned(true)` for a streak, a capacity above the density times the largest view. `setDensity(particlesPerSquareMeter)` at any step (`0` at first), `setFallSpread(share)`. Each step, in place of `emitter.update` and after `view.sample(camera, 1.0)`: `update(seconds, view.getLeft(), view.getBottom(), view.getWidth(), view.getHeight())`. The game keeps the wind, the ground, the tint, the landings, `render` and `close` of the emitter, but does not call its `update`, `setPosition`, `setVelocity`, `setSizeVelocity` nor `start`. `clear()` fills the view again at once. For several depths, one emitter and one precipitation each, with the rectangle a `Projection` shows there
