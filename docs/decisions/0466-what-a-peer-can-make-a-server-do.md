# ADR-0466 — What a peer can make a server do: limits and API of `network` and `multiplayer`

- Status: ACCEPTED
- Date: 2026-12-22
- Decision makers: owner (the review request of 2026-12-22, which leaves each change to this run: a full review of the engine with the refactors worth their cost, breaking changes allowed before the release) and agent (every decision below), reviewed in the pull request
- Related requirements: changed: `REQ-NET-002`, `REQ-NET-005`, `REQ-NET-006`, `REQ-NET-008`, `REQ-NET-009`, `REQ-NET-014`, `REQ-NET-018`, `REQ-MP-004`, `REQ-MP-006`, `REQ-MP-013`, `REQ-MP-014`; kept: `REQ-NET-003`, `REQ-NET-015`, `REQ-NET-016`, `REQ-MP-005`
- Open questions resolved: none; opened: `OQ-284`, `OQ-285`
- Supersedes / superseded by: supersedes in part [ADR-0103](0103-network-sessions-join-liveness-tokens-and-statistics.md) decisions 1, 3 and 4 (a transport polled until empty, the connection listener, the connection complete at the acceptance) and its unbounded refusals, [ADR-0108](0108-network-players-properties-and-administration.md) decisions 4 and 7 (requests without limit, the player joined at the acceptance), [ADR-0113](0113-multiplayer-schema-complete-snapshots-and-client-application.md) decisions 9 and 11 (`getMaxUnreliableSize`, an invalid snapshot as an exception), [ADR-0130](0130-multiplayer-standard-codecs-host-and-world-epochs.md) decision 5 (the client configuration of a host), [ADR-0257](0257-rigid-bodies-batch-5-coexistence-with-kinematic-collision.md) decision 5 (`StandardCodecs.RIGID_BODY`, `dynamics` required) and [ADR-0400](0400-stream-transport-over-tcp-in-network.md) decision 5 (a connection beyond the limit closed at once)

## Context

The review of 2026-12-22 reproduced four ways for one peer to stop or disturb a server: a datagram from the source port 0 threw out of `update()` (NET-1); one request from a spoofed address, which proves nothing, made the server send up to 1,490 times its size to that address and hold a player slot (NET-2); a player asking for property changes in a loop disconnected every slower player by overflow (NET-3); and a kick from the listener of oversized snapshots threw out of the server world (NET-4). Refusals were remembered without bound (NET-9), idle TCP connections held every slot (NET-10), and an update handled as many packets as a sender could push (NET-17).

The API had traps of its own: one connection callback with two reasons that may be `null` (NET-6), a client configuration with one legal address for a host (NET-7), a step rate announced and never checked (NET-8), an invalid snapshot thrown out of the update of a client (NET-14), and `dynamics` required by every networked game for one constant (NET-16).

## Decision

### Joining

1. **An accepted client is not yet a player.** The token of `CONNECT_ACCEPT` is the challenge: the connection stays pending until its client sends a packet that carries it, which `NetworkClient` does at once. A pending connection holds a player slot and its name, is sent nothing but the acceptance, one per request, and its player does not exist: not in the list, no `onPlayerJoined`, no message. The wire does not change.
2. **Two seconds to answer**, or the timeout of the server if shorter, counted from the request: a round trip and two requests repeated every 0.5 s fit in it. The slot is then free.
3. **A player exists one server update after its client reports `onConnected`.** A game sends to a player from `onPlayerJoined`, never on the word of its client.

### Limits

4. **Name and property requests**: 32 in a row, then 16 per second and per player, by default; `ServerConfig.withRequestLimit(burst, perSecond)` takes 1 to 256 and 1 to 100. The burst is nearly twice the sixteen properties and the name of a player; the rate is more than a person makes in a lobby, and at the longest timeout, 60 s, one player cannot fill the 1,024 queued messages of another. A request over the limit is refused to its sender alone: `RejectReason.RATE_LIMITED` for a name, an empty text for a property. This reason, wire code 8, never answers a join.
5. **Refusals remembered**: 256, the oldest forgotten first. A forgotten refusal is checked again.
6. **Packets per update**: 2,048 per transport, the reliable packets that 64 players may each send in one update (64 × 32); the others wait in the socket. A poll of `UdpTransport` drops at most 100 datagrams before it answers `null`.
7. **TCP connections**: still 64. When they are all taken, a new one takes the place of the oldest accepted connection that never sent a whole datagram, if there is one. A connection that fails while it is set up is closed alone; one that the system refuses at once counts as a send failure.
8. **Port 0** is no peer: `UdpTransport` drops its datagrams, `StreamTransport` closes the connection that announces it, and `Transport.poll` never returns it.
9. **A server name** with an unpaired surrogate is refused where it is given.

### Sessions

10. **`ConnectionListener`** has four methods with an empty default body: `onConnecting()`, `onConnected()`, `onRejected(RejectReason, String)`, `onDisconnected(DisconnectReason, String)`; it is added and removed by `addConnectionListener` and `removeConnectionListener`.
11. **`NetworkClient.disconnect()`** leaves the server and keeps the client: `connect()` joins again. `disconnect(DisconnectReason)` is for a layer above the session.
12. **The wire helpers are public**: `NetWriter.writeBytes`, `copyTo` and `varIntBytes`, `NetReader.readBytes` and `skip`. `isRegistered(MessageType)` replaces the count of the types on both configurations; `getMaxFragmentedSize(playerId, 1)` replaces `getMaxUnreliableSize(playerId)`.
13. **`NetworkConditions.PERFECT`** and its `with` methods write the conditions of a test link.

### Multiplayer

14. **`Host(ServerConfig, String playerName, Transport, NetworkTime, Platform)`** derives the configuration of its own client with `ServerConfig.toClient(address, playerName)`.
15. **`ServerWorld.update(stepSeconds)`** refuses a step that differs from `1 / stepRate` by more than 1 % (`IllegalArgumentException`): far above the rounding of a loop to the nanosecond, far below two rates a game chooses between.
16. **An invalid snapshot ends the session, not the game.** `ClientWorld` drops a snapshot whose header, structure or delta is invalid before the world changes, and leaves the server with `PROTOCOL_ERROR`; its updates go on. A trait codec that reads a wrong length is an error of the game and still throws.
17. **`OversizedSnapshotListener` is called after every snapshot is sent**, so it may kick.
18. **`DynamicsCodecs.RIGID_BODY`** is apart from `StandardCodecs`, and `multiplayer` declares `dynamics` as an optional dependency: a game that names it depends on `dynamics` itself, the others neither need nor ship it.

## Options considered

- **A stateless challenge** (a cookie the client sends back before the server keeps anything). It closes more than decision 1, but changes the wire; left to the owner (`OQ-284`).
- **Only hold back the messages of an unproven address, the player joining at the acceptance.** Rejected: a spoofed request would still show a player to the game and to the others.
- **End the connection of a player over its request limit.** Rejected: a lobby that sends too much loses a request, not its player.
- **Count the refusals by address prefix.** Rejected: a bound on the memory is enough, a forgotten refusal costs one check.
- **An exception in `ClientWorld.update` for a step rate that is not the one of the server.** Not done: a server could then stop its clients; left to the owner (`OQ-285`).
- **`dynamics` codecs in `dynamics`.** Rejected: `dynamics` would depend on `multiplayer`.

## Consequences

- **Positive consequences:** no packet of a peer throws out of an update of the server; a server sends an unproven address less than it received; one player cannot end the connection of another through the session requests.
- **Costs / constraints:** a join lasts one more server update, and code that sends to a player when its client is connected must wait for `onPlayerJoined`. Spoofed requests sent without pause still hold player slots, two seconds at a time. A game limits by itself the messages it relays between its players.
- **Impact on modules and APIs:** `network`, `multiplayer`; `edit-session`, `examples` and `showcase` follow. The dependency of `multiplayer` on `dynamics` is optional.
- **Impact on tests and documentation (including Android/DEX compatibility):** `HostilePeerTest`, `StreamTransportTest.testIdleConnectionsReleased`, `UdpTransportTest.testPollBounded`, `TransportContract`, `DeltaReplicationTest.testKickFromListener`, `ServerWorldTest`, `ClientWorldTest` (`testInvalidSnapshot`, `testInvalidDelta`), `HostTest`. A socket option that fails on a connection already reset has no test: it could not be provoked. No new JDK API on Android.

## Validation

Decided under the review request of the owner of 2026-12-22, accepted by the owner the same day (his answer in the session to the list of the decision records of the review: "mark all ACCEPTED") and reviewed in its pull request. The limits of decisions 2, 4, 5, 6 and 15 are accepted as the defaults. Left to the owner: `OQ-284` (what decision 1 does not close), `OQ-285` (a client at another step rate), and whether a well-formed snapshot whose trait bytes a codec refuses should end the session too: today it throws, since the world is already being written.
