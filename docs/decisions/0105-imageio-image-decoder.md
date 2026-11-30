# ADR-0105 — ImageIO image decoder of `graphics-imageio`

- Status: ACCEPTED
- Date: 2026-11-30
- Decision makers: project owner (keep the module and implement its decoder batch; answered on 2026-11-30); agent, under the delegation of the batch for the rest ("record the answers and every detail left to the batch in the batch's new ADR"), reversible by a superseding ADR
- Related requirements: `REQ-SPRITE-009`, `REQ-DOC-001`, `REQ-DOC-002`, `REQ-TECH-006`
- Open questions resolved: none (the module was a declared placeholder since the build skeleton; [ADR-0033](0033-media-defaults-module-names-filters-graphics-data-audio.md) names it, no batch scheduled it)
- Supersedes / superseded by: none; implements the decoder module of [ADR-0026](0026-graphics-pixels-cache-transforms-animation-and-commands.md) and [ADR-0033](0033-media-defaults-module-names-filters-graphics-data-audio.md), with the limits of [ADR-0054](0054-decoded-image-size-limits.md), all unchanged

## Context

`graphics` decodes PNG with its own pure-Java decoder. Every other format (JPEG, GIF, BMP, TIFF) needs a platform decoder, registered by the game for the extensions it loads (`ImageCache.setDecoder`, ADR-0020: nothing is discovered). ADR-0033 names the desktop module `graphics-imageio`; it existed only as an empty module (an empty `package-info`, Javadoc skipped). The `ImageDecoder` contract, its suite `ImageDecoderContract` in the `graphics` test JAR (ADR-0045) and the size limits (ADR-0054) were ready.

## Decision

1. **Type.** One public final class `ImageIoDecoder` in `com.b3dgs.lionengine.graphics.imageio`, implementing `ImageDecoder`, with two constructors: `ImageIoDecoder()` (pixel limit `PngDecoder.DEFAULT_MAX_PIXELS`) and `ImageIoDecoder(int maxPixels)` (positive, otherwise `IllegalArgumentException`). One class serves every format: the game registers the same instance for each extension it wants (`cache.setDecoder("jpg", decoder)`).
2. **Formats.** Every format for which the running JDK has an ImageIO reader (JPEG, GIF, BMP, WBMP, TIFF, PNG on a standard JDK, and reader plug-ins on the class path), recognized from the content of the stream and not from the extension. PNG stays on `PngDecoder` by default (same pixels on every platform); nothing prevents registering `ImageIoDecoder` for `png`.
3. **Pixels.** `BufferedImage.getRGB`: straight-alpha `0xAARRGGBB` in sRGB, alpha 255 for an image without transparency. Lossy formats and color-space conversions are those of the JDK and are not bit-identical across JDK versions, which the Javadoc states; the contract suite therefore runs on a PNG written by ImageIO, exact with alpha.
4. **Several frames.** Only the first image of the stream is decoded (the first frame of an animated GIF, the first page of a TIFF). This differs from `PngDecoder`, which rejects an animated PNG: PNG animation is an extension a still-image decoder cannot ignore silently, while a GIF always starts with a complete first frame.
5. **Limits (ADR-0054).** The width and the height are read from the header with `ImageReader.getWidth(0)` and `getHeight(0)`, and checked against `PngDecoder.MAX_DIMENSION` and the pixel limit before `read(0)` allocates anything; an image above them is an `ImageDecodingException`. The decoded image exists twice for a moment, in the ImageIO image and in the `PixelBuffer`; documented.
6. **Errors.** A stream no reader recognizes (including an empty stream and text) is an `ImageDecodingException`; so is any failure of a reader on the content (truncated, corrupted, unsupported variant: ImageIO readers throw `IOException` subclasses and, for corrupted data, unchecked exceptions, all converted, with the cause kept). A failure of the stream itself is the original `IOException`: ImageIO swallows source failures while it looks for a reader, so the decoder reads through a small private `FilterInputStream` that remembers the first `IOException` of the source and rethrows it, whatever ImageIO reported (ADR-0007). The catch of `RuntimeException` carries a documented checkstyle exception (`IllegalCatch`): reader plug-ins throw arbitrary unchecked exceptions on bad data.
7. **Stream and state.** The stream is never closed. It is read through a `MemoryCacheImageInputStream`, built directly: no temporary file and no `ImageIO.setUseCache` (a global setting). The decoder may read past the end of the image, so the stream position afterwards is undefined (documented). The decoder keeps no state; readers are obtained and disposed per call: thread-safe, as the contract requires.
8. **Module.** `lionengine-graphics-imageio` depends on `graphics` only, compiles at release 25 (desktop only, ADR-0044) and is excluded from Android builds; `maven.javadoc.skip` is removed. It adds no dependency (`java.desktop` of the JDK; `dependencies.md` unchanged).
9. **Example and index.** Example `ImageFormatsExample` in `examples` (a PNG and a BMP loaded through one `ImageCache`, with a lowered pixel limit) with `ImageFormatsExampleTest`, which makes `examples` depend on the module; one row in `api-index.md`.

## Options considered

- Formats:
  - Everything ImageIO reads (chosen): one class, no list to maintain, new formats from plug-ins.
  - A fixed list (JPEG, GIF, BMP) with one class per format (rejected): more types, nothing to gain, the registry already chooses by extension.
- Several frames:
  - First frame (chosen): useful for GIF as a still, same behavior for every multi-image format.
  - Reject animated images, as `PngDecoder` (rejected): would need to scan the whole stream for the number of images, costing a full read before decoding.
- Source failures:
  - A private spy stream (chosen): the only way to tell an I/O failure from "no reader", as the contract and ADR-0007 require.
  - Treat every `IOException` of ImageIO as a decoding error (rejected): a disk failure would be reported as a corrupted image.

## Consequences

- Positive consequences: JPEG, GIF and BMP images load on desktop with the same cache, the same limits and the same error types as PNG.
- Costs / constraints: lossy and color-managed results depend on the JDK; a decoded image briefly uses twice its memory; GIF animation is dropped; the module is desktop only, so an Android game needs `graphics-android` (not yet written) for the same formats.
- Impact on modules and APIs: `graphics-imageio` gains `ImageIoDecoder`; `examples` depends on it. No change to `graphics`.
- Impact on tests and documentation (including Android/DEX compatibility): `ImageIoDecoderContractTest` (the suite of `ImageDecoderContract`), `ImageIoDecoderTest` (BMP, JPEG, GIF opaque and transparent, limit from the header, truncated image, failures of the stream at the start and after the header, invalid limit), `ImageFormatsExampleTest`; `requirements.md`, `traceability.md`, `features/sprite-sheet.md`, `features/README.md`, `api-index.md`, `engine-features.md`, `architecture/modules.md`, `decisions/README.md`. Android/DEX: the module is not part of the Android build (`java.desktop` is absent there, ADR-0044); nothing changes.

## Validation

Owner answer of 2026-11-30 (keep the module and implement it); the rest under the batch delegation. Tests listed above.
