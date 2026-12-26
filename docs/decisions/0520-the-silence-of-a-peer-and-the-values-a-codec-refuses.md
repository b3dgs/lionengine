# ADR-0520 — The silence of a peer and the values a codec refuses

- Status: ACCEPTED
- Date: 2026-12-26
- Decision makers: owner (request of 2026-12-26: fill the gaps that the network modes of a game found in the engine, among them how long a peer has been silent and what a refused value does); agent for the measure and the check below, reviewed in the pull request
- Related requirements: `REQ-NET-012`, `REQ-MP-006`, `REQ-NET-006`
- Open questions resolved: none
- Supersedes / superseded by: supersedes decision 11 of [ADR-0113](0113-multiplayer-schema-complete-snapshots-and-client-application.md) in part (a codec that reads a trait wrongly fails the update of the client world); completes decision 9 of [ADR-0103](0103-network-sessions-join-liveness-tokens-and-statistics.md) (the measurements) and [ADR-0466](0466-what-a-peer-can-make-a-server-do.md) (an invalid snapshot leaves the server)

## Context

Two things a networked game needs were missing.

A connection ends after 10 s without a packet, and nothing told anyone before: a game that wants to show "waiting for the other player" could only time its own messages.

A client leaves a server that sends an invalid snapshot, its world kept. That held for the structure only. A value that a codec refused with `NetReader.fail()`, as the codecs of the engine do for an infinite position, was found while the world was being written, and `ClientWorld.update` threw an `IllegalStateException`: a hostile server could stop the game of its clients.

## Decision

1. **`ConnectionStats.getSilence()`** is the time in seconds between the last valid packet of the peer, or the start of the connection, and the last update of the session. It is measured at each update of a session, on both sides. A live peer sends one at least every 0.1 s, so its silence stays near that; it grows from there to the timeout. The last value is kept once the connection ended.
2. **The values are checked before the world changes.** Once the structure of a snapshot is valid, each trait is read with its codec into an instance outside the world, the one that the interpolation reads into. A codec that fails the reader, or that reads more or fewer bytes than the trait has, refuses the snapshot.
3. **A refused value is an invalid snapshot**: the snapshot is dropped, the world keeps its last state, and the client leaves the server with `PROTOCOL_ERROR`. `update` does not throw.
4. **A warning names the trait** in the log given to `ClientWorld`. A hostile server and a codec of the game that does not read what it wrote give the same bytes, so the author needs a trace of the second.
5. **A codec that reads the same bytes in two ways** still fails the update with an `IllegalStateException`: it breaks its contract, and the world has begun to change. So does an exception thrown by a codec.
6. **`TraitCodec.read` changes the instance given only.** It is called for values that never reach the world.

## Options considered

- **Taken**: each trait read twice, the first time outside the world.
- Leave the server when the refusal is found, in the middle of the application. Rejected: the world would be left half written, while a game shows it behind "connection lost".
- A copy of the world to go back to. Rejected: it costs memory and a copy of every trait at each snapshot, against one more read of what the snapshot holds.
- Trust the server. Rejected: a player joins any address, and one server must not stop the game of those who try it.
- An event at the first silence. Rejected: the delay to show it after is a choice of the game, one comparison with `getSilence()`.

## Consequences

- Positive: a client is safe from any value of a server; a game shows who does not answer.
- Costs: the codecs read a snapshot twice. A delta holds only the traits that changed. No allocation is added.
- Modules and APIs: `network` (`ConnectionStats.getSilence()`), `multiplayer` (behavior of `ClientWorld.update`). A game that caught the `IllegalStateException` of a refused value hears `ConnectionListener.onDisconnected` in its place. The wire does not change.
- Tests: `ConnectionStatsTest`, `NetworkLivenessTest.testSilence`; `ClientWorldTest.testCodecReadsWrongly` (too few bytes, too many, a refusal: the client leaves, its world unchanged, the trait named) and `testCodecReadsOtherwise`; `SessionAllocationTest` and `ReplicationAllocationTest`. Android/DEX: nothing new.

## Validation

ACCEPTED, asked by the project owner on 2026-12-26. Checked by the tests above.
