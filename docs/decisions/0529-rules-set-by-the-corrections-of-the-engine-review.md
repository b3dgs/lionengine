# ADR-0529 — Rules set by the corrections of the engine review

- Status: ACCEPTED
- Date: 2026-12-27
- Decision makers: owner (request of 2026-12-27: "Perform a extensive full review of the lionengine v11, ... Check for general inconsistencies, potential bugs, recommended improvements") and agent (each rule, left to the review of the pull request)
- Related requirements: `REQ-SKEL-003`, `REQ-STD-001`, `REQ-IN-006`, `REQ-IN-007`, `REQ-MP-010`, `REQ-MAP-010`, `REQ-DISPLAY-013`, `REQ-RASTER-011`, `REQ-PLATFORM-006`
- Open questions resolved: none
- Supersedes / superseded by: supersedes nothing; completes [ADR-0501](0501-skeleton-figures-bones-slots-and-keyed-animations-in-graphics.md) (the blend), [ADR-0519](0519-one-input-device-shared-by-several-players.md) decision 5 (the rumble), [ADR-0466](0466-what-a-peer-can-make-a-server-do.md) (an invalid snapshot), [ADR-0462](0462-map-loaders-hardened-level-lookups-and-loader.md) decision 8 (the typed properties), [ADR-0525](0525-vertical-synchronization-of-the-display-request.md) (the platforms), [ADR-0511](0511-a-light-on-a-theme-view.md) decision 6 (the table of the lines) and [ADR-0521](0521-what-each-player-of-crimson-fell-plays-with.md) decision 7 (the capture of a key)

## Context

The review of the engine found places where the code let through a value that breaks something further on, or did what no document says. Most corrections bring the code back to its contract. The ones below needed a rule that no document stated.

## Decision

1. **A blend of a skeleton keeps the side it started on.** The turn of a bone is the shortest way to the pose of the new animation when the first step of the blend begins, so that a time set before that step counts and the poses before it do not, then it follows the new animation: when that one turns past the opposite of the pose left, the bone goes on instead of jumping to the other side. The turn is followed when the time changes, not when the pose is read.
2. **`Transformable.setSize` refuses a size that is negative or not finite**, with an `IllegalArgumentException`, and changes nothing. Such a size, sent in a snapshot, made the client leave with `PROTOCOL_ERROR`.
3. **`AdapterDevice.attach` to a state the device did not have stops its rumble**: the device leaves all its states first, as `detach()` does. Attaching it to one of the states that share it keeps the rumble, since that state never left (ADR-0519 decision 5). A `null` state is refused before anything changes.
4. **A snapshot whose tick is above `Integer.MAX_VALUE - 2^20` is invalid.** The client tick runs ahead of the one of the snapshot by the round trip and the target: near the largest `int` the sum overflowed and stopped the update of the client. The `2^20` ticks left are more than the longest round trip of a session at its highest step rate plus the largest target. This limit is a value chosen here.
5. **A number of a map object that is not finite is a `DefinitionException`**, as a text that is not a number: `NaN`, `Infinity`, or a number too large for a `double`.
6. **An editor view has a fixed vertical synchronization, `OFF`**: its canvas is never shown, so nothing synchronizes it.
7. **The lines of a theme are computed again only where they change**: all of them when the light or the step changes, otherwise only the lines whose row changed since they were written.
8. **The activity of a game declares every configuration change it must survive**, since an activity created again starts a new game: `orientation|screenSize|smallestScreenSize|screenLayout|density|fontScale|uiMode|colorMode|keyboard|keyboardHidden|navigation|touchscreen|locale|layoutDirection`. The activities of the showcase, of the examples and of the verification application do, and the showcase is categorized as a game (`android:appCategory="game"`), so that Android 16 keeps the orientation an activity asks for on a large screen.
9. **`ESCAPE` and the back key of Android give up the capture of a key** in the menu of every showcase game. Neither can be bound there.

## Options considered

### The shortest way at each step of a blend

It is what the code did. The two sides are equal at the opposite angle, so the bone jumps there as long as the blend lasts.

### The size checked by the codec of the network only

The object of the server would keep a size no system can use, and the mistake would be seen far from the call that made it.

### The rumble stopped by any `attach`

Simpler, but a player who joins again on a shared keyboard and gamepad would cut the rumble of the other one, against ADR-0519.

### A tick computed with `long`

It moves the overflow to the frames of the inputs, whose ticks are `int`. A server at 60 steps per second needs more than a year to reach the limit.

### The four configuration changes that a rotation needs

A dark mode, a font size, a language or a keyboard that changes still ended the game in progress.

## Consequences

- Positive consequences: no value breaks a game far from where it entered; a game on Android survives a change of the settings of the device.
- Costs / constraints: a game that gave a negative size to a `Transformable` now fails at the call. An activity that declares a change must not wait for its recreation to follow it.
- Impact on modules and APIs: no signature changes. Behavior of `Transformable.setSize` (`traits`) and `AdapterDevice.attach` (`input-api`); `graphics`, `scenery`, `multiplayer`, `tilemap` and `editor` inside their contracts.
- Impact on tests and documentation (including Android/DEX compatibility): `SkeletonPlayerTest`, `TransformableTest`, `InputDeviceContract`, `ClientWorldTest`, `TickAlignmentTest`, `ObjectValuesTest`, `ViewPlatformTest`, `ThemeLightTest`, `MenuInputTest`; the feature pages of these areas and [`android-frontend.md`](../features/android-frontend.md). No API above the minimum level of Android.

## Validation

The test classes above, each new test seen failing before its correction. The manifests have no test of their own. Accepted on the request of the owner of 2026-12-27, the rules reviewed in the pull request.
