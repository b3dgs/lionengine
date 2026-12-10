# ADR-0316 — Neon Rally: a trail behind the ball and sparks on contacts

- Status: ACCEPTED
- Date: 2026-12-10
- Decision makers: project owner (the explicit request of the review of 2026-12-10, third round: a subtle trail behind the moving ball, and particles on a paddle hit and on a wall bounce); the values the request left open were chosen by the batch and are listed under "Assumptions"
- Related requirements: `REQ-DOC-001`, `REQ-PART-001` to `REQ-PART-004`
- Open questions resolved: none; raised: none
- Supersedes / superseded by: supersedes nothing; it adds to [ADR-0104](0104-showcase-module-and-neon-rally.md) and [ADR-0185](0185-neon-rally-option-pages-paddle-smoothness-and-animated-background.md), whose bodies are not modified

## Context

The ball of Neon Rally is one glowing sprite, and a return or a bounce is told by a sound and, for a point, a flash. The owner asked for a light trail behind the moving ball and for a small burst of sparks where it meets a paddle or a wall, both subtle enough not to hide the ball. The engine already has an emitter of particles that the other showcase games use (`ParticleEmitter`, ADR-0211).

## Decision

1. **Trail.** The ball leaves faint copies of its glow along its last positions. The positions of the last 10 update steps are kept in a ring (`Trail`); the number of copies drawn grows with the speed, from none for a ball at rest to 9 at the highest speed (`Tuning.MAX_SPEED`), the newest copy at an opacity of 0.3 and each older one fainter, down to nearly nothing. The trail is cleared while the ball waits for a serve and at the end of a match. It is recorded by the update steps, so a pause freezes it.
2. **Sparks.** A paddle return throws 8 sparks at the face of the paddle where the ball met it, and a bounce on a side wall or on the wall of the solo mode throws 5 where it touched the wall. The sparks are additive squares of 2 to 3 pixels that fade in 0.2 to 0.45 s, thrown in every direction. They are cyan for a return of player 1, magenta for a return of player 2 and lavender for a wall, the colors of the paddles and of the solo wall. They are drawn by `ParticleEmitter`, one emitter by color built from `particles/spark-*.json`, each a fixed pool of 64 particles drawn from a random source of its own, advanced by the update steps (a pause freezes them), cleared at the start of a match. A burst is placed with the court-to-frame conversion of the current view, so it follows the horizontal and the vertical view and the shake.
3. **Contact points.** `Match` records the point of the last return (on the face of the paddle, at the height of the ball at the crossing) and of the last wall bounce (on the side wall, or on the face of the solo wall); the scene reads them with the events of the step. No allocation happens per frame once the game runs.

## Assumptions

- A side wall has no color of its own in the game, so a bounce on it is lavender, the color of the solo wall.
- The counts, sizes, durations, the 10 positions and the opacity of 0.3 are the batch's choice; the game was not looked at in a window by this batch.

## Options considered

- Tinting the sparks with one emitter (rejected: a particle takes its color from its definition; three small emitters cost three pools of 64 particles).
- Drawing the trail with particles (rejected: its length follows the speed and its positions are those of the steps, which a ring of positions gives directly and testably).

## Consequences

- Positive consequences: returns and bounces are seen as well as heard, and a fast ball is easier to follow.
- Costs / constraints: up to 9 more sprites and a few dozen particles per frame in a busy rally.
- Impact on modules and APIs: `lionengine-showcase`, package `rally` only (`Trail` and `Sparks` new, `Match` and `Court` extended, package-private); no public API; no engine module changes.
- Impact on tests and documentation (including Android/DEX compatibility): `TrailTest` (positions, ring, length by speed, opacity), `SparksTest` (a burst on a return and on a bounce, none otherwise, fading, reset), `docs/engine-features.md`; the particle emitter is already used on Android by the other games.

## Validation

Owner request of the review of 2026-12-10. The tests above run headless; no probe produces an image of the game, so the look was not checked in a window.
