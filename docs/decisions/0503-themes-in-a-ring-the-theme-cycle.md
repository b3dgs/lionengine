# ADR-0503 — Themes in a ring, the theme cycle

- Status: ACCEPTED
- Date: 2026-12-24
- Decision makers: owner (request of 2026-12-24: a new showcase fighting game whose background has no static theme but goes through dawn, day, dusk and night while a fight lasts, as real time but faster, and "add new Engine features as needed (avoid specific in showcase if it worth the effort)"); agent for everything below, the details reviewed in the pull request
- Related requirements: `REQ-RASTER-009` (new), `REQ-RASTER-006`, `REQ-RASTER-003`, `REQ-SPRITE-012`, `REQ-PERF-001`
- Open questions resolved: none
- Supersedes / superseded by: none; completes [ADR-0439](0439-themes-of-a-level-the-theme-file-and-the-fade.md) decision 4 (a fade between two themes) and [ADR-0461](0461-images-texts-and-scenery-drawn-through-one-shape.md) decision 8 (`ThemeView`)

## Context

A `ThemeFade` goes from one theme to another. The hours of a day are four themes that follow each other without end, and chaining fades by hand leaves each game the same work: closing a fade and making the next one during the game, which computes colors and creates a line palette; giving the new line palette to the tile map; choosing between two backgrounds at each change; keeping the clock.

The tint of a theme group is a mask, `ColorTransform.withMask`, which is baked into a copy of an image. A tint that changes at each step of a fade would need a copy per step and per image. Nothing tinted a layer of a background at all.

## Decision

1. **`ThemeCycle` is a third `ThemeView`** of `scenery`, made in code from a list of `ThemeCycle.Phase(theme, hold, fade)`, times in seconds, `hold` at least `0` and `fade` above `0`. Every fade is computed when the cycle is made. The themes stay files; the cycle has none.
2. **Each time gives what the theme or the fade gives.** `ThemeFade` and `ThemeCycle` share the package-private `ThemeBlend`, the colors between two themes, so that both follow one code: the steps, the bands and the color depth of the theme left, the refusals of a pair, the water from the half.
3. **Its own clock.** `getTime()` of a `ThemeView` is the time of the water, so the time in the ring is `getCycleTime()` and `setCycleTime(seconds)`, wrapped into the period. `setSpeed(factor)` multiplies the time of the ring alone: a day of a few minutes does not make the clouds and the waves race.
4. **One line palette for good**, the rows of every fade one after the other: a game gives it to its tile map once. Its size in the texture store is that of a theme, one row of colors per line of the frame.
5. **One background when all name the same file**: that of the first theme, given by `getBackground()`. Otherwise the two of a fade are drawn at the opacities of ADR-0439, and `getBackground()` is `null`.
6. **Where it is**: `getIndex()`, `getNextIndex()`, `getWeight()` rounded to the steps as in a fade, `getPresence(phase)` for one hour alone, `getStart(phase)` to start at an hour.
7. **A tint at each frame.** `ThemeView.getTintColor(group)`, a default method, gives the tint of a group as a color to multiply with, white moved toward the color by the amount. `ParallaxLayer` and `PerspectiveLayer` gain `setTint(argb)` and `getTint()`; the game gives each layer the tint of the group it chooses. The tint is not a value of the background file, so a new definition keeps it.
8. **The step `0` of a fade has the colors of its first theme.** A fade from a theme in 4 bits rounded the source colors of the palette the theme does not change, which ADR-0439 decision 2 keeps as they are; they are now kept, on every step when the second theme does not change them either.

## Options considered

### A ring made in code, or read from a file

A file `lionengine.theme-cycle` would let the editor show a day. It needs a format, a schema and a preview for what is four lines of code over files that already exist. Left out; the constructor would serve it unchanged.

### A cycle over `ThemeFade` objects

Simpler to write, but each fade owns a line palette, so a tile map would need another one at each phase, and neighbours would advance a shared theme twice.

### Scaled seconds given to `update`, without a speed

One method less, but the drift of the backgrounds and the wave of the water would follow the speed of the day.

### Layers tinted by the group of their name

`Theme.render` could tint a layer named `hills` by the group `hills` by itself. It would change the look of existing files where both names meet, and hide a rule in two files. The game writes one line per layer instead.

### A mask at each frame

A mask toward a color, as a fog, needs a second color in every render command and in every backend. A multiplication is what the backends have; it darkens and colors, which is what an hour does.

## Consequences

- Positive consequences: a day, a year of seasons or a storm that comes and goes is one object, without allocation nor resource created while it runs.
- Costs / constraints: the themes of a ring use the same bands, else the bands change at the end of a fade; a multiplied tint never lightens a dark pixel, so the drawings of a tinted layer are made for the brightest hour.
- Impact on modules and APIs: `scenery` only: `ThemeCycle`, `ThemeCycle.Phase`, `ThemeView.getTintColor`, `setTint` and `getTint` of the two layers. No format, no dependency, no change for a caller of the existing types but decision 8.
- Impact on tests and documentation (including Android/DEX compatibility): `ThemeCycleTest`, `ThemeCycleExampleTest`, `ThemesTest.testCycle` for a device; [`features/themes.md`](../features/themes.md). Shared code without a new JDK API: records and `Math.clamp` are already used by the shared modules.

## Validation

Accepted on the request of the owner of 2026-12-24, the details reviewed in the pull request.
