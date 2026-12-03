# ADR-0163 — Whole-file reads, the bindings loader and the review dependency answers

- Status: ACCEPTED
- Date: 2026-12-03
- Decision makers: project owner (answer of 2026-12-03: the recommended option of each of `OQ-196`, `OQ-198`, `OQ-200` and `OQ-201`); agent, for the details marked "agent", reviewed in the pull request and reversible by a superseding ADR
- Related requirements: `REQ-RES-001`, `REQ-RES-006`, `REQ-DEF-001`, `REQ-IN-001`, `REQ-FILTER-003`, `REQ-FILTER-008`
- Open questions resolved: `OQ-196`, `OQ-198` (point 1; point 2 stays open with `OQ-190`), `OQ-200`, `OQ-201`
- Supersedes / superseded by: supersedes, in part, [ADR-0096](0096-input-codes-actions-bindings-and-per-step-edges.md) decision 5 ("the caller opens and parses the file, so `input-api` keeps `core` as its only dependency")

## Context

The review of 2026-12-01 ([`REVIEW_REPORT.md`](../../REVIEW_REPORT.md)) left four questions to the owner:

- `OQ-196` (finding C9): a pull request of documentation only starts no build, so an edit of `docs/api-index.md` is merged without `scripts/check-api-index.py`, which needs the compiled classes.
- `OQ-198` (findings A5, A6): `camera` and `resources` declare a compile dependency on `core` that neither their code nor their tests use; `render-api`, `physics` and `pathfinding` use it in tests only; `test-support` declares `runtime` without using it in main code. The JVM arguments of LWJGL are copied in five POMs, and the macOS first-thread profile is missing in `examples`.
- `OQ-200` (findings Q4, Q5): `LibretroText.read` and `GlFilters.read` load a whole file without a size limit, while `SheetLoader` and the Tiled loader stop at the document limit of their reader; the same stream-to-bytes loop exists in four readers, and the image and sound caches each have a copy of the key extension.
- `OQ-201` (Star Moth showcase, ADR-0148): nothing opens a bindings definition file by its key, so a game that ships one writes the stream reading, the size limit and the error mapping itself, on every platform.

On 2026-12-03 the owner took the recommended option of each.

## Decision

1. **API index check of a documentation pull request (`OQ-196`, owner: option A).** Unchanged: a pull request of documentation only still starts no build. Its author runs `python3 -I scripts/check-api-index.py` locally, on classes compiled from the branch, when it edits `docs/api-index.md`, as the engine-batch skill asks.
2. **Unused `core` declarations (`OQ-198` point 1, owner: option A).** The rows of `modules.md` stay the allowed dependencies; the POMs drop the declarations nothing uses, as far as [ADR-0045](0045-test-fixtures-with-their-contracts-and-test-support-kit.md) allows (agent):
   - `camera` and `resources` no longer declare `core` (neither their code nor their tests use it);
   - `render-api`, `physics` and `pathfinding` keep `core` in compile scope: their tests use the `core` test JAR, which ADR-0045 allows only on a module the consumer depends on in main scope;
   - `test-support` keeps `runtime` and the `runtime` test JAR in compile scope: ADR-0045 decision 3 gives them to its users.
   Point 2 (one property, one profile and the native list in the aggregator `pom.xml`) is done in the pull request that runs the platform tests on a Mac (`OQ-190`), as the recommended option says; `OQ-198` stays open for it.
3. **Bounded whole-file read (`OQ-200`, owner: option A).** `Resources.readBytes(ResourceKey key, int limit)` reads the resource from the first provider that has it and closes the stream. A resource of at most `limit` bytes is returned whole; a longer one is cut after `limit + 1` bytes, so the array is longer than the limit and the caller refuses it with the error of its own format (agent: a size is a content error, not a resource error, as `ResourceException` states; reading one byte more is what `SheetLoader` and the Tiled loader did). `MISSING` and `INACCESSIBLE` as `open`; an `IOException` while reading is `INACCESSIBLE`; a negative limit or a `null` key is an `IllegalArgumentException`; thread-safe like `open`.
   - `SheetLoader`, `TiledMapLoader` and `AutoTileRulesLoader` read with the document limit of their JSON reader, which refuses a longer document as before (`ResourcePaths.read` of `tilemap` is removed).
   - Shader and preset files: 1 MiB (1,048,576 bytes). `LibretroText` refuses a longer preset or shader file with a `LibretroException` on line 1 (`File larger than 1048576 bytes`); `GlFilters` refuses a longer shader file of a custom filter with an `IllegalArgumentException` (`Shader larger than 1048576 bytes: <key>`), and nothing is registered. The limit is a constant of each module (agent: no public constant, two readers).
4. **Key extension (`OQ-200`, owner: option A).** `ResourceKey.getExtension()` returns the end of the last segment after its last dot, case kept, empty when the last segment has no dot. `ImageCache`, `ShortSoundCache` and `LongSoundLoader` choose their decoder with it; their own copies are removed. The budget checks of the two caches stay as they are (not in the recommended option).
5. **Bindings loader (`OQ-201`, owner: the proposal of the row).** `BindingsLoader` in `input-api`, built like `SheetLoader` (agent): `new BindingsLoader(resources)` or `new BindingsLoader(resources, reader)`, then `load(key, actions)`, which reads the file with `Resources.readBytes` at the document limit of the reader (16 MiB by default, ADR-0032), parses it and returns `Bindings.read(root, actions)`. Errors: `ResourceException` for a missing or unreadable file, `DefinitionException` with the key, line, column and JSON path for a larger file, invalid JSON and every refusal of `Bindings.read` (`REQ-DEF-001`), `IllegalArgumentException` for a `null` argument. Stateless; any thread. `Bindings.read` stays for a game that parses the file itself. `input-api` gains the dependency on `resources` (agent: `resources` depends on nothing in main code, so the module stays light; in `composition` a game without it could not load its bindings), and `modules.md` adds it to the row.

## Options considered

- `OQ-196`: A (chosen) leave it; B take `docs/api-index.md` out of the paths that start no build (a full build with the Android job for each edit of the index); C a light job restoring the classes of the last build from a cache.
- `OQ-198` point 1: A (chosen) the rows as allowed dependencies, the POMs cleaned; B keep the declarations as intent. Moving the `core` dependency of `render-api`, `physics` and `pathfinding` to test scope was set aside: ADR-0045 refuses their `core` test JAR then.
- `OQ-200`: A (chosen) one bounded read in `resources` and the key extension, used by every reader; B a limit in the two shader readers only, the copies kept. For the oversize result, throwing a `ResourceException` was set aside: invalid content is the error of the consuming format.
- `OQ-201`: the loader in `input-api` (chosen), in `composition`, or nothing (the game reads the file itself, the state before).

## Consequences

- Positive consequences: no reader of the engine loads a whole file without a limit; one read loop and one extension rule instead of four and three copies; a game loads its bindings by key on every platform, with the same errors as a sheet.
- Costs / constraints: two public methods in `resources` and one public class in `input-api`; `input-api` now depends on `resources`; a shader or preset file above 1 MiB is refused.
- Impact on modules and APIs: `resources` (`Resources.readBytes`, `ResourceKey.getExtension`), `input-api` (`BindingsLoader`, dependency on `resources`), `graphics`, `audio-api`, `tilemap`, `render-opengl`, `render-libretro` (private changes and the documented limits), `render-api` (the Javadoc of `RenderBackend.register`), `camera` and `resources` POMs; `examples` (`InputExample` loads its bindings with the loader).
- Impact on tests and documentation (including Android/DEX compatibility): `ResourcesTest` and `ResourceKeyTest` extended, `BindingsLoaderTest`, `LibretroTextTest.testSize`, `GlPassFilterTest.testShaderSize`, `InputExampleTest.testLoadFromResources`; the read tests of `ResourcePathsTest` moved to `ResourcesTest`. The new code uses `ByteArrayOutputStream` and `InputStream.read(byte[], int, int)` (API 1), nothing new for Android; `modules.md`, `interfaces.md`, `api-index.md`, `features/input.md`, `features/resources.md`, `open-questions.md`.

## Validation

Owner answer of 2026-12-03 (the recommended options); `mvn -B verify` and the structural checks of the pull request.
