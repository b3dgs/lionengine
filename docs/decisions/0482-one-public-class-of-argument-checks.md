# ADR-0482 — One public class of argument checks, with one form of message

- Status: ACCEPTED
- Date: 2026-12-23
- Decision makers: owner (answer "Apply all recommended" of 2026-12-22 to the options of `OQ-280` to `OQ-322`: option A of each question below) and agent (the details each batch chose, listed under "Details chosen by the batch" and left to the review of the pull request)
- Related requirements: kept: `REQ-PERF-001`, `REQ-CORE-003`, `REQ-DOC-001`
- Open questions resolved: `OQ-289` (option A)
- Supersedes / superseded by: supersedes in part [ADR-0094](0094-camera-shake.md) decision 8 (the argument checks in `CameraMath`), and the texts of the messages quoted by [ADR-0087](0087-tile-map-viewport-rendering.md) decisions 3 and 7, [ADR-0088](0088-tile-map-loader-contract-and-tiled-json-loader.md) decision 1, [ADR-0091](0091-camera-view-rectangle-view-transform-translation-and-zoom-clamp.md) decision 6, [ADR-0092](0092-camera-follow-and-smoothing.md) decisions 2, 3 and 5, [ADR-0093](0093-camera-zoom-animation.md) decisions 6 and 9, [ADR-0094](0094-camera-shake.md) decision 7 and [ADR-0095](0095-camera-bounds-dead-zone-follow-offset-and-camera-follow.md) decision 7, whose refusals stay as they are

## Context

The null, finite, positive and range checks were written again in many classes of the engine, with three forms of message; in `graphics`, 38 classes called `ImageCache.checkNotNull` (`OQ-289`, finding GFX-10).

## Decision

1. **`Checks` is a public class of `core`** (`com.b3dgs.lionengine`): `notNull`, `finite`, `positive`, `notNegative` and `unit`. Each throws an `IllegalArgumentException` that names the argument, the rule and the value refused.
2. **The messages have one form**: the name of the argument, then `must` and the rule, then the value.
3. **A check that passes allocates nothing**, so it may be called at each step and each frame. The name must be a constant: a name made by a concatenation is made before the check, whether it passes or not.
4. **A private check is replaced only when it does the same**: the same exception for the same values. A check that clamps, converts, takes another range or tells more than the name and the value stays where it is.
5. **It is taken module by module.** Done here: `core`, `graphics`, `camera`, `physics`, `traits`, `dynamics`, `ecs`, `tilemap`, `level`, `pathfinding`, `ui`, `inventory`, `inventory-ui`, `debug`, `input-api`, `audio-api`, `audio-mixer`, `network`, `multiplayer`, `runtime` and `platform-api`. The copies of the other modules are listed under "Validation".

## Details chosen by the batch

- The form, on two examples: `Commands must not be null` where a class said `Commands is null`, and `Zoom duration must be finite and not negative: -0.5` where it said `Zoom duration not zero or positive and finite: -0.5`. ` must not be null` was the most used form for `null`; the numeric checks said `not finite` and `not positive` most often, and take `must` so that the class has one form.
- The rules: `must not be null`, `must be finite`, `must be positive` (an `int`), `must be finite and positive` (a `double`), `must not be negative` (an `int`), `must be finite and not negative` (a `double`), `must be in [0, 1]`.
- Arguments in the order `(value, name)`. The name has a capital first letter and no unit.
- A check of one value returns it, to check it where it is stored. Two checks take a pair under one name and return nothing: `finite(first, second, name)`, `Position must be finite: NaN, 2.0`, and `positive(width, height, name)`, `Frame size must be positive: 320 x 0`.
- `-0.0` is accepted by `notNegative` and `unit`, and returned as it is.
- A check of several arguments with one message became one check per argument: the message now names the one that is missing.
- Names made clearer: `Depth` (`Previous depth`, `Anchor X`, `Anchor Y` in place of `Value`), `X` and `Y` in `LevelEmitter` and `LevelObject`, `Chunk size` and `Chunk count` in `TileMapChunks`.
- Not added: a check of a text that is empty, a pair that may be zero.
- The package-private `Checks` of `dynamics` is removed; its check of a density is in `RigidBody`. The helpers of a module that check more than this (`AudioChecks`, `VoiceChecks`, `LevelChecks`, `RumbleChecks`) stay for the rest.

## Options considered

- **One package-private class per module** (`OQ-289`, B). Not chosen: the same class again in each module.
- **Keep the copies** (C). Not chosen: three forms of message for one mistake.
- **`not finite` and `not positive` as the form of the numbers**, the most used ones. Rejected: two forms in one class.

## Consequences

- **Positive consequences:** one message for one mistake, whatever the module; 1,070 calls in 283 files, in place of 80 private methods and 439 hand-written `throw`s. `ImageCache.checkNotNull` is gone, one of the ties that a split of the scenery out of `graphics` (`OQ-287`) had to cut.
- **Costs / constraints:** one more public type of `core`. A game or a test that compares the text of an engine `IllegalArgumentException` changes it.
- **Impact on modules and APIs:** `Checks` is the only public change.
- **Impact on tests and documentation (including Android/DEX compatibility):** 20 test methods in 10 classes changed the text they expect (51 lines: six classes of `camera`, two of `tilemap`, one of `graphics`, one of `physics`), and nothing else. New: `ChecksTest` (the limits, the value returned, each message, no allocation). `Double.isFinite` was used by shared code before; no JDK API is added.

## Validation

The option is decided by the owner's answer of 2026-12-22; the details above await his review in the pull request, the form of the message first. `mvn verify` passed.

- Left to a later batch of this run, with its own record: the copies of `lionengine-render-*`, `lionengine-editor*`, `lionengine-edit*`, `lionengine-composition`, `lionengine-resources`, the scenery, the examples and the showcase. In `core`, `Parameter`, `ParameterBuilder`, `JsonWriter` and `AsyncRequest` keep theirs, because another batch worked in those files. So do the few simple checks of the platform, input and codec implementations, of `graphics-imageio`, of `test-support` and of the Android modules.
- Owed: a compiled example. `Checks` is a helper for the code of the engine and of a game, and the API index lists it without one.
- Not checked in this batch: the Android build, the platform tests, JDK 25 and Sonar.
