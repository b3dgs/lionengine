# ADR-0511 — A light on a theme view, and the rows of a cycle on demand

- Status: ACCEPTED
- Date: 2026-12-24
- Decision makers: owner (requests of 2026-12-24: a showcase fighting game with the hours of the day and a random weather, and "add new Engine features as needed (avoid specific in showcase if it worth the effort)"); agent for everything below, the details reviewed in the pull request
- Related requirements: `REQ-RASTER-011` (new), `REQ-RASTER-009`, `REQ-RASTER-006`, `REQ-RASTER-003`, `REQ-PERF-001`
- Open questions resolved: none
- Supersedes / superseded by: decision 4 of [ADR-0503](0503-themes-in-a-ring-the-theme-cycle.md) (what the line palette of a cycle holds) and the end of its decision 1 (every fade computed when the cycle is made); completes [ADR-0439](0439-themes-of-a-level-the-theme-file-and-the-fade.md) and [ADR-0461](0461-images-texts-and-scenery-drawn-through-one-shape.md) decision 8 (`ThemeView`)

## Context

The weather dims and colors a stage on top of its hours: the grey of clouds, the white of a lightning, the pale light of a snowfall. A tint on every picture costs a multiplication per pixel, about 17 ms a frame on the AWT renderer for a full stage. The stage is already drawn with the colors of a line palette, so the light can be multiplied into these few colors instead; a game could do it only with a texture store of its own put between the themes and the renderer.

A cycle computed the rows of every step of every fade when it was made. For four fades of 40 steps, 36 bands and 139 colors, that is 820,000 colors, half a second on an interpreted JVM, most of which a short game never shows.

## Decision

1. **The light belongs to `ThemeView`**: `setLight(argb)` and `getLight()`, so on a theme, a fade and a cycle alike. A game keeps one field of this type, and its weather does not know which one it holds. A fade and a cycle neither read nor change the light of their themes: one light applies once.
2. **A light is a color.** Its alpha is ignored, `getLight()` is opaque, white is none and the default. White leaves each color exactly as it is.
3. **It multiplies what the view gives to a renderer**, by `Argb.multiply`: the bands of the sky with their opacity kept, every line of the line palette, the lines without row included, and `getTintColor`, whose result for a group that is not listed is the light. The mask of `getTint` is baked into images and stays; the water draws with the colors of its own file and stays; a layer of the background is lit through the line palette or the tint the game gives it, never by itself, as ADR-0503 decision 7 leaves the layers to the game.
4. **The depth of 4 bits holds under a light**: the product is rounded again, in the sky and in the line palette. A tint is never rounded, as before.
5. **It is taken by `render` and by `apply`**, whichever comes first, when it differs from the light shown. A game that writes its line program once needs no other call.
6. **The view writes the table of its line palette.** The `LinePalette` of a view is made over a package-private texture store, `ThemeLines`, between it and the store of the game. The table of a line palette is the one resource its owner rewrites (ADR-0245): after a resolution, or when the colors change, `ThemeLines` writes the colors of the row each line has, then tells the store of the game. `LinePalette.getColor` so gives the colors drawn. Without light, a theme and a fade resolve as before.
7. **A cycle computes the rows of the step it shows**, when `render` or `apply` finds another step, into one array for its life. Its line palette has as many rows as the theme with the most bands, the band `i` on the row `1 + i` at every time, and the raster palette behind it holds the source colors only. The colors of a step are the same, bit for bit.
8. **A fade keeps the rows of every step**, made with it, in its raster palette: `getLinePalette().getPalette()` of a fade gives them and is a contract its tests hold. Only its sky is computed on demand.

## Options considered

### The light on the cycle alone

The game that asked for it has a cycle. A level with one theme, and the change to another one by a fade, have a weather too, and the code is the same.

### A light on the texture store, or on the frame

A public store that lights every line palette would light those that are not of the scene. A light on the frame, `CommandBuffer.lighting`, exists: it multiplies every pixel under a layer, which is the cost to avoid on a CPU.

### The rows of a fade on demand too

The same code would serve it. The rows of its raster palette, which code can read today, would become the source colors. A fade costs one pair of themes, not a ring: left as it is, and possible later.

### Rows that `RasterPalette` lets change

A mutable palette in `graphics` would make `ThemeLines` smaller. `RasterPalette` is immutable, shared between threads and equal by value; index maps are cached by it.

### Every step kept unlit, and multiplied

It gives the light without the rows on demand, and keeps the cost of the creation.

## Consequences

- Positive consequences: a weather dims a whole stage for the price of the colors of its bands, about 5,000 products when the light changes and none otherwise; making the cycle of the context takes 2 ms in place of 500 ms on an interpreted JVM.
- Costs / constraints: a step of a cycle costs its colors when it is reached, about 0.1 ms once compiled and 4 ms interpreted for the cycle of the context; `LinePalette.resolve` on the palette of a cycle returns `true` when a line takes another row, no more at each step; a layer that has both the line palette and the tint of the view is lit twice.
- Impact on modules and APIs: `scenery` only: `ThemeView.setLight` and `getLight`. No format, no dependency.
- Impact on tests and documentation (including Android/DEX compatibility): `ThemeLightTest`, `ThemeCycleExampleTest`, `RasterBackgroundExampleTest`, `ThemesTest.testLight` for a device; [`features/themes.md`](../features/themes.md). No JDK API that the shared modules do not already use.

## Validation

Accepted on the request of the owner of 2026-12-24, the details reviewed in the pull request.
