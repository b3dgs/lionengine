# Sprites

One frame of an image placed, scaled, turned and colored on the screen, with what draws from images beside it: baked color variants, a font of cells, parallax layers and a screen flash.

- State: Available
- Modules: `graphics`, `scenery` (`ParallaxLayer`), `render-api`, `examples`
- Requirements: `REQ-SPRITE-001` to `REQ-SPRITE-013`, `REQ-SPR-001`
- Decision records (the reasons, opened by number): ADR-0003, ADR-0014, ADR-0016, ADR-0026, ADR-0033, ADR-0056, ADR-0057, ADR-0111, ADR-0136, ADR-0142, ADR-0194, ADR-0196, ADR-0252, ADR-0461, ADR-0479, ADR-0483, ADR-0505, ADR-0528

## What it does

- Draws many light sprites from one shared image, each by one render command.
- Tints and fades a sprite at each frame, and bakes once what a frame cannot do: team colors, gray, a white silhouette.
- Writes a line of text from the cells of a sheet.
- Fills the background with images that scroll slower than the world.
- Covers the screen with a flash or a fade.

## Rules

Pixels of the logical frame, Y down; angles in degrees.

### The sprite

- `new Sprite(image)` has one frame, the whole image. `new Sprite(sheet)` has the cells of the sheet, `new Sprite(sheet, variant)` the same cells drawn from another image of the same size. `setFrame(index)` chooses one; an index out of range is an `IndexOutOfBoundsException`.
- The frame is scaled, then rotated, then translated, all about its pivot: pixels from the top-left corner of the frame, by default the center of the image or the pivot of the sheet. It may lie outside the frame.
- `setPosition` is where the pivot is drawn. `setScale(x, y)`: a negative scale mirrors, zero hides. `setRotation` turns counter-clockwise as seen on the screen and is kept as given. `setLayer`, `0` by default. Every number must be finite.
- `setTint(argb)` multiplies the colors and `setAlpha(alpha)` the opacity; no tint and full opacity by default. Every render backend applies them (ADR-0479).
- `render(commands)` adds one entry; `render(commands, x, y)` adds it at a position computed for the frame, without changing the sprite. Entries are drawn by ascending layer, then in the order added, with the sampling of their texture, sharp by default. An empty trimmed frame adds none.
- A sprite owns no image and releases nothing. Once the handle of its image is released, it refuses to draw with an `IllegalStateException`, even while another user keeps the image cached. The image of a reload is drawn from the next frame.
- A sprite takes a normal map ([`lights-and-layer-effects.md`](lights-and-layer-effects.md)), a palette per line ([`raster-effects.md`](raster-effects.md)) or a shader of the game ([`materials-and-meshes.md`](materials-and-meshes.md)).

### Color transforms

- A `ColorTransform` starts from `ColorTransform.NONE` and applies its parts in this order: color mapping, grading, mask, tint, alpha.
  - `withMapping(mapping)`: a `ColorMapping` replaces exact `0xAARRGGBB` colors, alpha included. Every pixel is mapped once, so two colors may be swapped.
  - `withGrading(matrix)`: a `ColorMatrix` of 4 rows by 5 values; `ColorMatrix.saturation(s)` gives gray at `0`, with the weights `0.213`, `0.715` and `0.072` of the red, green and blue.
  - `withMask(rgb, amount)`: every pixel is blended toward one color, its alpha kept.
  - `withTint(argb)`, `withAlpha(alpha)`.
- `ImageCache.bake(image, transform)` computes the whole transform into a variant of the image, cached and shared by its text, released by each handle. An identity transform gives the image itself, and a reload of the image leaves its variants unchanged. A sprite never bakes.
- `getBakedPart()` is the mapping, the grading and the mask; `getFramePart()` the tint and the alpha, for `Sprite.setTint` and `setAlpha`. The mapping, the grading and the mask are rounded to 8 bits before the tint and the alpha, so that both ways give the same pixels.
- Team colors: `cache.bake(sheet.getImage(), ColorTransform.NONE.withMapping(sheet.getTemplate("red")))`, then `new Sprite(sheet, variant)`. The templates are in the file of the sheet ([`sprite-sheet.md`](sprite-sheet.md)).

### Colors in code

- `Argb.mix(from, to, weight)` is the color between two others: the red, the green and the blue each go from one to the other by the weight and are rounded to the nearest, a half up. The weight is brought back into `[0, 1]`; `NaN` gives black.
- It ignores the alpha of both and gives `0xRRGGBB`: `Argb.OPAQUE | Argb.mix(from, to, weight)` is the opaque color.
- `Argb.multiply(first, second)` tints a color by another. Neither allocates.

### Bitmap font

`new BitmapFont(sheet, characters, advance)` gives one character per cell of a grid sheet, in cell order, each once, all of the same advance and as high as a cell. A character without a cell is drawn as its upper-case form, else as `?`, else not at all; a space is never drawn. `draw(commands, text, x, y, style)` takes a `TextStyle` (alignment, whole scale, tint, layer). `x` is the left edge, the center or the right edge of the text by its alignment, `y` its top; its width is the number of characters times the advance times the scale. Fonts read from a file, and boxes of text, are in [`text.md`](text.md).

### Parallax layer

- `new ParallaxLayer(image)`, drawn by `render(commands, scrollX, scrollY, width, height)` with the scroll of the view in pixels, Y up. With `marginX` and `marginY` after the size, zero or more, an image that repeats goes on over these pixels beside the frame, for a camera that is turned ([`camera.md`](camera.md)); an axis that does not repeat keeps its one image.
- The top-left corner is at `x = offsetX - scrollX * factorX + driftX` and `y = offsetY + scrollY * factorY - driftY`, rounded down. A factor of `0` keeps the layer still, `1` moves it with the world.
- The image is repeated to cover the frame on the axes that repeat, X only by default. `update(seconds)` moves the drift, in pixels per second, kept within one image.
- `setBands(lines, factors)` cuts the image from its top into bands that follow each its own part of the horizontal scroll.
- `render(commands, projection, distance)` takes the scroll from a distance in meters ([`two-and-a-half-d.md`](two-and-a-half-d.md)); the factors and the bands are then ignored.
- `setTint(argb)` multiplies its colors ([`themes.md`](themes.md)) and `setRaster(indexMap, linePalette)` replaces them line by line of the frame, as those of a sprite ([`raster-effects.md`](raster-effects.md)).
- The layer does not own its image, which `getImage()` gives.

### Screen flash

- `new ScreenFlash(textures)`: `flash(rgb, seconds, peak)` goes from an opacity to `0`, `fade(rgb, seconds, from, to)` from one to another, `start(rgb, seconds, from, to, easing)` with a curve of `Easing`. A new effect replaces the running one.
- The opacity is `from + (to - from) * curve(elapsed / duration)`; it stays at `to` at the end, and `isActive()` turns `false`. `clear()` removes it.
- `update(seconds)` takes the unscaled time of the frame, so that a pause does not stop it. `render(commands, width, height, layer)` adds one entry over the frame, none at an opacity of `0`.
- Refused, nothing changed: a duration not finite and positive, an opacity outside `[0, 1]`, `BACK_OUT` and `BOUNCE_OUT`. A closed flash is an `IllegalStateException`.

### Images without a sprite

`Image.draw(commands)` and `SpriteSheet.draw(commands, cell)` add an entry with the default values, which the chained calls of the commands change. Modified pixels: `copyToBuffer()`, then `ImageCache.add(key, discriminator, copy)` makes them a source of their own (`REQ-SPR-001`).

## API

Signatures: [`lionengine-graphics.txt`](../agent-pack/api/lionengine-graphics.txt), [`lionengine-scenery.txt`](../agent-pack/api/lionengine-scenery.txt).

| Type | Module | Role | Example |
|---|---|---|---|
| `Sprite` | `graphics` | an instance of a frame | `SpriteExample`, `SpriteSharingExample` |
| `ColorTransform`, `ColorMatrix` | `graphics` | color transforms and their bake | `ColorTransformExample` |
| `ColorMapping` | `graphics` | team colors | `TeamColorExample` |
| `Argb` | `graphics` | two colors multiplied or mixed, the text of a color | `ValuesExample` |
| `BitmapFont`, `TextStyle` | `graphics` | a line of text | `BitmapFontExample` |
| `ScreenFlash` | `graphics` | flash and fade | `ScreenFlashExample` |
| `ParallaxLayer` | `scenery` | a background that scrolls slower | `ParallaxExample` |

## Lifecycle and threads

- Runtime thread. The setters belong to the update phase; rendering reads and never changes.
- Setters and rendering allocate nothing. A bake allocates its variant.
- `ScreenFlash` owns a texture, released by `close()`.
- `graphics` depends on `core`, `resources` and `render-api`.

## Platforms

The same on every render backend; the tint and the alpha agree with the CPU bake within the tolerance of the backend contract ([`platform-and-rendering.md`](platform-and-rendering.md)).

## Editor impact

None of its own: a sprite is code. The sheets and their templates are files with a tab in the editor ([`sprite-sheet.md`](sprite-sheet.md)); the layers of a background have their file in [`background-file.md`](background-file.md).

## Tests

- `SpriteTest`, `SpriteCacheTest`, `ImageDrawTest` (`graphics`): the commands, the placement about the pivot, the shared images, a reload, no allocation.
- `ArgbTest`: the product, the mix and its roundings, the texts.
- `ColorMappingTest`, `ColorMatrixTest`, `ColorTransformTest`, `ColorBakeTest`, `TemplateVariantTest`: the parts and their order, both ways giving the same pixels.
- `BitmapFontTest`, `TextStyleTest`, `ScreenFlashTest` (`graphics`), `ParallaxLayerTest` (`scenery`).
- `RenderBackendContract`: the tint and the alpha on every backend.
- One test per example in `examples`.
- On an Android device or emulator: `GraphicsTest` of `android/verification`, commands in [`android-compatibility.md`](../android-compatibility.md), "Android verification job".

## Not done

- A template chosen by a layer of mask in place of exact colors.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 90
-->
