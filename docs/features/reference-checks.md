# Feature: checks against a reference: frame comparison and playtests at the game's rate

**Status: VALIDATED** (written on 2026-12-17 from the needs of a game remade from an older one: compare a captured frame with a reference picture, within a tolerance and outside a mask, with a picture of the differences; and run the playtest scripts of the editor at the rate of the game's own loop, which is 50 steps per second for that game while the playtest runs at 60). It extends [`frame-capture.md`](frame-capture.md) ([ADR-0199](../decisions/0199-frame-capture-and-png-encoder.md)) and [`playtest-bots.md`](playtest-bots.md) ([ADR-0420](../decisions/0420-the-playtest-scripts-and-report-of-the-editor.md)); the choices are decided in "Decisions of the owner" (validated by the owner on 2026-12-17, answer "Accept all A": option A of every decision).

- Owner: project owner
- Roadmap phase: 6 (the first games; [`../roadmap.md`](../roadmap.md))
- Affected modules: `graphics` (the comparison), `editor` (the rate of a playtest), `examples`; not `test-support`: `graphics` already depends on it for its tests, so the comparison cannot live there with the picture types, and the tests of every module that has `graphics` use it from `graphics`
- Requirements: `REQ-FE-005` (new, the comparison); amended: `REQ-EDIT-013` (the fixed step of a playtest is the game's); kept: `REQ-FE-004`, `REQ-DET-001`
- Applicable ADRs: [ADR-0199](../decisions/0199-frame-capture-and-png-encoder.md) (the capture, its layout, the PNG encoder), [ADR-0054](../decisions/0054-decoded-image-size-limits.md) (the size limits of a picture), [ADR-0420](../decisions/0420-the-playtest-scripts-and-report-of-the-editor.md) and [ADR-0337](../decisions/0337-agent-surface-of-the-editor.md) decision 3 (the playtest), [ADR-0017](../decisions/0017-fixed-step-game-loop.md) (the fixed step, its rate a setting of the loop), [ADR-0024](../decisions/0024-determinism-performance-budgets-and-desktop-support.md) decision 1 (the same report for the same script, build and JVM)
- Open questions involved: none
- Editor impact: the playtest hook of a game declares its update rate; the schema of `lionengine.playtest` keeps its members, the limit of `steps` and the descriptions follow the rate; the report gains the rate

## Objective

A game remade from an older one checks that a screen looks like the original: it captures a frame ([`frame-capture.md`](frame-capture.md)) and compares it with a reference picture, ignoring the parts a mask hides (a score, a clock), allowing a small difference per color channel, and failing when more than a share of the pixels differ; a picture of the differences tells where. And its playtest scripts run at its own update rate: a game whose loop runs 50 steps per second plays a script of 50 steps per second, not 60.

## Out of scope

A perceptual or structural comparison (exact channel differences only); a comparison of two frames at different scales or of a region moved by some pixels; the comparison of the frames of a playtest script with references (a later batch may add it to `frames`); a capture on the recording backend (it draws no pixels, ADR-0199 point 4); a playtest whose rate changes during the run.

## Expected behavior

### Frame comparison (`REQ-FE-005`, `graphics`)

- **Inputs.** The actual pixels (an `int[]` of `0xAARRGGBB` with its width and height, as the capture gives them, or a `PixelBuffer`), the reference (a `PixelBuffer`, read by the caller with `PngDecoder`), an optional mask (a `PixelBuffer` of the same size: a pixel of alpha `0` is not compared, any other is), a tolerance per channel (red, green, blue, alpha, each in `[0, 255]`, default `0`) and the largest share of different pixels accepted (in `[0, 1]`, default `0`).
- **Rule.** A compared pixel differs when the absolute difference of one channel exceeds its tolerance. The comparison passes when the share of different pixels among the compared ones is at most the share accepted (no compared pixel: passed).
- **Result** (a starting point: a record `FrameDifference`): passed or not; the size of each picture and whether they agree; the counts of compared, masked and different pixels and the share; the largest difference per channel; the bounding box of the different pixels (empty when none).
- **Another size.** Pictures of different sizes do not pass, with the reason in the result (no exception: a test reports it as any failure); nothing else is compared.
- **The picture of the differences**, asked apart, the size of the reference: a different pixel in opaque red (`0xFFFF0000`), a masked pixel in opaque blue (`0xFF0000FF`), an equal pixel as the reference at a quarter of its brightness, grey, so the shapes stay visible; written by `PngEncoder` where the caller wants.
- **Errors.** A `null` array or picture, an array shorter than its size, a mask of another size, a tolerance or a share out of range: `IllegalArgumentException`, nothing compared.
- **Cost.** Linear in the pixels; nothing allocated by the comparison itself (the picture of the differences is a new `PixelBuffer` when asked).

### Playtests at the game's rate (`REQ-EDIT-013`, `editor`)

- **The rate.** The playtest hook declares its update rate (a starting point: a default method `PlaytestGame.getUpdateRate()` returning `LoopConfig.DEFAULT_UPDATE_RATE`, 60), in the range of `LoopConfig` ([ADR-0017](../decisions/0017-fixed-step-game-loop.md)); a rate out of range refuses the run (exit code `2`). A step of a script is one step of the game at that rate; the editor still never reads the wall clock.
- **Limits and texts.** The most steps of a script are one hour at the rate (`3600 * rate`: 180,000 at 50); the descriptions of the schema and of the command speak of a step of the game, not of 1/60 s.
- **The report** gains the rate (`rate`, steps per second); the rest is unchanged, and the same script, build of the game and JVM give the same report byte for byte at any rate (ADR-0024 decision 1).
- **Unchanged** for a hook that declares nothing: 60 steps per second, the same reports as today (the scripts of Fox Hop and of `PlaytestExample`).

## Envisaged APIs / contracts

Starting points: in `graphics`, `FrameComparison` (`compare(...)`, `difference(...)`) and the record `FrameDifference`; in `editor`, `PlaytestGame.getUpdateRate()`. No frontend type.

## Batches (order)

1. **Frame comparison and the playtest rate** (`REQ-FE-005`, `REQ-EDIT-013` amended). Depends on nothing. Files to read: this page; `graphics` `PixelBuffer`, `PngDecoder`, `PngEncoder` and their tests; `editor` `PlaytestGame`, `PlaytestRun`, `PlaytestSchema`, `PlaytestReport`, the run of the command and `PlaytestCommandTest`; `runtime` `LoopConfig`; the example `PlaytestExample`. Acceptance: the tests below; the example `FrameComparisonExample` (a frame drawn twice, one pixel changed, a mask over a score, the picture of the differences written); `PlaytestExample` with a second game at 50 steps per second. Build tier: full (the Android run of `graphics`). Model: Sonnet, effort medium.

## Lifecycle and concurrency

The comparison is a pure function of its inputs, on any thread. The playtest runs as today, one run at a time on the thread of the command.

## Units and Android/DEX compatibility

Pixels, channel values in `[0, 255]`, steps per second. No new Java API; `graphics` runs its tests on Android in the verification job (the full build).

## Dependencies

`graphics` (no new dependency), `editor` (on `runtime` for `LoopConfig`, already through its engine modules).

## Tests

- Unit tests: the same frame passes; one pixel changed fails at share `0` and passes at a share that allows it, and passes within a tolerance of its difference; the pixel under a mask ignored; another size fails with its reason; the largest differences and the bounding box; the picture of the differences (the red, blue and grey pixels); each refusal.
- Integration tests: a frame of the AWT backend captured twice compared equal (the platform tests, `-Pplatform-tests`); a playtest of a hook at 50 steps per second run twice with the same report, its `rate` 50 and its limit 180,000; a hook declaring nothing gives the reports of today.

## Decisions of the owner

None was asked: the module of the comparison follows from the dependencies of `test-support`, and the rate from the hook is the only source that knows the loop of the game. Both were validated with the page by the owner on 2026-12-17 ("Accept all A").

## State

Validated on 2026-12-17 (owner answer "Accept all A"). Batch 1 done on 2026-12-17: `FrameComparison` and `FrameDifference` in `graphics` ([ADR-0432](../decisions/0432-the-frame-comparison-of-graphics.md)), `PlaytestGame.getUpdateRate()` and the member `rate` of the report ([ADR-0433](../decisions/0433-the-playtest-runs-at-the-update-rate-of-the-game.md)), the examples `FrameComparisonExample` and `PlaytestExample.runAt50`. Not done: the platform test that captures a frame of the AWT backend twice and compares it (`-Pplatform-tests`).

## Acceptance criteria

- [x] Requirements covered (`REQ-FE-005`, `REQ-EDIT-013` amended).
- [x] API reviewed in the pull request.
- [x] Automated tests added and passing.
- [x] Complete Javadoc.
- [x] Headless example `FrameComparisonExample`, its rows in the sources of the API index and of the traceability matrix, the `batch-status` block of this page and the "Frame capture" and "Editor" areas of `docs/engine-features.md` updated, then `python3 -I scripts/generate-docs.py` run (ADR-0218).
- [x] No forbidden coupling.
- [x] Android/DEX compatibility verified: `graphics` built by the Android verification job (job `android` of the full build of pull request #1412, 2026-12-22), no new Java API; no device test runs the comparison.

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 520
phase: 6
modules: `graphics`, `editor`, `examples`
requirements: REQ-FE-005, REQ-EDIT-013 (amended)
batches: 1
done: 1
remaining: none
-->
