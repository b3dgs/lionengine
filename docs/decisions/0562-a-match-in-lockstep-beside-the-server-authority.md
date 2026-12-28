# ADR-0562 — A match in lockstep beside the server authority

- Status: ACCEPTED
- Date: 2026-12-28
- Decision makers: owner (lockstep, not rollback, 2026-12-28) and agent (its shape, left to the review of the pull request)
- Related requirements: added: `REQ-MP-016`, `REQ-MP-017`; changed: `REQ-DET-002`
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part [ADR-0038](0038-network-model-server-authority-snapshots-prediction.md) (its rejection of lockstep as a mode, "No lockstep"); its model stays the default one

## Context

ADR-0038 took the server authority and rejected the deterministic lockstep as the model, for it needs the same bits on every machine, waits for the slowest player and may diverge in silence. It left it possible as a mode. A strategy game with a thousand units that all move pays for each of them in the snapshots; a fighting game between two like machines needs neither proxies nor interpolation.

## Decision

1. **Lockstep is a mode, in the package `multiplayer.lockstep`**, over the sessions of `network` and without `ServerWorld` nor `ClientWorld`. A game takes one or the other. The server authority stays the default and the recommendation.
2. **No rollback.** The owner chose lockstep over rollback, which needs to save and restore the whole world several times per step.
3. **A server gathers, no one simulates for the others.** `LockstepServer` closes a step once it has every input and sends it to all; a player who leaves is out at a step the server chooses, the same everywhere. No peer-to-peer: one address to reach, one order of the commands.
4. **A fixed input delay**, 4 steps by default, 32 at most, on every machine, that of the player included. It hides a round trip of 66 ms at 60 steps per second.
5. **The steps go unreliably with their repetition** until acknowledged, as the input frames of ADR-0118: a loss is covered by the next message instead of a retransmission.
6. **A divergence is never silent.** The worlds give their `StateHash` when the game wants, the server compares, every machine is told the first step that differs. A match is recorded as any run (ADR-0560) to find why.
7. **Commands are bytes of the game**, 510 at most, in one order for all, for the orders that are not actions.
8. `REQ-DET-002` keeps that the same bits are not promised between the JVM and Android; it states that this mode relies on them, and that its hashes tell when they are not there.

## Options considered

### Rollback

It answers a key at once and hides the round trip better. The world would be saved at each step and run again up to the round trip in one update: every trait of a game needs a copy, and every system must bear to be run again. The prediction of ADR-0128 gives the same answer for the objects of a player at a lower price.

### Peer-to-peer

One hop less for two players. Each machine must reach every other, and they must agree on who left and when without a referee.

### An input delay that follows the connection

Fewer waits on a bad network. The time between a key and its effect would change during the match, which players feel more than a constant one.

## Consequences

- Positive consequences: the traffic of a match depends on its players, not on its units.
- Costs / constraints: a deterministic world, no join during a match, everyone waits for the slowest, and each machine knows the whole world, what the player should not see included.
- Impact on modules and APIs: `multiplayer` (a sub-package), `InputFrame` (public `mergeEdges`, `release`, `write` and `read`).
- Impact on tests and documentation (including Android/DEX compatibility): [`features/lockstep.md`](../features/lockstep.md), [`architecture/contracts.md`](../architecture/contracts.md).

## Validation

The owner chose the lockstep option on 2026-12-28. `LockstepTest`, `LockstepMessagesTest`, `InputFrameTest`, `LockstepExampleTest`.
