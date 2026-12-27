# ADR-0539 — The rain of Grim Hollow on the precipitation of the engine

- Status: ACCEPTED
- Date: 2026-12-27
- Decision makers: owner (request of 2026-12-27: "Do all as recommended, ... and do all opened") and agent (the values that keep the look, left to the review of the pull request)
- Related requirements: `REQ-PART-010`, `REQ-DOC-001`
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part [ADR-0305](0305-showcase-tuning-from-the-owner-review-of-2026-12-09.md) decision 17 (the rain heard by the drops drawn); completes [ADR-0510](0510-a-precipitation-that-fills-a-view.md) and [ADR-0531](0531-the-speed-the-landing-size-and-the-texture-of-the-particles.md) (a precipitation seen from above)

## Context

Grim Hollow placed its 96 drops itself, anew in the frame, while `Precipitation` of `scenery` fills a view with falling particles and Crimson Fell rains with it. The game showed neither the engine nor drops that come from above.

## Decision

1. **The rain is an emitter filled by a `Precipitation`** without ground, since the hollow is seen from above. A meter of this emitter is a pixel of the frame: the weather keeps its size and its density, 96 drops by frame times the strength of the rain, at every zoom of the camera.
2. **The look is kept**: a streak of 1 by 9 pixels, its color, its opacity, its lean of 22 degrees at the full wind and its layer. A drop falls at 685 pixels per second, 11 % slower to 11 % faster, and drifts at 320 pixels per second at the full wind. A shower comes from above and leaves by the bottom.
3. **The sound follows the drops the weather asks for**, not those drawn: the rain is heard from a quarter of them, 24 of 96, at the strength of the rain. The drops in view follow it by a fraction of a second. The rest of ADR-0305 decision 17 stays.
4. **The sequence of the weather of a seed is kept**: the sounds, the wind, the lightnings and the places of the leaves are the same. The drops have a random source of their own, seeded from the hunt by `RandomSource.mix64`; the weather skips the numbers the drops drew from its source.
5. **While the game is paused**, the rain is updated by a step of 0 s, so that the frame stays filled if the camera still eases.

## Options considered

- **The drops in the meters of the world.** Rejected: their size and their density would change with the zoom.
- **The definition in a file of the game.** Not taken: the density and the wind come from the weather at each step, and only four constants are left.

## Consequences

- Positive consequences: the game shows a second use of `Precipitation`, without ground and in pixels.
- Costs / constraints: the splashes stay thrown at random on the ground in view: no drop lands.
- Impact on modules and APIs: none; package-private classes of the showcase.
- Impact on tests and documentation (including Android/DEX compatibility): the tests below; [`../features/particles.md`](../features/particles.md). Editor impact: none.

## Validation

`RainTest` (the density, the wind, the look, the showers, the pause, the seed), `WeatherTest.testSequence` (a hash of ten minutes of weather, recorded before the change), `GameTest.testSky`. Pictures before and after were compared; the motion was not watched live.
