# Code conventions

**Status: VALIDATED — conventions every implementation follows; each one can be amended by an ADR.**

How to meet them in code, with the checkstyle, compiler, Javadoc, Sonar, Android and performance gates of the build: [`implementation-guide.md`](implementation-guide.md).

## Naming and units

- Names carry the unit when the type does not (`deltaSeconds`, `speedMetersPerSecond`, `positionX`, `angleDegrees`).
- No `ms`, `px` or unit-less `time`/`speed`/`size` in world-facing APIs.
- Group `com.b3dgs.lionengine`, artifacts `lionengine-XXX` (`XXX` = module name), base package `com.b3dgs.lionengine` (ADR-0012); package tree per module (ADR-0037).
- World: origin `(0, 0)`, Y up, meters, `double`; screen (logical frame): origin top left, Y down, pixels; angles in degrees in public APIs and data files (ADR-0013, ADR-0014).
- Rotation is counter-clockwise positive, `0°` along `+X`; absolute angles in `[0, 360)`, signed differences in `(-180, 180]`; normalization only through explicit helpers, never in setters (ADR-0016).
- Registry ids are `namespace:name` in lower case (`lionengine:movable`); resource keys are normalized logical paths (`sprites/hero.png`) (ADR-0007, ADR-0032).

## API design

- Small public surface: package-private or module-private by default; `public` only for contracts.
- Interfaces for contracts that have several plausible implementations; no interface for a single internal class.
- Document nullability on every public parameter and return value (`@param`, `@return`). Non-null by default; `null` only when the Javadoc says so.
- Validate arguments at the public boundary and fail fast with a documented exception (`@throws`): `IllegalArgumentException` for an invalid argument, `IllegalStateException` for a call in the wrong state. The checks for `null`, a finite value, a positive one, one that is not negative and one in `[0, 1]` are those of `Checks` (`core`), given the name of the argument as a constant ([ADR-0482](decisions/0482-one-public-class-of-argument-checks.md)).
- Prefer immutable value types for results and configurations; mutable state has a documented owner and lifecycle. In hot paths, primitives and preallocated mutable objects replace value objects (ADR-0019).
- Do not expose collections for mutation; return unmodifiable views or copy into a caller-provided buffer, documented.
- Configuration has documented defaults; every default value of the feature pages is a named constant in the code and stated in the Javadoc.
- Listeners are interfaces with primitive arguments where they run in hot paths (ADR-0034).

## Packages, names and callbacks

- Each module lives in its root package of [ADR-0037](decisions/0037-package-tree-per-module-callbacks-and-canonical-names.md); inside a module a subpackage may use its ancestors only, never a sibling or a descendant.
- Use the canonical type names of ADR-0037 for the concepts it lists.
- Several packages over one: code is split into packages by responsibility, each with its `package-info.java`, in an engine module as in a game, an example or a tool. A new class goes to the package of its subject, never to the root package because the others are there; a package that mixes subjects is split in the change that adds to it, not later. A game names its packages after what its code does (for example `scene`, `world`, `view`, `input`, `audio`, `save`); the two packages of a showcase game ([ADR-0456](decisions/0456-showcase-games-in-two-packages-rules-and-application.md)) are split the same way when they grow: the application into one package per subject under `<game>.app`, which use the rules and never one another, wired by the classes of `<game>.app` itself, the only ones left out of the package rule ([ADR-0504](decisions/0504-crimson-fell-the-medieval-duel-showcase-and-the-packages-of-its-application.md)).
- No `java.util.function`, `Optional`, streams or `java.time` in shared public APIs or hot paths: callbacks are small role-named interfaces with one abstract method (`SceneFactory<C>`, `TransitionCondition<C>`, `CloseListener`), absence is `null` plus a `has...` check, documented.
- Interfaces carry no `I` prefix and implementations no `Impl` suffix: an implementation is named by what distinguishes it (`AwtPlatform`, `FileProvider`, `FakeAudioBackend`).
- Listeners are registered with `addXxxListener` and `removeXxxListener` where several observers are legitimate at once, and with a single `setXxxListener` (`null` clears it) where one owner consumes the events; the Javadoc says which (ADR-0155).
- Listeners are `XxxListener` with `onYyy` methods; factories `XxxFactory` with `create`; exceptions `XxxException` extending `RuntimeException`.
- Engine value types are `final` classes or records (records are verified on Android, ADR-0044); no record reflection.

## Errors

- Exceptions are for contract violations and unrecoverable failures; expected absence is expressed in the return type or by a check method (`isAlive`, `has`, `isKnown`).
- Resource errors: missing or inaccessible content raises the unchecked resource exception of `resources` with a `MISSING` or `INACCESSIBLE` reason; invalid format and corruption raise the decoding exception of the consuming module; definition files raise the definition exception of `core` with key, line, column and JSON path (ADR-0007, ADR-0032).
- Never swallow an exception silently; closing a resource must not hide the primary failure. The loop is fail-fast (ADR-0017).

## Resources and lifecycle

- The owner of every closable resource is documented; the owner closes it.
- Closing and releasing are idempotent unless the Javadoc says otherwise.
- A public type that owns a thread, a socket, a device or another resource of the system implements `AutoCloseable`, its `close()` throwing no checked exception; a type that only gives back engine handles keeps a plain `close()`, and `release()` is the word for a reference-counted handle (ADR-0155).
- Caches use explicit reference counting and release, no weak references, no automatic eviction by default; reloading only for context loss and explicit development reload (ADR-0019).
- No finalizers or `Cleaner` (ADR-0019).

## Performance (game engine specifics)

- No allocation in the per-step update and per-frame render paths in steady state: primitives, pooled or preallocated objects and arrays, index loops instead of iterators, no boxing, no string building, guarded logging (ADR-0019). This matters for garbage-collection pauses on Android.
- No `HashMap` iteration or identity hashing where the order is observable (ADR-0030).
- Measure before optimizing; record the measurement method in the test (see `testing.md`, performance level).
- `float` only at the render boundary (ADR-0014).
- One version number for all modules; a package never depends on a descendant package (ADR-0015).
- No reflection, `ServiceLoader`, class scanning or runtime bytecode generation in the engine; data-driven instantiation uses an explicit registry of ids and factories (ADR-0020).
- Randomness in simulation code comes from the world's seeded generator only (ADR-0024, ADR-0031).

## Concurrency

- One runtime thread owns the loop, the update phase, the world, the caches and by default the render phase; the platform runs the loop on the thread it requires (ADR-0018). Every public type documents its thread; the default is "not thread-safe, owned by the runtime thread". A shared module starts no thread on its own, but `audio-api`, whose `LongSoundLoader` decodes the streamed sounds on one while one plays (ADR-0473); a platform, an audio backend or an input adapter starts only the threads its Javadoc documents, named `lionengine-...` (ADR-0155). Platform events reach the runtime thread through the inbox at the start of an iteration. Caches check it: the thread of their first operation owns them, and another thread is refused with `IllegalStateException` (`ThreadConfinement`, ADR-0055).

## Data files

- Definition files are strict standard JSON with `"format"` and `"version"`, lower camel case field names, `"comment"` for documentation, colors as `"#RRGGBB"` or `"#AARRGGBB"`, seconds, degrees and pixels as units (ADR-0028, ADR-0032).
- Asset and data file names are lower case with hyphens (ADR-0023).

## Java language and APIs

- Java 21 in every module, the minimum of the build and of a game, built and tested on JDK 21 and on JDK 25 ([ADR-0393](decisions/0393-java-21-for-the-whole-engine-and-its-desktop-systems.md)), restricted by ADR-0001 to what is verified as Android/DEX-compatible; check each new language feature or API with [`android-compatibility.md`](android-compatibility.md) and record dependencies in [`dependencies.md`](dependencies.md).
- Every module is compiled at Java 21 (`--release 21`): no Java 22 to 25 feature anywhere (unnamed variables `_`, statements before `super(...)`, a `main` without `String[]`, `java.lang.foreign`). Shared code also follows the forbidden and verified lists of [`android-compatibility.md`](android-compatibility.md) (ADR-0044): no qualified enum constant in a pattern `switch` over a sealed interface, no virtual threads, `VarHandle`, `String.lines()`, `String.formatted`, `CharSequence.isEmpty()`, `InputStream.readAllBytes`, `Collectors.teeing`, `HexFormat`, `Cleaner` or sequenced-collection methods; the Android verification job checks these lists whenever the tier plan includes Android (every change of shared code).
- Preview features are forbidden in shared code.
- Platform-specific code stays in the platform modules.

## Logging

- Shared modules log only through the `core` logging facade: levels `ERROR`, `WARNING`, `INFO`, `DEBUG`, guarded by `isEnabled`, constant messages with primitive arguments (ADR-0031). No logging library in shared modules.

## Commits and pull requests

Commit messages and pull request titles follow [Conventional Commits 1.0.0](https://www.conventionalcommits.org/en/v1.0.0/). A pull request is squash-merged, so its title becomes the one commit message of `main`: it follows the same format as a commit.

```
<type>(<scope>)<!>: <description>

[optional body]

[optional footers]
```

- **Type**, lower case, one of:

  | Type | Use |
  |---|---|
  | `feat` | a new capability for a game or for the engine API |
  | `fix` | a defect fix |
  | `docs` | documentation only (requirements, ADRs, feature pages, Javadoc-only changes) |
  | `test` | tests only |
  | `refactor` | a change that neither fixes a defect nor adds a capability |
  | `perf` | a performance improvement |
  | `build` | Maven, dependencies, scripts of the build |
  | `ci` | GitHub workflows and actions |
  | `chore` | anything else that changes no behavior |
  | `revert` | the reversal of an earlier change; the body names the reverted commit |

- **Scope**, optional, lower case: the module without the `lionengine-` prefix (`inventory`, `tilemap`, `core`) or the documentation area (`adr`, `features`). Several modules: omit the scope.
- **Description**: English, imperative mood, lower case first letter, no trailing period, at most 72 characters for the whole first line.
- **Breaking change** (a change to a public contract, ADR-0015): `!` after the type or scope, and a `BREAKING CHANGE: <what changes and how to migrate>` footer. No backward compatibility is kept without an explicit requirement, so the footer states the replacement.
- **Footers** use the git trailer format `Token: value`. Identifiers go in a `Refs:` footer, for example `Refs: REQ-INV-006, ADR-0176`; the attribution lines (`Co-Authored-By`, `Claude-Session`) are footers too. Do not put identifiers in the description unless they fit in the 72 characters.
- A batch that builds a feature is a `feat` (or `docs` when it only specifies): `feat(inventory): add pockets and equipment`.
- One commit, one type: a functional change and a mass reformatting are two commits (AGENTS.md section 6).

Examples:

```
feat(inventory): add pockets and equipment

Refs: REQ-INV-006, REQ-INV-007, REQ-INV-008, ADR-0176
```

```
fix(tilemap)!: reject a negative tile size

BREAKING CHANGE: TileMap.create throws IllegalArgumentException instead of clamping the size to zero.
```

```
docs(adr): record the inventory reference content

Refs: ADR-0173
```
