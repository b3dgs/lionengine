# ADR-0471 — Shared helpers adopted by every module, and the header of a definition file declared once

- Status: ACCEPTED
- Date: 2026-12-22
- Decision makers: owner (the review request of 2026-12-22, which leaves each change to this run: a full review of the engine with the refactors worth their cost, breaking changes allowed before the release) and agent (every decision below), reviewed in the pull request
- Related requirements: changed: `REQ-DEPTH-001`; kept: `REQ-DEF-002`, `REQ-DEF-003`, `REQ-RES-005`, `REQ-DET-003`, `REQ-PERF-001`, `REQ-STD-001`, `REQ-MP-006`, `REQ-EDIT-005`, `REQ-EDIT-007`, `REQ-EDIT-012`, `REQ-EDIT-013`
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part [ADR-0463](0463-storages-read-from-the-world-and-tiles-given-whole.md) decisions 20 (`ListenerArrays` package-private in `traits`, with a copy in `ecs` and in `dynamics`) and 25 (`Track` and `Steering` with a sine and a cosine of their own), [ADR-0468](0468-what-follows-an-edit-is-built-from-the-edited-files.md) decision 9 and its option on `JsonValue.of` (`JsonValues` makes the values), [ADR-0461](0461-images-texts-and-scenery-drawn-through-one-shape.md) decision 15, [ADR-0250](0250-two-and-a-half-d-depth-a-shared-projection-depth-layers-and-parallax-by-depth.md) decision 4, [ADR-0251](0251-two-and-a-half-d-batch-1-projection-signatures-and-details.md) decision 5 and [ADR-0271](0271-owner-answers-on-the-assumptions-of-oq-239-oq-241-and-oq-242.md) decision 1 (the camera of a `Projection` taken from a `Camera` in one call), and [ADR-0403](0403-the-workspace-attached-to-a-running-game.md) decisions 2, 3, 5 and 6 (the names of `AttachmentListener`, the reason of a skipped group); completes [ADR-0463](0463-storages-read-from-the-world-and-tiles-given-whole.md) decision 15 (`setPreviousPosition`), [ADR-0464](0464-audio-api-and-mixer-hardening.md) (`MixedBackend`) and [ADR-0469](0469-unsaved-work-protected-in-the-workspace-and-the-agent-server.md) decision 19 (an event of a playtest)

## Context

Each batch of the review of 2026-12-22 added shared helpers and replaced the copies of its own modules only. What was left:

- the header of a definition file was declared in 15 schemas, whose readers told a wrong version as `Above the maximum 2: 3` where `Configuration.checkFormat` says which versions are supported (FOUND-8);
- the reading of a JSON file by its key, the form `namespace:name`, the key read from a member, a sort in place and the listener arrays were each written several times (FOUND-7, FOUND-17, NET-22, GFX-8, OBJ-9);
- `Angles.cos` was the sine of the angle plus 90 degrees, so it did not have the bits its Javadoc promised, and `Track` and `Steering` kept functions of their own;
- `GameAttachment` applied the replay rule by hand (EDIT-7), and `AttachmentListener` was the last listener outside the `onYyy` rule (EDIT-13).

The migration of a game and the Android build then found two defects of the earlier batches (decisions 13 and 14).

## Decision

### Definition files and values

1. **`Schema.header(format, maxVersion)` declares the two members of the header and returns a `FormatHeader`**, whose `read(file)` checks them and gives the version. The 15 formats with a schema use it. Their two messages are now those of `Configuration.checkFormat`: `Unknown format x, expected y` and `Unsupported version 3, supported from 1 to 2`. The members are declared as before, so the exported JSON Schemas do not change. `checkFormat` stays for a format without a schema.
2. **`JsonValue.of(long | double | boolean | String)` in `core`** makes a value from a Java value, located at line 1, column 1 of a source named `value`. A real that is not finite, a `null` text and a text `JsonWriter` refuses are an `IllegalArgumentException`. `JsonValues` of `edit` keeps `same` only.
3. **`ResourceKey.read(configuration, parameter)`** (`resources`) reads the key a member gives: `null` for an optional member that is absent, a `DefinitionException` located at the member for an invalid key. `graphics`, `tilemap` and `level` use it. The two other helpers of GFX-8 are not added: the factories of `dynamics` and `traits` write the names of an enumeration in lower case and `graphics` as they are, so one `Schema.choice` over an enumeration would change a format or serve one module; and `tilemap` resolves `..` in a file name where `graphics` does not.
4. **Every loader reads its JSON file with `Resources.readJson`**: ten more call sites. `Documents` of `edit-live` keeps `readBytes`, because it opens the document from the same bytes.

### Helpers of `core`

5. **`RegistryIds` is the one rule of the ids**: `network`, `multiplayer`, `level`, `render-api` and `FileStorageProvider` call it, and the `RegistryIds` of `multiplayer` is deleted. A rule that adds a limit of length keeps it.
6. **`ListenerArrays` is a public class of `core`**, `add` and `remove`, for a class that calls its listeners at each step or frame. The copies of `ecs`, `traits` and `dynamics` are deleted.
7. **`Angles.sin` and `Angles.cos` both reduce the angle to its quadrant, then to an eighth of a turn**, where they have the bits of `StrictMath`. `cos(45)` goes from `0.7071067811865475` to `0.7071067811865476`; `sin` changes at exactly 135 and 315 degrees only. This makes true of the cosine what [ADR-0461](0461-images-texts-and-scenery-drawn-through-one-shape.md) decision 16 and [ADR-0211](0211-particle-emitters-in-graphics.md) decision 10 say. `Track` and `Steering` use `Angles`, with the bits they had. The rigid bodies still use `Math` (`OQ-292`).
8. **`SnapshotEncoder` sorts with `Sorts`** one `long` per object, its network id above its position. The order of a snapshot does not change.
9. **A registered id is asked with `Registry.has`** in `LevelObjects` and `LevelValues` (`composition`) and in `LevelScope` (`edit-live`).

### Refusals and removals

10. **`Transformable.setPreviousPosition` refuses a value that is not finite** with an `IllegalArgumentException`, as `setPosition` does.
11. **`Projection.setCamera(Camera, double, double)` is removed**: only its tests called it (GFX-22). A game that follows its 2D camera reads `CameraView view = camera.getView()` and calls `projection.setCamera(x, y, z)` with the center of the view, `view.getLeft(alpha) + view.getWidth(alpha) / 2` and `view.getBottom(alpha) + view.getHeight(alpha) / 2`, the shake included, then `projection.setZoom(view.getScale(alpha) / projection.getPixelsPerUnit())`.

### Editor

12. **The window applies a group of the game with `Workspace.replay(file, group)`**, which calls `Journal.replay(document, group)` and tells the listeners of the workspace. The methods of `AttachmentListener` are `onAttached`, `onLinked`, `onSkipped`, `onRefused`, `onState` and `onEnded`. `GameAttachment.SKIPPED` is removed: **the reason a person reads for a skipped group changes**, it is the one of the journal, `the base differs and the group has no test` or `the base differs and a test failed at /drag`. `SessionProtocol.VERSION` is `2`, as [ADR-0468](0468-what-follows-an-edit-is-built-from-the-edited-files.md) decision 15 says: an editor of the other version is refused with `RejectReason.GAME_MISMATCH`.
13. **An event of a playtest is `false` from the first state on.** `PlaytestValues` promised it, but a run that did not write a declared event in its first state was refused. Another probe missing from the first state is still an error.

### Android

14. **`audio-android` exposes `audio-mixer` as an `api` dependency**, since `AndroidAudioBackend` extends `MixedBackend`: an application compiles against it. `StringPattern` no longer calls `isEmpty()` on a `StringBuilder`, which Android has from API 35 only.

## Options considered

- **Keep `Angles.cos` and the two private versions.** Rejected: three computations of one function, of which the public one did not have the bits it promised.
- **Keep `Projection.setCamera(Camera, double, double)` with an example.** Rejected: no engine module, example nor showcase game uses it, and two calls replace it.
- **Keep the messages of the schema for a wrong header.** Rejected: a wrong version is the most common of these errors, and the maximum of a parameter does not say what to do.

## Consequences

- **Positive consequences:** a new format declares its header in one line and tells a wrong file as the others; each rule above has one implementation.
- **Costs / constraints:** a test that compares the message of a wrong format or version changes. A drawing that uses a cosine of `Angles` (the particles, the water) may move in the last bit. A game and an editor built from different revisions no longer attach. A game that followed its 2D camera in depth writes two calls.
- **Impact on modules and APIs:** `core`, `resources`, `camera`, `physics`, `traits`, `ecs`, `dynamics`, `graphics`, `tilemap`, `level`, `input-api`, `inventory`, `inventory-ui`, `render-api`, `network`, `multiplayer`, `composition`, `debug`, `edit`, `edit-live`, `edit-session`, `editor`, `editor-swing`, `audio-android` and the examples. Every module that uses a helper of `core` depended on it already. No file format changes.
- **Impact on tests and documentation (including Android/DEX compatibility):** new: `FormatHeaderTest`, `ListenerArraysTest`, `AnglesTest.testBitsOfTurn`, `JsonValueTest.testOf`, `ResourceKeyTest.testRead`, `SessionProtocolTest.testOtherVersion`, `WorkspaceTest.testReplay`, `PlaytestValuesTest.testEventNotWrittenInFirstState`; the tests of the removed `setCamera` are deleted. The 27 JSON Schemas exported before and after the change (15 formats, 12 traits) are identical. The public members of the review that had no example have one. No JDK API is added.

## Validation

Decided under the review request of the owner of 2026-12-22 and reviewed in its pull request. This record was written after the owner accepted ADR-0457 to ADR-0469 in the session, so his answer does not name it: it is accepted under the same request, as [ADR-0451](0451-logical-frame-size-switched-between-scenes.md) was, and the report of the review lists it among the decisions to check.

To check by the owner: decision 11. ADR-0461 left to him whether that method gets an example or is removed, and it removes a call that his answers of ADR-0250 (point 4) and ADR-0271 (`OQ-239`) had kept; `REQ-DEPTH-001` no longer asks for it.
