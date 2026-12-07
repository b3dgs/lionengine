# ADR-0212 — The ZIP archive resource provider of `resources-archive`

- Status: ACCEPTED
- Date: 2026-12-06
- Decision makers: the owner
- Related requirements: `REQ-RES-002`, `REQ-RES-003`, `REQ-RES-005`, `REQ-RES-006`
- Open questions resolved: none (the four points below were asked and answered in the batch session)
- Supersedes / superseded by: none

## Context

[`features/resources.md`](../features/resources.md) (VALIDATED) says that `resources-archive` "reads a ZIP archive through `java.util.zip`" and reserves batch 4 for that provider; ADR-0037 names its package `com.b3dgs.lionengine.resources.archive`. The page leaves open where the archive comes from, who owns it, whether a root folder inside the archive is taken, how a bad archive is reported and what a closed provider does. The batch was reserved for a local agent ([`local-agents.md`](../local-agents.md)); the owner asked a cloud agent to do it on 2026-12-06 (rank 18 of the gap analysis, `REVIEW_REPORT.md`), the local benchmark (`OQ-170`) being still open.

`java.util.zip.ZipFile` reads the central directory of an archive once and inflates an entry on demand, serializes its reads, and closes the streams of its entries when it is closed. Its constructor, `getEntry`, `getInputStream`, `getName` and `close` are Android API 1. `ResourceKey` already forbids a leading `/`, `\`, and `.` and `..` segments.

## Decision

Answers of the owner in the batch session, 2026-12-06 (the recommended option of each point):

1. **Source and ownership.** `ArchiveProvider(File archive, String root)`, a read-only `ResourceProvider` that is also `AutoCloseable`. It opens the archive with `ZipFile` at construction and keeps it open; each `open` returns a new stream that inflates its entry as it is read. The application owns the provider and closes it once no thread reads through it any more. The in-memory archive (bytes of an Android asset or of another provider's key) is not provided.
2. **Root.** A root folder inside the archive, written like a key, the empty string for the root of the archive, validated as in `ClassPathProvider` (ADR-0140): a key `k` reads the entry `root + "/" + k`. A root no entry starts with gives a provider without resources.
3. **Errors at construction.** A `null` archive, or one that is not an existing file: `IllegalArgumentException` (as `FileProvider`). An archive that cannot be read or that `ZipFile` refuses (not a ZIP archive, an empty file, an encrypted entry or another compression method than stored and deflated on the JVM): `UncheckedIOException` carrying the `IOException` or `ZipException`. A `null` or malformed root: `IllegalArgumentException`.
4. **After `close()`.** `has` and `open` throw `IllegalStateException`; the streams still open fail at their next read with an `IOException` (`ZipFile` closes them); a second close has no effect. A close that fails throws `UncheckedIOException`, the provider being closed all the same.

Details chosen by the batch, within the page and the contract of `ResourceProvider`:

5. Entry names are matched exactly (case-sensitive, `/` separated) and read as UTF-8, the default of `ZipFile`. Directory entries, and the folders entry names imply, are not resources: `has` is `false`, `open` is `MISSING`. `ZipFile.getEntry` also finds `name/`, and on Android 8 (API 26) it gives that directory entry the name looked up, so that `isDirectory` is `false` (found by the `android` job of the batch's pull request): the provider also looks `name/` up, and a name that is also a directory entry of the archive is a folder.
6. An entry name that no key can write (`../a`, `/a`, `a\b`) is never reached; the provider extracts nothing to the file system.
7. `open` reports `INACCESSIBLE` when `ZipFile.getInputStream` fails; an entry whose data is damaged fails later, at read, with an `IOException` of its stream, as `ZipFile` reads the local header and inflates lazily.
8. `isWritable()` is `false`; `openWrite` throws `IllegalStateException`, also after the close; `list` and `delete` keep the refusing defaults.
9. Reads are thread-safe through `ZipFile`; the closed flag is `volatile`.
10. Tests: `ArchiveProviderTest` binds the `ResourceProviderContract` suite to an archive rooted at `data`, with directory entries and other entries of the same names outside the root, and tests the root, the names, the refused archives, a damaged entry, the close and the refusals. The device test `ResourcesTest.testArchiveProvider` runs the read part of the contract and the close on API 26.

## Options considered

### Option A — a `File` read with `ZipFile` (retained)

Random access, nothing but the central directory in memory, entries inflated on demand; the price is a file handle held until `close()`, so the provider has an owner and a close. On Android an archive must then be a file (files or cache folder), not an asset.

### Option B — the archive bytes in memory

Works from any stream (an Android asset, a key of another provider) and has nothing to close, but holds the whole archive in memory: unfit for a large data archive on a device. Not provided; a later need can add it beside option A.

### Option C — both

More public API and tests for a need no game has stated yet. Rejected for now.

## Consequences

- Positive consequences: a game can ship and read its data, or a mod, as one ZIP file; the archive provider takes its place in the ordered list of `Resources` like any other.
- Costs / constraints: one public class with a lifecycle; the application closes it.
- Impact on modules and APIs: `resources-archive` (its first public type; the module now builds its Javadoc), no other module changes.
- Impact on tests and documentation (including Android/DEX compatibility): `ZipFile` and `ZipEntry` (API 1) checked on API 26 by the device test `ResourcesTest`; [`android-compatibility.md`](../android-compatibility.md), [`features/resources.md`](../features/resources.md), [`api-index.md`](../api-index.md), [`architecture/interfaces.md`](../architecture/interfaces.md), [`architecture/modules.md`](../architecture/modules.md), [`local-agents.md`](../local-agents.md) and the root `README.md` updated; no dependency added (`java.util.zip` is the JDK).

## Validation

Accepted by the owner on 2026-12-06 (answers to the four questions of the batch session). Implemented by resources batch 4 on 2026-12-06.
