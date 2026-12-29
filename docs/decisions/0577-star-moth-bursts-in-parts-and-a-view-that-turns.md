# ADR-0577 — Star Moth bursts in parts, in a view that turns

- Status: ACCEPTED
- Date: 2026-12-29
- Decision makers: owner (request of 2026-12-29: use the new engine systems in the showcase games); agent for everything below, reviewed in the pull request
- Related requirements: `REQ-CAM-012`, `REQ-PART-015`, `REQ-TWEEN-001`, `REQ-DOC-001`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

No showcase game turns its camera. In Star Moth a burst throws one kind of shard, a hit shakes and flashes the screen, and the messages and the score appear at once. The engine has the parts to do better: the rotation of a camera, the effects of several emitters and the tweens.

## Decision

1. **A burst is an effect of three parts**, `burst-small.json` and `burst-big.json`, chosen by the size of what bursts: its shards, a short additive light, then embers a moment later.
2. **The view turns.** A lost shield knocks it by 5 degrees, away from the half of the sky the moth is in, and it comes back in 0.6 s of game time; the last hit turns it slowly by 9 degrees while it moves closer. The nebula and the flight turn, through the viewport of the camera; the display never does, so that it stays readable. The rules and the controls know nothing of the angle.
3. **The corners of a turned view** show what is over and under the frame: the stars repeat, and the nebula, whose top and bottom do not meet, is reflected there.
4. **The display moves with tweens**: a message falls into its place, and the score counts up to its value in 0.35 s. The value of the rules is never late: only its picture is.

## Options considered

### The whole screen turned

Rejected: the shields and the score would turn too, when a player needs them most.

### A larger nebula image, or one that repeats on both axes

Rejected: the image grows for corners that a player sees for a second, and the reflection has no seam.

## Consequences

- Positive consequences: the rotation of a camera has a game that uses it, beside the effects in parts and the tweens.
- Costs / constraints: while the view is turned, the nebula is drawn up to three times.
- Impact on modules and APIs: `showcase` only; no engine API changes.
- Impact on tests and documentation (including Android/DEX compatibility): `GameTest` of Star Moth (the parts of a burst, the angle after a hit and after the last one, the score that counts); the feature pages of the camera, the particles and the tweens name the game.

## Validation

The request is the owner's; the details are reviewed in the pull request.
