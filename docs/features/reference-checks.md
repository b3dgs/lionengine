# Comparison of a frame with a reference picture

A captured frame compared with a reference picture, within a tolerance per channel and outside a mask, with a picture of the differences: a game remade from an older one checks that a screen looks like the original.

- State: Available
- Modules: `graphics`, `examples`
- Requirements: `REQ-FE-005`, `REQ-EDIT-013` (the rate of a playtest)
- Decision records (the reasons, opened by number): ADR-0054, ADR-0199, ADR-0432, ADR-0433

## What it does

- Compares the pixels of a capture ([`frame-capture.md`](frame-capture.md)), or a `PixelBuffer`, with a reference `PixelBuffer`, read by the caller with `PngDecoder`.
- Ignores what a mask hides (a score, a clock), allows a difference per channel and a share of different pixels.
- Tells how many pixels differ, by how much and where, and draws a picture of the differences.

A game whose loop does not run at 60 steps per second plays its editor scripts at its own rate: the rules are in [`playtest-bots.md`](playtest-bots.md).

## Rules

Pixels are `0xAARRGGBB`, row by row; channels are in `[0, 255]`.

- `new FrameComparison(red, green, blue, alpha, maxShare)`: a tolerance per channel in `[0, 255]` and the largest share of different pixels accepted, in `[0, 1]`. `new FrameComparison()` is exact: all `0`.
- `compare(...)` takes the frame (an array with its width and height, or a `PixelBuffer`), the reference and a mask of the size of the reference, or `null`. A pixel whose mask has alpha `0` is not compared; any other is.
- A compared pixel differs when the absolute difference of one channel exceeds the tolerance of this channel.
- The comparison passes when the share of different pixels among the compared ones is at most the share accepted. With no compared pixel, it passes.
- The result, a `FrameDifference`: passed or not, the reason when it did not pass (empty otherwise), the size of both pictures, the counts of compared, masked and different pixels, the share, the largest difference of each channel among the compared pixels, and the bounding box of the different pixels, empty when none.
- Pictures of different sizes do not pass, without an exception: the reason is `Size <w> x <h> differs from the reference <w> x <h>`, and every count is `0`.
- `difference(...)` draws a new picture of the size of the reference: a different pixel in opaque red (`0xFFFF0000`), a masked one in opaque blue (`0xFF0000FF`), an equal one in grey, at a quarter of the brightness of the reference. The caller writes it with `PngEncoder`.
- Refused with an `IllegalArgumentException`: a `null` frame or reference, a size that is not positive, an array shorter than its size, a mask of another size, a tolerance or a share out of range, and, for `difference` only, a frame of another size.

## API

Module `graphics`; signatures: [`lionengine-graphics.txt`](../agent-pack/api/lionengine-graphics.txt).

| Type | Role | Example |
|---|---|---|
| `FrameComparison` | the tolerances, the comparison and the picture of the differences | `FrameComparisonExample` |
| `FrameDifference` | the result | `FrameComparisonExample` |

## Lifecycle and threads

An immutable object whose calls are pure functions of their inputs, on any thread. The cost is linear in the pixels, and nothing is allocated per pixel; the picture of the differences is a new `PixelBuffer`.

## Platforms

The same on the desktop and on Android. The recording backend draws no pixels, so it has nothing to compare.

## Editor impact

None: the comparison has no data file and no parameter schema.

## Tests

- `FrameComparisonTest` (`graphics`): the same frame, one pixel changed, each channel, the mask, another size, the picture of the differences, the refusals.
- `FrameComparisonExampleTest` (`examples`): a frame with another score, compared with and without its mask.

## Not done

- A platform test that captures a frame of the AWT backend twice and compares it; no device test runs the comparison on Android.
- A perceptual or structural comparison, and the comparison of pictures at different scales or of a region that moved.
- The comparison of the pictures of a playtest script with references.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 520
-->
