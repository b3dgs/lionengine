# ADR-0432 — The frame comparison of `graphics`

- Status: ACCEPTED
- Date: 2026-12-17
- Decision makers: project owner (2026-12-17: option A of every decision of [`reference-checks.md`](../features/reference-checks.md), answer "Accept all A")
- Related requirements: `REQ-FE-005`, `REQ-FE-004`
- Open questions resolved: none
- Supersedes / superseded by: extends [ADR-0199](0199-frame-capture-and-png-encoder.md); supersedes none

## Context

A game remade from an older one checks that a captured frame ([ADR-0199](0199-frame-capture-and-png-encoder.md)) looks like a reference picture, outside the parts that change (a score, a clock), with a small difference per color channel allowed, and sees where it differs. `graphics` holds `PixelBuffer`, `PngDecoder` and `PngEncoder`; `test-support` cannot hold the comparison since `graphics` already depends on it for its tests.

## Decision

1. **The types** (`graphics`, public, no frontend type): `FrameComparison`, an immutable comparison holding the tolerance of each channel (red, green, blue, alpha, each in `[0, 255]`, `0` by default) and the largest share of different pixels accepted (in `[0, 1]`, `0` by default); and the record `FrameDifference` with the nested records `Size`, `Counts`, `Largest` and `Box` (seven components at most, the limit of Sonar S107).
2. **The inputs**: the frame as the capture gives it (an `int[]` of `0xAARRGGBB` with its width and height) or a `PixelBuffer`; the reference, a `PixelBuffer` the caller reads with `PngDecoder`; an optional mask of the size of the reference (`null` for none): a pixel of alpha `0` is not compared, any other is.
3. **The rule**: a compared pixel differs when the absolute difference of one channel exceeds its tolerance; the comparison passes when the share of different pixels among the compared ones is at most the share accepted, and a comparison with no compared pixel passes. The result gives passed or not with a reason (empty when passed), both sizes, the counts of compared, masked and different pixels, the largest difference of each channel among the compared pixels, and the bounding box of the different pixels (empty when none).
4. **Another size** does not pass: the result has the reason `Size W x H differs from the reference W x H`, all counts `0`, and nothing is compared; no exception, so that a test reports it as any failure.
5. **The picture of the differences** (`difference(...)`, a new `PixelBuffer` of the size of the reference): a different pixel in opaque red (`0xFFFF0000`), a masked pixel in opaque blue (`0xFF0000FF`), an equal pixel as the reference at a quarter of its brightness (its luminance `(299 R + 587 G + 114 B) / 1000` divided by 4), opaque grey. The caller writes it with `PngEncoder`. A frame of another size has no picture of the differences: `difference` throws `IllegalArgumentException` (the page leaves this case open; `compare` already reports it without an exception, and a picture of "everything differs" would hide the real cause).
6. **Errors**: a `null` array or picture, a size not positive, an array shorter than its size, a mask not of the size of the reference, a tolerance or a share out of range (a `NaN` share included): `IllegalArgumentException`, nothing compared.
7. **Cost**: linear in the pixels, nothing allocated per pixel (the comparison reads the arrays of the buffers in the package; the result records and the picture of the differences are allocated once per call).
8. **The example** `FrameComparisonExample` of `examples` (package `examples.render`, headless): a frame drawn twice, one pixel changed, a mask over a score, the picture of the differences written as a PNG.

## Options considered

- **The comparison in `test-support`.** Rejected: `graphics` depends on `test-support` for its tests, so the comparison could not use the picture types; and a game checks frames in its own tests, which use `graphics` anyway.
- **A perceptual or structural comparison.** Out of scope of the page: exact channel differences only.
- **A static method with many parameters.** Rejected: six settings and five inputs; an immutable `FrameComparison` keeps the settings together and the call short.

## Consequences

- **Positive consequences:** a game compares a captured frame with a reference, within a tolerance and outside a mask, and sees where it differs, in a plain unit test.
- **Costs / constraints:** a reference at another scale or a moved region fails; a mask is a picture the game keeps.
- **Impact on modules and APIs:** `graphics`: `FrameComparison`, `FrameDifference`; `examples`: `FrameComparisonExample`. No dependency added.
- **Impact on tests and documentation (including Android/DEX compatibility):** `FrameComparisonTest` (the same frame, one pixel changed, share and tolerance, each channel, the mask, another size, the picture of the differences, each refusal) and `FrameComparisonExampleTest`; plain Java 21 with `int` arrays and records, no API outside the Android level; `graphics` runs its tests in the Android verification job (full build).

## Validation

Batch 1 of [`reference-checks.md`](../features/reference-checks.md).
