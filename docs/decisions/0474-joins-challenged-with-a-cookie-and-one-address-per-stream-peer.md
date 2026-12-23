# ADR-0474 — Joins challenged with a cookie, one address per stream peer, and the measurements of a client world

- Status: ACCEPTED
- Date: 2026-12-23
- Decision makers: owner (answer "Apply all recommended" of 2026-12-22 to the options of OQ-280 to OQ-322: option A of each question below) and agent (the details each batch chose, listed under "Details chosen by the batch" and left to the review of the pull request)
- Related requirements: changed: `REQ-NET-005`, `REQ-NET-014`, `REQ-NET-018`, `REQ-MP-010`; kept: `REQ-NET-002`, `REQ-NET-003`, `REQ-NET-011`, `REQ-MP-005`, `REQ-MP-011`, `REQ-MP-015`
- Open questions resolved: `OQ-284`, `OQ-285`, `OQ-318`, `OQ-320`
- Supersedes / superseded by: supersedes in part [ADR-0039](0039-network-protocol-transport-sessions-and-defaults.md) sections 2 and 4 (the version `1` of the protocol, its packet types, the join in one request and one answer), [ADR-0103](0103-network-sessions-join-liveness-tokens-and-statistics.md) decision 4 (the content of `CONNECT_REQUEST`, a request answered at once), [ADR-0466](0466-what-a-peer-can-make-a-server-do.md) decisions 1 (the wire unchanged, a slot held by an address that proved nothing) and 7 (a stream connection refused by the system counted only when refused at once), [ADR-0400](0400-stream-transport-over-tcp-in-network.md) decisions 2 and 5 (the announced address taken without a check, a refused connection without a count), and the getters of `ClientWorld` in [ADR-0115](0115-multiplayer-deltas-fragments-relevance-and-convergence.md) decision 6, [ADR-0125](0125-multiplayer-tick-alignment.md) decisions 3 and 8, [ADR-0128](0128-multiplayer-prediction-replay-and-snap.md) decisions 4 and 5 and [ADR-0130](0130-multiplayer-standard-codecs-host-and-world-epochs.md) decision 8

## Context

[ADR-0466](0466-what-a-peer-can-make-a-server-do.md) left two points to the owner: requests sent without pause from spoofed addresses still kept a server full, two seconds at a time (what remained of NET-2), and a client whose loop runs at another step rate than its server got a wrong tick alignment without a message (NET-8). A third one was found while fixing a test: a peer of `StreamTransport` could announce the port of another peer of its host, and receive the datagrams meant for it. The review also asked for a measurement before a rewrite of the readers of a snapshot, and for the eight counters of `ClientWorld` apart from its use (NET-13, NET-20); the hash of the contents was written twice (NET-22).

## Decision

### Joining (`OQ-284`)

1. **A server keeps nothing of a request before its address is proven.** A `CONNECT_REQUEST` without a valid cookie is answered by `CONNECT_CHALLENGE`, which carries one, and holds no slot. The client sends its request again at once with the cookie. This comes before every check and before the `Authenticator`, on every transport, the loopback of a host included. The answer is smaller than the request, so it amplifies nothing.
2. **A cookie is the first 64 bits of the HMAC-SHA256** (`javax.crypto.Mac`), under a secret of 256 bits drawn by each server, of the host, the port, the nonce of the request and the period. A period lasts 5 s, and a cookie is valid in its period and the next: 5 to 10 s. An expired or wrong cookie gets a new challenge, not a refusal.
3. **The protocol is version `2`.** `CONNECT_REQUEST` holds the version, the nonce, the cookie (`long`, `0` for none), then what it held; `CONNECT_CHALLENGE` (type code `7`) holds the nonce and the cookie. **A client and a server of different versions refuse each other**: the version is in every checksum, and the request keeps the prefix frozen by ADR-0103, so the client is told `PROTOCOL_MISMATCH`.
4. The rest of ADR-0466 decisions 1 and 2 holds: a client that answered its challenge is pending until it answers its acceptance, within 2 s.

### Stream transport (`OQ-320`)

5. **An address has one connection.** A connection whose opening announces the address of another live connection is closed, and what it carried is lost. The other connection is flushed and read first, so a peer that closed its own and comes back is accepted.
6. **A connection refused when it is finished counts its datagrams as send failures**, as one refused at once does: Linux tells the refusal of an unreachable address at the opening, Windows when the connection is finished. The datagrams queued on a connection that was never established are counted once, when it is removed. This correction was made in the first pull request of the review, after its records were written.

### Client world

7. **A client tells that its loop runs at another rate** (`OQ-285`): `ClientWorld.hasStepRateMismatch()` is `true` while it is connected and its step differs from the one of its server by more than 1 %, the tolerance of `ServerWorld`. A warning is logged once per connection, from the first update after the join. The client goes on: the game decides to leave. `ClientWorld(world, client, schema, epoch, log)` takes the log; the two other constructors use a `new Log()`, whose warnings go to `System.err`.
8. **`ClientWorldStats`** (`OQ-318`), given by `ClientWorld.getStats()`, holds the eight counters: `getCorrections`, `getSnaps`, `getInputLead`, `getDoubleUpdates`, `getSkippedUpdates`, `getJumps`, `getDroppedSnapshots`, `getForeignSnapshots`, and the constant `NO_LEAD`. The members of `ClientWorld` are removed.
9. **The three readers of a snapshot stay** (`OQ-318`): the parse was measured and does not show (below).
10. **`ContentHash` of `network` is public**, the one FNV-1a of the engine's contents, which a game uses for its extra content hash; the `SchemaHash` of `multiplayer` is removed. The values do not change.

## Measurements

Client step of `ClientStepBenchmarkTest` (tag `benchmark`), every object moving, a snapshot every 3 steps, medians of 6,000 steps, three runs, JDK 21 on 4 processors loaded by other builds:

| Objects | Snapshot (bytes) | Client step (µs) | Cursors walked again (µs) | Share | Check of a snapshot, one step in 3 (µs) |
|---|---|---|---|---|---|
| 50 | 3,903 | 12.8 / 13.4 / 14.6 | 3.4 / 4.1 / 2.1 | 15 to 31 % | 1.4 to 1.5 |
| 200 | 15,677 | 46.2 / 46.9 / 46.3 | 6.9 / 8.9 / 8.6 | 15 to 19 % | 4.4 to 5.6 |
| 500 | 39,377 | 122.5 / 120.4 / 118.9 | 22.8 / 23.2 / 22.8 | 19 % | 14.6 to 14.7 |

At 500 moving objects the client step takes 0.7 % of a frame of 16.7 ms, and the repeated parse 0.14 %.

## Details chosen by the batch

- The secret of a server is drawn at its creation from its source of tokens (`SecureRandom`) and never changed.
- A client ignores a repeated challenge, and a challenge does not extend its attempt, which still ends at its timeout.
- `ConnectionStats.getConnectionAttempts()` of a client is `2` for a join without loss.
- The refused stream connection is the newcomer; the count of these refusals is for the tests of the package only.
- The query is `false` while not connected; the message is `Client loop and server at different step rates (server, then client, in steps per second): 60 50`.
- `ContentHash` is in `network`, not in `core`: no other module hashes this way.
- `ServerWorld.getDroppedFrames` and `getOversizedSnapshots` stay on `ServerWorld`: the question names the counters of `ClientWorld`.

## Options considered

- **Keep the rule of ADR-0466** (option B of `OQ-284`). Not taken by the owner: a server on the internet could be kept full.
- **A hash without a key, or a keyed hash of the engine.** Rejected: the first is forged by anyone, the second is cryptographic code of our own.
- **Leave the server, or throw, on another step rate** (options B and C of `OQ-285`). Not taken: a server could then stop its clients.
- **State the property of the stream address in the Javadoc only** (option B of `OQ-320`). Not taken: the datagrams of a peer would still reach another process of its host.
- **One reader for the snapshot format.** Not done: its cost is measured and no budget sees it.

## Consequences

- **Positive consequences:** spoofed requests cost a server one small answer each and no slot; a wrong loop rate is told in the log of the client.
- **Costs / constraints:** a join takes one more round trip. The first connection to announce an address keeps it, so a process of the same host can still announce it before its owner; a link cut without notice holds its address until a send through it fails. Two transports that open a connection to each other at the same instant may both lose their first datagrams, which a session sends again. A real address that answers its challenge and not its acceptance still holds a slot for 2 s.
- **Impact on modules and APIs:** `network`, `multiplayer`; `examples` follow. No dependency is added.
- **Impact on tests and documentation (including Android/DEX compatibility):** new: `JoinCookiesTest` (against values computed with Python), `JoinChallengeTest`, `ContentHashTest`, `StepRateTest`, `StepRateExampleTest`, `ClientStepBenchmarkTest`, `HostilePeerTest.testSpoofedJoinsHoldNoSlot`, `StreamTransportTest` (`testAnnouncedAddressHeld`, `testAnnouncedAddressReleased`, `testOpenedByBoth`, `testSendToClosedPort`). The pinned results of four seeded examples moved, since a longer join shifts their draws. `HmacSHA256` is newly used by shared code: present on every Android version, to confirm on the emulator by the device tests of the pull request.

## Validation

The options are decided by the owner's answer of 2026-12-22; the details above await his review in the pull request. `ClientStepBenchmarkTest` was in neither the benchmark command of the documents nor `benchmark.yml`: the lead of the run adds `lionengine-multiplayer` to both. The measurements were taken on a loaded machine: the medians hold, the high percentiles say nothing, and Android was not measured.
