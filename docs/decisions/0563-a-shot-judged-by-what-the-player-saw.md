# ADR-0563 — A shot judged by what the player saw

- Status: ACCEPTED
- Date: 2026-12-28
- Decision makers: owner (the point to add, 2026-12-28) and agent (its shape, left to the review of the pull request)
- Related requirements: added: `REQ-MP-018`, `REQ-MP-019`; kept: `REQ-MP-008`, `REQ-MP-009`, `REQ-MP-015`
- Open questions resolved: none
- Supersedes / superseded by: completes [ADR-0038](0038-network-model-server-authority-snapshots-prediction.md), which left the lag compensation out, [ADR-0118](0118-multiplayer-input-frames-server-buffer-and-commands.md) (the layout of an input message) and [ADR-0123](0123-multiplayer-interpolation-of-proxies.md)

## Context

A client shows the other objects about 0.1 s behind the newest snapshot, and its press reaches the server after half a round trip more. A player with a round trip of 120 ms shoots at a target that the server has a third of a second further: at 6 m/s, two meters away. The player must aim ahead of what it sees.

## Decision

1. **The client tells what it saw.** Each input frame carries its view delay, its tick less the presentation tick at its sampling, on 16 bits in 1/128 of a tick. The interpolation, its delay chosen by the game, the holds and the jumps are in it: the server guesses nothing.
2. **The server reads the past, the world does not go back.** `PlayerViewReader<T>`, created by `ServerWorld.createViewReader(trait)`, gives the value a replicated trait had for a player, into an instance of the game. It decodes the captures kept for the differences of the snapshots (ADR-0115) and interpolates with the codec, as the client did: no other history is kept, and a game that uses no reader pays two bytes per frame.
3. **`false` says "take the present"**: an object the player predicts, which it saw in the present, an object that is not replicated, a view unknown.
4. **A late press keeps its own view**: the tick that takes the edges of late frames uses the view of the newest of them.
5. **The view is bounded by the server**: `setMaxRewind`, 0.5 s by default, `[0, 1]`, `0` for no compensation. The delay comes from the client, which may lie; it gains at most this rewind, the one of a slow connection.

## Options considered

### Put the whole world back, run the shot, put it forward

A ray cast of the game would run unchanged. Every storage, grid and tree would be written twice per shot and per player, the listeners would see it, and an exception in between would leave a world in the past.

### The server computes the view from the round trip

No byte sent. It would guess the interpolation delay, the holds under jitter and the updates of zero or two ticks; a few ticks of error are the width of a target.

### A history of positions apart from the snapshots

One entry per tick instead of one per snapshot. The client never saw the ticks between two snapshots, but an interpolation: the finer history would be less true to the screen.

## Consequences

- Positive consequences: a player hits what it aims at, whatever its connection up to the limit.
- Costs / constraints: a target may be hit just after it took cover, up to the longest rewind. The candidates of a shot are chosen by the game, with a margin on its grid of the present. A snapshot the client lost makes a small difference. The layout of the input message changes: both sides are built from the same engine.
- Impact on modules and APIs: `multiplayer` (`PlayerViewReader`, `ServerWorld.createViewReader`, `getViewTick`, `setMaxRewind`, `getMaxRewind`).
- Impact on tests and documentation (including Android/DEX compatibility): [`features/multiplayer.md`](../features/multiplayer.md), "Lag compensation".

## Validation

`LagCompensationTest` (the value read equals the one the client showed, at each interpolation delay; losses; the longest rewind; no allocation), `PlayerInputTest.testView`, `InputCodecTest`, `ShootingExampleTest`.
