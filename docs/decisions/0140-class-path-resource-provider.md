# ADR-0140 — A class-path resource provider in `resources`

- Status: ACCEPTED
- Date: 2026-12-01
- Decision makers: the owner
- Related requirements: `REQ-RES-005`, `REQ-RES-006`; new `REQ-RES-NNN` to add when accepted (ids assigned then)
- Open questions resolved: `OQ-181`, desktop part (the Android part is settled by ADR-0116)
- Supersedes / superseded by: none

## Context

No provider reads files packaged with the classes. The showcase games register each packaged file in a `StreamProvider` with `Class.getResourceAsStream` (`PackagedResources`, used by Neon Rally, Pearl Puff and Fox Hop), and `DesertRunDesktop` lists its files by hand the same way. A game that adds an asset must also add it to a list, and a forgotten file fails only when it is first read. `FileProvider` covers the file system, `AssetProvider` the Android assets (ADR-0116); the packaged-in-the-JAR case on the desktop has nothing.

ADR-0037 keeps the application-stream provider in `resources`. `ResourceKey` already forbids `.` and `..` segments and a leading `/` (`REQ-RES-005`), so a key cannot climb out of a root. The repository has no `module-info.java`.

## Decision

1. A read-only `ResourceProvider` named `ClassPathProvider` is added to `resources` (package `com.b3dgs.lionengine.resources`), next to `StreamProvider`. It is built with a `ClassLoader` (never null) and a root path inside the class path (a folder name such as `assets`, without leading or trailing `/`, validated like a key; the empty string means the class-path root). A key is looked up as `root + "/" + key.path()`.
2. `has(key)` asks the class loader for the resource URL and opens no stream; `open(key)` returns a new stream, owned and closed by the caller. A missing resource is a `ResourceException` with reason `MISSING`, a failing read `INACCESSIBLE` (the contract of `ResourceProvider`). `isWritable()` is `false`; `openWrite` throws `IllegalStateException`.
3. Thread safety: the provider holds only final fields, so reading is thread-safe as the interface requires.
4. Nothing lists files: a game that packages `assets/sprites/hero.png` registers one provider rooted at `assets` and uses the key `sprites/hero.png`. Directory listing is not part of the contract (`ResourceProvider` has none).
5. On Android the class is JDK only (`ClassLoader.getResource` and `getResourceAsStream`, API 1) and passes the DEX job, but the supported Android path stays `AssetProvider` (ADR-0116): files packaged as assets are not class-path resources.
6. The showcase `PackagedResources` and the file list of `DesertRunDesktop` are then removed in the same batch and their games use the provider (examples must compile, REQ-DOC-001).
7. Signatures are proposed in the implementing batch. Tests: a unit test over a test-resources folder and a JAR written by the test (present, missing, key with several segments, root with nested folder, closed streams), and the `ResourceProvider` contract suite from the test JAR of `resources`.

## Options considered

### Option A — a class in `resources` (recommended)

Dependency-free, JDK only, no new module and no new artifact; it sits beside the other application-level provider (ADR-0037). Drawback: `resources` gains a second concrete provider although the `resources-*` modules hold the others.

### Option B — a class in `resources-file`

Rejected: that module is the file-system provider; a class-path provider would stretch its name and its purpose, and it is a separate artifact a packaged game would then have to depend on for nothing but the JDK.

### Option C — a new module `resources-classpath`

Rejected: a module for one small class does not meet the splitting principles of `architecture/modules.md` (no second implementation, no platform boundary).

### Option D — keep per-file registration in the games

Rejected: it is the problem of the question.

## Consequences

- Positive consequences: no file list in a packaged desktop game; one provider for the showcase and the examples.
- Costs / constraints: one public class; the lookup depends on the class loader given by the game, which is the game's to choose (a custom loader in a plugin setting is supported).
- Impact on modules and APIs: `resources` (one class and its tests), `showcase` and `examples` (list removed), `architecture/modules.md` row of `resources-*` (the sentence on the application-stream provider), `api-index.md`.
- Impact on tests and documentation (including Android/DEX compatibility): API 1 only; `features/resources.md`, `engine-features.md`, `dependencies.md` unchanged (no dependency).

## Validation

Accepted by the owner on 2026-12-01 (answer "ADR-0139 to ADR-0142 ACCEPTED"). Implementation: one batch per ADR, signatures proposed in the batch and reviewed in its pull request.
