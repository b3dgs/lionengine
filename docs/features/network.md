# Feature: network sessions, players, chat and messages

**Status: VALIDATED**

- Owner: project owner
- Roadmap phase: Phase 5, see `roadmap.md` (needs only `core` and `test-support`, so it may start earlier if a game needs it)
- Flow: B of [`change-process.md`](../change-process.md) (new module `network`); ADRs written and accepted
- Affected modules: `network`, `test-support`, `examples`; `platform-api` and `platform-android` (multicast lock capability, batch 7)
- Requirements: `REQ-NET-001` to `REQ-NET-017`; `REQ-NET-018` (the stream transport, ADR-0400, added by batch 1 of [`editor-attachment.md`](editor-attachment.md))
- Applicable ADRs: [`ADR-0018`](../decisions/0018-runtime-thread-events-and-cache-thread-safety.md), [`ADR-0020`](../decisions/0020-no-reflection-factory-registry-and-capability-lookup.md), [`ADR-0031`](../decisions/0031-runtime-defaults-loop-calibration-inbox-scenes-platform-lifecycle.md), [`ADR-0032`](../decisions/0032-definition-files-registry-ids-resource-providers-dependency-policy.md), [`ADR-0037`](../decisions/0037-package-tree-per-module-callbacks-and-canonical-names.md), [`ADR-0038`](../decisions/0038-network-model-server-authority-snapshots-prediction.md), [`ADR-0039`](../decisions/0039-network-protocol-transport-sessions-and-defaults.md)
- Open questions involved: `OQ-183` (the access of `multiplayer` to unreliable messages of more than one datagram, raised by batch 6, resolved by [`ADR-0115`](../decisions/0115-multiplayer-deltas-fragments-relevance-and-convergence.md)); `OQ-184` (resolved by ADR-0117: `multiplayer`'s `Host` holds the multicast lock; a game using `network` alone holds it itself); the Android verification of the socket APIs by the Android job (ADR-0044)

## Objective

Let a game host a session (the host also plays) or run a dedicated server, let players join by IP address and port with a name, list the players, chat, and exchange game-defined messages, over UDP, with a protocol that can later be secured without changing the game's code. Object replication is the separate `multiplayer` module ([`multiplayer.md`](multiplayer.md)); a game without objects (cards, turn-based) can use `network` alone.

## Out of scope

Replication of ECS objects, prediction and interpolation (`multiplayer`); NAT traversal, relays, matchmaking, internet server lists; host migration; reconnection to the same slot; encryption and authentication protocols (extension points only); voice; host names (IP literals only, a later batch through the worker pool); several players on one online client.

## Expected behavior

### Roles and driving (`REQ-NET-001`, `REQ-NET-017`)

- `NetworkServer` listens on a port; `NetworkClient` joins a server. A host creates a server and a client connected to it through the loopback transport (`multiplayer` provides `Host`; with `network` alone the game connects its client to `LoopbackNetwork` itself).
- Everything runs on the runtime thread. Once per loop step the game calls `update()` on its session (or `multiplayer` does it for it): it polls the transport, processes received packets, calls listeners, then sends what is due. No thread is started; nothing blocks.
- Time comes from a `Clock` of `core` given at construction (default `System.nanoTime`); tests use a controllable time. All durations of the API are seconds (`double`).

### Transport (`REQ-NET-002`)

| Item | Value |
|---|---|
| Protocol | UDP, one non-blocking `DatagramChannel` per session, no call above API 21, the minimum being 26 (`open()`, `socket().bind`, `configureBlocking(false)`, `receive`, `send`) |
| Addresses | IPv4 and IPv6 literals plus a port; no DNS lookup |
| Default port | 19880, configurable in `[1024, 65535]`; clients bind an ephemeral port |
| Datagram payload | at most 1,200 bytes by default, configurable in `[512, 1472]` |
| Loopback | `LoopbackNetwork` links in-process transports, no socket; delivers at the next poll |
| TCP (ADR-0400, `REQ-NET-018`) | `StreamTransport` carries the same datagrams over TCP connections, each framed by its length on two bytes, for links that forward TCP only (`adb forward`): the opening side announces the port it listens on, an answer goes through the connection the peer opened, at most 64 connections, one connection per address (ADR-0474), an oversized datagram skipped and counted; a server takes it beside its UDP transport (`addTransport`) |
| Conditions | `ConditionedTransport` wraps any transport with `NetworkConditions`: latency (s), jitter (s), loss, duplication and reordering ratios in `[0, 1]`, seed; deterministic for a seed and a time sequence |

### Packets (`REQ-NET-003`, `REQ-NET-015`)

- Header of 21 bytes, big-endian: CRC32 checksum (over protocol id `0x4C494F4E`, protocol version, `2` since ADR-0474, and the rest of the packet; id and version not sent), type (1 byte), session token (8), sequence (`uint16`), ack (`uint16`), ack bits (32 bits).
- Types: `INFO_REQUEST`, `INFO_RESPONSE`, `CONNECT_REQUEST`, `CONNECT_ACCEPT`, `CONNECT_REJECT`, `DATA`, `DISCONNECT`, `CONNECT_CHALLENGE` (ADR-0474).
- Sequence comparison with wrap-around: `a` is newer than `b` when `(a - b) & 0xFFFF` is in `[1, 32767]`.
- A packet with a wrong checksum, an unknown type, a read past its end, a value out of range, or a token or address not matching a connection is dropped and counted; nothing is thrown into game code.
- `NetWriter` and `NetReader` over preallocated arrays: byte, boolean, `int`, `long`, varint (LEB128; zigzag for signed), `float` and `double` as exact IEEE bits, UTF-8 string with a varint length and a maximum checked on read.

### Channels (`REQ-NET-004`)

- Unreliable-sequenced entries: an entry older than the last delivered one of its stream is dropped.
- Reliable-ordered messages: `uint16` message id; repeated in later packets until acknowledged, at most once every 0.1 s; at most 256 in flight; send queue at most 1,024 messages, beyond which the connection closes with `OVERFLOW`; delivered once, in order, to their listener.
- Fragmentation of messages up to 64 KiB (and of `multiplayer` snapshots) into datagram-sized fragments.
- Keepalive: an empty `DATA` packet when nothing was sent for 0.1 s.

### Joining (`REQ-NET-005`, `REQ-NET-014`)

- `ClientConfig`: server address and port, player name, game id (`namespace:name`), game version (`int`), extra content hash (`int`, default 0; `multiplayer` passes its schema hash), authentication data (bytes, default empty, at most 512).
- Content hash: 32-bit FNV-1a over the registered message types (ids, deliveries, order) and the extra content hash; computed the same way on the server from `ServerConfig`.
- `CONNECT_REQUEST` padded to the maximum datagram size, resent every 0.5 s; the attempt fails with `TIMEOUT` after 10 s.
- `CONNECT_CHALLENGE` (ADR-0474): the answer to a request without a valid cookie, before any check; it carries a cookie of the address, the nonce and a secret of the server, valid 5 to 10 s, and the server keeps nothing of the request. The client sends its request again at once with the cookie.
- Server checks of a request with its cookie, in this order, the first failure being the `RejectReason`: `PROTOCOL_MISMATCH`, `GAME_MISMATCH`, `CONTENT_MISMATCH`, `NOT_JOINABLE`, `SERVER_FULL`, `NAME_INVALID`, `NAME_TAKEN`, `AUTH_FAILED` (`Authenticator` callback, default accept, optional text).
- `CONNECT_ACCEPT`: player id, session token (64 bits from `SecureRandom`), server tick, step rate (Hz), snapshot interval (ticks), server name; the player joins when its client answers with a packet carrying the token, within 2 s or the timeout if shorter; until then nothing else is sent to it (ADR-0466). The player list follows in reliable messages (ADR-0103). A repeated request gets the same answer.
- One pending connection per source address. A `PacketProtection` stage is planned (ADR-0039), not declared yet: the protocol applies none.

```mermaid
sequenceDiagram
  participant C as Client
  participant S as Server
  C->>S: CONNECT_REQUEST (versions, game, content hash, name, auth data), padded
  S-->>C: CONNECT_CHALLENGE (cookie), nothing kept
  C->>S: CONNECT_REQUEST with the cookie
  Note over S: protocol, game, content, joinable, capacity, name, authenticator
  alt accepted
    S-->>C: CONNECT_ACCEPT (player id, token, tick, rates, server name)
    S-->>C: reliable: player list
    S-->>C: reliable: player joined (to everyone)
  else refused
    S-->>C: CONNECT_REJECT (reason, text)
  end
```

### Liveness and leaving (`REQ-NET-006`)

- Timeout 10 s without any packet (configurable in `[1, 60]` s).
- `DISCONNECT` sent three times with a `DisconnectReason`: `QUIT`, `KICKED` (with text), `SERVER_SHUTDOWN`, `TIMEOUT`, `OVERFLOW`, `PROTOCOL_ERROR`.
- `ConnectionState` of a client: `DISCONNECTED` → `CONNECTING` → `CONNECTED` → `DISCONNECTED`; a `ConnectionListener` receives each change with its reject or disconnect reason.

### Players (`REQ-NET-007`, `REQ-NET-008`, `REQ-NET-009`)

- `PlayerInfo`: id (`int` from 1, never reused in a session; `0` is the server), name (1 to 24 characters after trimming, no control character, unique ignoring case with `Locale.ROOT`), host flag, round trip in seconds, properties.
- Maximum players: 16 by default (host's player included), configurable in `[1, 64]`.
- Properties: at most 16 per player; key `[a-z][a-z0-9_-]*`, at most 32 characters; value at most 128 characters. Set by the server, or requested by the player and accepted by the `PropertyValidator` (default accept). Replicated reliably. The name and property requests of a player are limited: 32 in a row, then 16 per second by default (`ServerConfig.withRequestLimit`); a request over the limit is refused to its sender alone, `RejectReason.RATE_LIMITED` for a name ([ADR-0466](../decisions/0466-what-a-peer-can-make-a-server-do.md)).
- `PlayerList`: identical on every peer, ordered by id; `PlayerListener` events: joined, left (with `DisconnectReason`), changed (name or property). Round trips are broadcast once per second.
- Server administration: kick with a text, open or close joining (`NOT_JOINABLE`), set the server name, stop (`SERVER_SHUTDOWN` to everyone). A player may request a name change, checked like a new name.

### Chat (`REQ-NET-010`)

- `ChatMessage`: sender id (`0` = server), sender name at sending time, target (everyone or one player id), text of 1 to 256 characters, server tick of delivery.
- Client → server reliably → `ChatFilter` (default unchanged; may change the text or drop) → relayed to the targets → `ChatListener` on each target.
- Rate limit per player: token bucket of 5, refilled at 1 per second; an excess message is dropped and its sender receives a server notice.

### Game messages (`REQ-NET-011`)

- `MessageType<T>`: registry id `namespace:name`, `MessageCodec<T>` (write, read), `Delivery` `RELIABLE`, `UNRELIABLE` or `UNRELIABLE_FRAGMENTED` (`multiplayer` batch 2, ADR-0115). Registered in the same order on both sides; included in the content hash.
- Client → server; server → one player, everyone, everyone but one. `MessageListener<T>` gets `(senderId, message)` on the runtime thread during `update()`.
- Size: at most 64 KiB reliable or unreliable fragmented (at most 255 fragments), one datagram unreliable; larger throws `IllegalArgumentException` at sending.

### Measurements (`REQ-NET-012`)

`ConnectionStats` per connection, read without allocation: round trip (s, smoothing factor 0.1), packet loss over the last 64 sent packets, sent and received bytes per second (smoothed with the same factor), dropped packets by cause, resent reliable messages, connection attempts.

### Server information and LAN discovery (`REQ-NET-013`)

- `INFO_REQUEST` (padded) → `INFO_RESPONSE` as `ServerInfo`: server name, game id and version, protocol version, players, maximum, joinable.
- `Discovery` broadcasts to `255.255.255.255` at the game port and collects answers for 1 s by default (configurable in `[0.1, 10]` s). On Android the hosting device holds the Wi-Fi multicast lock, a capability of `platform-android`.

### Allocation (`REQ-NET-016`)

In steady state, sending and receiving unreliable traffic (frames, snapshots, keepalives, acknowledgements) allocates nothing on the engine side; what the JDK allocates for a received sender address is measured and recorded in the batch. Joining, reliable messages, chat, player events and strings may allocate.

## Envisaged APIs / contracts

Responsibilities in [`../architecture/contracts.md`](../architecture/contracts.md) (Network and multiplayer); canonical names in [ADR-0038](../decisions/0038-network-model-server-authority-snapshots-prediction.md) section 16: `NetworkServer`, `NetworkClient`, `ServerConfig`, `ClientConfig`, `Transport`, `UdpTransport`, `LoopbackNetwork`, `ConditionedTransport`, `NetworkConditions`, `PlayerInfo`, `PlayerList`, `PlayerListener`, `ConnectionListener`, `ConnectionState`, `DisconnectReason`, `RejectReason`, `ChatMessage`, `ChatListener`, `ChatFilter`, `MessageType<T>`, `MessageCodec<T>`, `MessageListener<T>`, `Delivery`, `Authenticator`, `PropertyValidator`, `NetWriter`, `NetReader`, `ConnectionStats`, `ServerInfo`, `Discovery`, `PacketProtection` (planned, not declared yet). Signatures are written by the batches under `conventions.md`.

## Batches (order)

1. `NetWriter`, `NetReader`, packet header, checksum, sequence comparison, ack bits (`REQ-NET-003`, `REQ-NET-015`).
2. `Transport`, `LoopbackNetwork`, `ConditionedTransport`, `UdpTransport`, transport contract suite in the `network` test JAR (`REQ-NET-002`, `REQ-NET-017`, ADR-0045).
3. Connection: join, reject reasons, tokens, keepalive, timeout, disconnect, round trip and statistics (`REQ-NET-005`, `REQ-NET-006`, `REQ-NET-012`, `REQ-NET-014`).
4. Reliable-ordered channel and fragmentation (`REQ-NET-004`, `REQ-NET-016`).
5. Players, properties, administration (`REQ-NET-007` to `REQ-NET-009`).
6. Chat and game messages (`REQ-NET-010`, `REQ-NET-011`); headless example: a host and two clients over loopback listing players and chatting.
7. Server information and LAN discovery, Android multicast lock capability (`REQ-NET-013`).

## State (2026-12-01)

Batches 1 to 7 are done: the module is complete. `multiplayer` batch 2 added the delivery `Delivery.UNRELIABLE_FRAGMENTED`, appended at position `2` so that the content hashes of the other deliveries stay: unreliable and newest-wins on its stream like `UNRELIABLE` (its types share the stream ranks of the unreliable types), cut into the unreliable fragments of the target connection, at most 255 fragments and 65,536 bytes written by the codec (the second bound first at every datagram size: 56 fragments at 1,200 bytes, 136 at 512), lost whole when a fragment is lost; and `NetworkServer.getMaxFragmentedSize(playerId, fragments)`, the largest such message a player receives in a number of fragments in `[1, 255]` (one datagram less 27 bytes for one, the fragments times the datagram size less 29 bytes otherwise, at most 65,536). It settles `OQ-183` ([`ADR-0115`](../decisions/0115-multiplayer-deltas-fragments-relevance-and-convergence.md); tests `FragmentedMessageTest`, `MessageTypeTest.testHashFragmented`).

Batch 1 (2026-11-30), wire encoding, packet header, checksum, sequences and acks, with the example `MoveOrderExample` and its API-index row. The signatures and details this page leaves to the batch follow [`ADR-0100`](../decisions/0100-network-wire-encoding-packet-header-and-acks.md) (owner answers and delegation of the batch):

- Module: `lionengine-network`, on `core` only; its test JAR is published, empty until the transport suite of batch 2.
- `NetWriter` and `NetReader` (public): an array allocated once per instance; big-endian `byte`, `boolean` (`0` or `1`), `int`, `long`, and `float` and `double` as raw IEEE bits (a NaN payload kept); unsigned LEB128 varints (`int` up to 5 bytes, `long` up to 10) and zigzag signed varints; strings as the UTF-8 byte count (unsigned varint) then the bytes, with a maximum per call in UTF-16 code units. `NetReader.load` copies bytes or the content of a writer.
- Strict reading: a varint too long, with bits beyond its type or longer than needed, a boolean byte other than `0` or `1`, a string byte count above three bytes per code unit of the maximum or past the end, malformed UTF-8 (overlong form, surrogate code point, above `U+10FFFF`, cut sequence) and a string over its maximum mark the reader failed; it then returns `0`, `false` or an empty string until the next load, and `fail()` lets a codec refuse its own values. A write that does not fit, a string over its maximum or with an unpaired surrogate is an `IllegalArgumentException` and writes nothing.
- Header and checksum (package-private `PacketHeader`, `PacketCodec`, `PacketType`): the 21 bytes of ADR-0039; CRC32 from `java.util.zip` over the protocol id and version as two big-endian `int`s, then the bytes after the checksum, written last; type codes `0` (`INFO_REQUEST`) to `6` (`DISCONNECT`) in the order of ADR-0039. A received packet is dropped and counted by cause (`DropCause`): `TRUNCATED` (under 21 bytes), `CHECKSUM` (corrupted, cut after the header, another game or protocol version), `UNKNOWN_TYPE`, `MALFORMED` (failed reader after the content); the token and address checks came with batch 3 (`TOKEN`, `ADDRESS`, counted by the sessions).
- Sequences and acks (package-private `Sequences`, `AckWindow`): sequences start at `0` and wrap after `65535`; `a` is newer than `b` when `(a - b) & 0xFFFF` is in `[1, 32767]`; bit `i` of the ack bits stands for `ack - 1 - i`; ack `65535` and no bit before anything is received; a duplicate or a sequence more than 32 older than the ack is refused and reported to the caller.
- Allocation: none per packet for writing, sealing, loading, opening, reading, closing and dropping (`NetworkAllocationTest`, 10,000 packets after warm-up); `readString` creates its string.
- Tests: `NetWriterTest`, `NetReaderTest`, `SequencesTest`, `AckWindowTest` (with a reference model over 200,000 packets with loss, duplication and reordering, wrapping the sequence space three times), `PacketCodecTest` (the reference packet against a checksum computed independently, every bit flipped, another protocol id and version, every truncation, unknown types, malformed contents), `NetworkAllocationTest`, `MoveOrderExampleTest`; device test `NetworkTest` on API 21.

Batch 2 (2026-11-30), transports, addresses, network time and simulated conditions, with the example `PingExample` and its API-index row. The signatures and details this page leaves to the batch follow [`ADR-0101`](../decisions/0101-network-transports-addresses-time-and-simulated-conditions.md) (owner answers and delegation of the batch):

- `Transport` (public interface): `send(NetWriter, NetAddress)` sends the bytes written as one datagram at once, the writer unchanged; `poll(NetReader)` loads the next received datagram and returns its sender, or `null` with the reader unchanged; `getLocalAddress`, `getMaxPayload`, `getOversizedDrops`, `getSendFailures`, `close` (idempotent, discards what was not polled). An oversized datagram is an `IllegalArgumentException` at sending and is dropped and counted at receiving; a datagram the system refuses to send is counted; a socket that cannot be opened, bound or closed or fails while receiving, and a loopback port bound or exhausted, are an unchecked `NetworkException`. Ports, payloads and their ranges are constants of `UdpTransport`.
- `NetAddress`: IPv4 and IPv6 literals parsed without any lookup (no leading zero in IPv4, no brackets or zone index in IPv6, a host name refused), the IPv4-mapped form turned into IPv4, the RFC 5952 text, equal by IP address and port.
- `UdpTransport`: the API 21 calls of the table above, the wildcard or one local address, a receive buffer one byte above the maximum to detect a larger datagram, a cache of the last 256 senders (cleared when full) so that a known sender gives the same `NetAddress` instance; `Buffer.clear` and `limit` through a `Buffer` reference (the covariant `ByteBuffer` forms are missing on API 21).
- `LoopbackNetwork`: transports on the host `100::` (the discard-only prefix of RFC 6666, never a real peer), ephemeral ports from 49152 in increasing order (RFC 6335), delivery at the next poll in sending order, an unbound destination losing the datagram, pooled copies.
- `ConditionedTransport` and `NetworkConditions`: conditions applied to what the wrapper receives, sending passing through; per datagram, from one `RandomSource` of the seed: loss, a delay uniform in `[latency - jitter, latency + jitter]` (at least 0, counted from the poll that took it), reordering (held until just after the next datagram that is not held, or one `latency + jitter` after its release), duplication (a copy with its own delay); jitter alone never reorders; times compared by difference, so a wrapping time source gives the same result.
- The time source, `Clock` of `core` since ADR-0485 (`NetworkTime` in this batch; `long nanoTime()`, a game passes `System::nanoTime` or its loop clock), and `ControllableNetworkTime` in the test JAR.
- Allocation: nothing in steady state over loopback, the conditioned wrapper and UDP from one sender; from senders that alternate, the desktop JDK creates a socket address per change of sender, 120 bytes measured (`TransportAllocationTest`, [`../testing.md`](../testing.md)).
- Tests: the abstract `TransportContract` of the test JAR on `LoopbackNetwork`, on `UdpTransport` bound to `127.0.0.1` and on `ConditionedTransport` without conditions; `NetAddressTest`, `LoopbackNetworkTest`, `UdpTransportTest`, `ConditionedTransportTest` (fixed seeds), `NetworkConditionsTest`, `TransportAllocationTest`, `PingExampleTest`; device test `NetworkTest` on API 21 extended to the transports, the verification application declaring `android.permission.INTERNET`.

Batch 3 (2026-11-30), sessions: join, reject reasons, tokens, keepalive, timeout, leave and statistics, with the example `JoinExample` and its API-index row. The signatures and details this page leaves to the batch follow [`ADR-0103`](../decisions/0103-network-sessions-join-liveness-tokens-and-statistics.md) (owner answers and delegation of the batch):

- `NetworkServer(ServerConfig, Transport, Clock)` and `NetworkClient(ClientConfig, Transport, Clock)` own their transports; `addTransport` adds the loopback transport of a host's own client, each client being answered through the transport its request came from (connections kept by address per transport). `update()` once per step, `close()` idempotent; the server has `setJoinable`, `setAuthenticator`, `setTick` (the tick sent at acceptance), `getConnectionCount`, `getStats(playerId)` and `getDrops(cause)` for senders without a connection; the client has `connect()`, its state and the values of the acceptance.
- `ServerConfig` and `ClientConfig`: immutable, required values in the constructor and `withXxx` copies; server name with the rules of a player name; step rate 60 Hz in `[1, 1000]` (the loop update rate) and snapshot interval 3 ticks in `[1, 60]` (`multiplayer`); the client's name is checked by the server only; one timeout per side for the attempt and the connection.
- `ConnectionListener` on the client, one method per change (`onConnecting`, `onConnected`, `onRejected(reason, text)`, `onDisconnected(reason, text)`, ADR-0466), a change caused by a listener delivered after the current one; `ConnectionStats` per connection, updated in place; `DropCause` public with `TOKEN`, `ADDRESS`, `DUPLICATE` and `UNEXPECTED` added.
- Join packets: the request starts with the protocol version and a 64-bit nonce, a prefix frozen for every protocol version, so that a request of another version is answered `PROTOCOL_MISMATCH` sealed with its version; requests under 512 bytes are dropped and every answer fits 512 bytes; texts at most 128 characters; the same address and nonce gets the same answer (the last 256 refusals kept for the timeout, ADR-0466); one connection per address; `CONNECT_ACCEPT` carries no player list, which follows in reliable messages (batch 5, refining ADR-0039 section 4). Content hash: FNV-1a of the extra content hash until batch 6.
- Tokens and nonces from one self-seeded `SecureRandom` per session (redrawn when `0` or in use), through a package-private source that tests replace with a seed.
- Measurements: round trip per newly acknowledged packet, loss over the last 64 sent packets judged up to the newest acknowledged one, byte rates measured once per 0.1 s; under the conditions of the integration test, a round trip of 0.25 to 0.32 s, a loss of 0.05 to 0.2 and 210 bytes per second of keepalives.
- Allocation: nothing in steady state over loopback and under simulated conditions (`SessionAllocationTest`).
- Tests: `NetworkJoinTest`, `NetworkLivenessTest`, `NetworkChecksTest`, `ConnectionStatsTest`, `SessionConditionsTest` (a server and three clients under the conditions of the integration test), `SessionAllocationTest`, `SessionConfigTest`, `SecureTokenSourceTest`, `JoinExampleTest`; device test `NetworkTest` on API 21 extended with `SecureRandom` and joins over loopback and UDP.

Batch 4 (2026-11-30), reliable-ordered channel, unreliable streams and fragmentation; no example (the sending API is package-private until `MessageType`, batch 6). The details this page leaves to the batch follow [`ADR-0106`](../decisions/0106-network-reliable-ordered-channel-and-fragmentation.md) (owner answers and delegation of the batch):

- Entries of `DATA`, one after another until the end of the packet, each with a tag byte: `0` reliable (id `uint16`, length varint, bytes), `1` unreliable (stream `uint8`, stream sequence `uint16`, length, bytes), `2` and `3` their fragments (index and count `uint8` added before the length). Every fragment but the last holds the fragment size of the connection (its datagram size less 28 bytes for a reliable fragment, less 29 for an unreliable one), the last one `1` to that size. A packet with an unknown tag, a cut entry, a bad fragment or a reliable id beyond the window is `MALFORMED`, dropped whole before anything is delivered.
- Reliable: each fragment is a message with its own id, the ids of a message following each other; the window of 256 and the queue of 1,024 count these messages (a 64 KiB message takes 56 places at 1,200 bytes, 136 at 512). A message in flight is repeated at most once every 0.1 s until a packet carrying it is acknowledged; it keeps the sequence numbers of its last 8 copies, any of them acknowledging it (a round trip under 0.8 s). The receiver keeps the next 256 ids, delivers each message once and in order, and ends the connection with `PROTOCOL_ERROR` for fragments out of order, a count that changes, a whole message inside a fragmented one or a message over 64 KiB. A send that would exceed 1,024 messages not acknowledged is refused and the next `update()` ends the connection with `OVERFLOW` (sent three times, reported to the client's listeners); `ConnectionStats.getResentMessages()` counts the copies sent again.
- Unreliable: 256 streams, each numbering its messages from `0` (`uint16`, wrapping); a message is delivered only when newer than the last delivered one of its stream; sent once. Up to 255 fragments (the snapshots of `multiplayer`), reassembled in any order; at most 4 partial messages per connection, dropped 1 s after their first fragment, when a message of their stream at least as new is delivered, or for a fifth one (the oldest first).
- Sending: package-private `NetworkServer.sendReliable(playerId, NetWriter)`, `sendUnreliable(playerId, stream, NetWriter)`, `NetworkClient.sendReliable(NetWriter)`, `sendUnreliable(stream, NetWriter)`, `setChannelListener(ChannelListener)` on both (`onReliable(senderId, NetReader)`, `onUnreliable(senderId, stream, NetReader)`, sender `0` for the server). Queued messages leave at the end of the next `update()`: unreliable messages first, then the reliable ones due, in at most 32 packets carrying reliable messages per update and peer. A peer that received reliable messages acknowledges them in the same update, and sends an empty `DATA` packet at once after 32 packets received without one sent back, so that every packet of a burst is acknowledged.
- Datagram size of a connection: the maximum payload of the client transport, which the server takes from the size of the padded connect request, so that the server never sends more than the client receives.
- Allocation: nothing in steady state on the unreliable path, fragments included, over loopback and under simulated conditions (`ChannelAllocationTest`); a reliable message allocates the copy of its bytes; a connection preallocates 42 KB, a session 79 KB.
- Tests: `ReliableChannelTest`, `UnreliableChannelTest`, `FragmentationTest`, `ChannelConditionsTest` (a server and three clients under the conditions of the integration test, three seeds, every reliable message once and in order both ways), `ChannelAllocationTest`, and the unit tests `EntriesTest`, `ReliableSenderTest`, `ReliableReceiverTest`, `UnreliableSenderTest`, `UnreliableReceiverTest`, `DataEntriesTest`; no new JDK API, so the device test `NetworkTest` is unchanged (its joins run the new sending path on API 21).

Batch 5 (2026-11-30), players, properties and administration, with the example `LobbyExample` and its API-index row. The signatures and details this page leaves to the batch follow [`ADR-0108`](../decisions/0108-network-players-properties-and-administration.md) (owner answers and delegation of the batch):

- Channels: a reliable message whose first byte is below `32` is a session message (`0` joined, `1` left, `2` renamed, `3` property set, `4` property removed, `5` server renamed, `6` name refused, `7` property refused, `8` name request, `9` property request; the next ones for the chat), an empty message or one from `32` up a game message passed whole to the game listener, so that both share one order; the round trips travel once per second on the unreliable stream `255`, reserved for the session (the game keeps `0` to `254`). A session message that is malformed, of a kind the receiver does not take, or that does not match the list of a client ends the connection with `PROTOCOL_ERROR`.
- `PlayerList` (read-only view ordered by id: `size`, `get`, `find`, `has`) and `PlayerInfo` (id, name, host flag, round trip, properties in the order their keys were first set), owned by the session and updated in place, read without allocation; a player who left keeps its last values. `PlayerListener` with default methods `onPlayerJoined`, `onPlayerLeft` (reason and text), `onPlayerRenamed` (previous name), `onPropertyChanged` (previous value), and on the client `onNameRefused` and `onPropertyRefused`; `getPlayers`, `addPlayerListener` and `removePlayerListener` on both sessions. Each event from the network is delivered right after its message is applied, those of a server call during the call; a client that joins first receives a joined event for each player already there, itself last; a client whose connection ends receives a left event for each player with the reason of the end, then its `DISCONNECTED` change.
- Host flag: the players joining through a transport added with `NetworkServer.addHostTransport`; nothing a client sends gives it.
- Administration: `kick(playerId, text)` (`DISCONNECT` `KICKED` with the text to the player, the left event with the text everywhere), `setJoinable`, `setServerName` (sent to every client and to the later acceptances, `NetworkClient.getServerName()` following it), `setProperty` and `removeProperty` (applied at once, nothing when nothing changes, not validated); `close()` reports every player left with `SERVER_SHUTDOWN`.
- Requests: `requestName(name)` checked like the name of a join (`NAME_INVALID`, `NAME_TAKEN`, the current name changing nothing); `requestProperty(key, value)` (`null` removes) checked at the call for the rules, ignored when it changes nothing, refused with an empty text beyond 16 properties, otherwise asked to the `PropertyValidator` (`null` accepts, a text of at most 128 characters refuses); an accepted request reaches every peer, a refusal the requester alone.
- Round trips: the smoothed round trip of each connection rounded to whole microseconds, set in the server's list and broadcast as a count and the id and value of each player; a client ignores unknown ids; the new client receives the current values in its joined messages.
- Allocation: the broadcasts and their reading allocate nothing (`SessionAllocationTest` and `ChannelAllocationTest` include them now); a server preallocates 8 KiB of session writer and 641 bytes of round-trip writer, a client 8 KiB of request writer; joins, leaves, changes, requests and player events allocate.
- Tests: `PlayerInfoTest`, `PlayerSessionTest`, `PlayerRequestTest`, `PlayerProtocolTest`, `PlayerConditionsTest` (a server and three clients under the conditions of the integration test, three seeds: the same lists, server names and events in the same order on every peer), `LobbyExampleTest`, and the tests of batches 3 and 4 adapted to the session messages; no new JDK API, so the device test `NetworkTest` is unchanged (its joins carry the player list on API 21).

Batch 6 (2026-11-30), chat and game messages, with the example `ChatExample` and its API-index row. The signatures and details this page leaves to the batch follow [`ADR-0109`](../decisions/0109-network-chat-and-game-messages.md) (owner answers and delegation of the batch):

- Game message types: `MessageType<T>` (a record of a registry id, a `Delivery` and a `MessageCodec<T>`, found by equality) registered with `ServerConfig.withMessageTypes(...)` and `ClientConfig.withMessageTypes(...)` in the same order on both sides, at most 16,352 reliable and 255 unreliable types, each id once; `isRegistered(type)` and `getContentHash()` on both configurations. Content hash: the 32-bit FNV-1a of each type in order (the UTF-8 bytes of its id, a `0` byte, the position of its delivery), then of the 4 big-endian bytes of the extra content hash; without type, the hash of batch 3.
- Wire: each delivery numbers its types from `0` (their rank); a reliable game message starts with the varint of its rank plus 32 (1 byte for 96 types, 2 beyond), an unreliable type is the stream of its rank, without type byte, so that each type is sequenced alone. Limits on what the codec writes: at most 65,536 bytes reliable (the channel carries 65,538 with the code), at most the datagram size of each target less 27 bytes unreliable (1,173 at 1,200, 485 at 512); too large is an `IllegalArgumentException` at sending, a broadcast checking every target before it queues anything.
- Sending and receiving: server `send(playerId, type, message)`, `sendToAll(type, message)`, `sendToAllExcept(playerId, type, message)`, client `send(type, message)`, the codec writing once per call; `addMessageListener` and `removeMessageListener` on both sessions, several listeners per type in registration order, the codec reading once per listener (no unchecked cast), a type without listener not read, nothing more delivered once a listener closed the session or ended the connection of the sender. An empty or unknown game message, a reading that failed or left bytes, or a reliable one over 65,536 bytes ends the connection with `PROTOCOL_ERROR`. The byte API stays package-private, reached by the tests through `ByteChannels`; the access of `multiplayer` to its fragmented snapshots is `OQ-183`.
- Chat: `ChatMessage` (sender id and name when relayed, target `ChatMessage.EVERYONE` or a player id, text of 1 to 256 UTF-16 code units without control character or unpaired surrogate, server tick of the relay), `ChatListener` (`onChat`, and on a client the default `onChatLimited(targetId, text)`), `ChatFilter` (the text to relay or `null`); `sendChat(targetId, text)` on both sessions (the server's not filtered nor limited, sender `0` with the server name), `setChatFilter` on the server. Session kinds `10` chat request, `11` chat, `12` chat limited. The server checks the token bucket of the player (5 s of credit, 1 s per message, measured at the packets that carry the requests), then the target (a missing player drops the message silently), then the filter (an invalid text returned is an `IllegalStateException` from `update()`); a message to everyone reaches every client, a private one its target and its sender, the sender receiving its own message as relayed; the server listeners see every relayed message; chat events share the order of the player events.
- Structure: the join handling of `NetworkServer` moved to the package-private `ServerJoins`, the client's event queue to `ClientPlayers`, the byte hooks and the server's token constructor to the tests (checkstyle fan-out, Sonar S1448, S6539, S1820); package-private `GameMessages`, `MessageTypes`, `MessageBinding`, `ServerChat`, `ClientChat`, `ChatEvent`.
- Allocation: unreliable game messages whose codec reuses its instance allocate nothing in steady state, relayed by a server listener included (`MessageAllocationTest`); a session preallocates a 65,538-byte writer of game messages; chat and reliable messages allocate.
- Tests: `MessageTypeTest`, `GameMessageTest`, `ChatTest`, `MessageConditionsTest` (a server and three clients under the conditions of the integration test, three seeds: every reliable message once and in order both ways, fragmented ones included, unreliable messages never older than the last of their type, the same chat on every peer), `MessageAllocationTest`, `ChatExampleTest`; no new JDK API, so the device test `NetworkTest` is unchanged.

Batch 7 (2026-12-01), server information, LAN discovery and the Android multicast lock capability, with the example `DiscoveryExample` and its API-index row. The signatures and details this page leaves to the batch follow [`ADR-0110`](../decisions/0110-network-server-information-lan-discovery-and-multicast-lock.md) (taken on the agent's recommendation while the owner was unavailable, owner instruction of 2026-11-30):

- `ServerInfo` (public, immutable, created from an answer): the address the answer came from, server name, game id and version, content hash, protocol version, players (the host's own included), maximum, joinable, round trip in seconds, `isCompatible(ClientConfig)` (same protocol, game id, game version and content hash), value equality.
- `Discovery(Transport, Clock)`, owning its transport and driven by `update()`: `start()` (1 s) or `start(seconds)` in `[0.1, 10]` s, then targets added to the running search, `broadcast(port)` (`255.255.255.255`) and `query(address)` (a known server or a subnet broadcast address), at most 64; a request at once to each target, then every 0.5 s until the end; `getServers()` a read-only list in the order of the first answers, a later answer of an address replacing its earlier one at the same place, at most 256 servers; `isSearching()`, `getDrops(DropCause)`, `close()`. An idle discovery allocates nothing.
- Transport: `UdpTransport.openBroadcast()` (an ephemeral port of the wildcard address with `SO_BROADCAST`) is the only UDP transport allowed to broadcast, the others set it off, so that a server does not answer a spoofed broadcast address where the system enforces the option (Linux, macOS, Android; not Windows from a dual-stack socket, where the padding and the rate limit bound the answers); `LoopbackNetwork` delivers `255.255.255.255` to the transport bound to its port.
- Wire: `INFO_REQUEST` with the frozen prefix of a connect request (protocol version, nonce), padded to 512 bytes, its sequence numbering the requests of a search; `INFO_RESPONSE` echoing the nonce and acknowledging that sequence, with a layout frozen for every protocol version (nonce, protocol version, server name, game id, game version, content hash, players, maximum, joinable; a later version appends, a reader ignores the rest), at most 182 bytes, so that a game id has at most 64 characters (`ServerConfig.MAX_GAME_ID_LENGTH`). A request of another protocol version is answered with this layout sealed with its version.
- Server: answers any sender through the transport the request came from; a request under 512 bytes or with a wrong prefix is `MALFORMED`, with a token `TOKEN`; at most one answer per address every 0.1 s over at most 256 addresses kept, the excess dropped as the new `DropCause.LIMIT`. A discovery drops an answer of another search or to no request of the search (`TOKEN`), another type or after the end (`UNEXPECTED`), out of the rules (`MALFORMED`) or beyond 256 servers (`LIMIT`).
- Android: the capability `MulticastLock` of `platform-api` (`acquire`, `release`, `isHeld`, not counted), looked up with `platform.getCapability(MulticastLock.class)` (`null` on the desktop); `AndroidMulticastLock` in the new Android library module `android/platform-android` wraps a not reference-counted `WifiManager.MulticastLock` of the application context and declares `CHANGE_WIFI_MULTICAST_STATE`; the game holds it while it hosts (`OQ-184`). The module's lint runs through `:api-lint:lintDebug`; the verification application depends on it.
- Tests: `ServerInfoTest`, `DiscoveryTest` (with the fake LAN `FakeLan` of several hosts), `DiscoveryUdpTest` (queries on `127.0.0.1`; the real broadcast tagged `platform`), `PacketCodecTest`, `SessionConfigTest` and `LoopbackNetworkTest` extended, `MulticastLockContract` and `FakeMulticastLock` in the `platform-api` test JAR, `DiscoveryExampleTest`; device tests `NetworkTest` extended with discoveries over loopback, over UDP on `127.0.0.1` and through a real broadcast, and `MulticastLockTest` (their logic for the network run on the JVM with a temporary JUnit 5 copy).

## Lifecycle and concurrency

The game creates a session, configures listeners, calls `update()` once per step on the runtime thread, and closes it (`close()` sends `DISCONNECT` or `SERVER_SHUTDOWN` and releases the socket; idempotent). A session typically lives in the scene-flow context so that a lobby scene and a level scene share it (ADR-0036). Listeners run during `update()`; registering a listener during a dispatch takes effect after it (ADR-0018). The session is not thread-safe.

## Units and Android/DEX compatibility

Seconds for every duration, bytes for sizes, ticks as `int`. JDK APIs: `java.nio.channels.DatagramChannel`, `java.net.InetSocketAddress`, `java.util.zip.CRC32`, `java.security.SecureRandom`, `java.nio.charset.StandardCharsets` (API 19), `javax.crypto.Mac` with `HmacSHA256` for the cookies of a join (ADR-0474). All are at API 21 without desugaring; `CRC32` and the UTF-8 strings run on API 21 in the device test `NetworkTest` (batch 1), the `DatagramChannel` calls, `InetAddress.getByAddress` and the `Buffer` methods of the transports too (batch 2), and `SecureRandom` with the sessions (batch 3); the broadcast of discovery (`socket().setBroadcast`, API 1, from the wildcard address) and the Wi-Fi multicast lock (`WifiManager.MulticastLock`, API 4) run on API 21 in the device tests `NetworkTest` and `MulticastLockTest` (batch 7, ADR-0044, [`../android-compatibility.md`](../android-compatibility.md)); a hosting device holds the lock, which needs `android.permission.CHANGE_WIFI_MULTICAST_STATE` (declared by `platform-android`). The game declares `android.permission.INTERNET`; network calls must not run on the Android main thread (the runtime thread is the render thread there). No `java.util.function`, `Optional` or streams (ADR-0037).

## Dependencies

`network` on `core` only. Forbidden: `ecs`, `runtime`, any platform, render or input module; a third-party networking library (none needed; any later one needs its register entry, ADR-0032).

## Tests

- Unit tests: writer and reader (every type, limits, read past the end), checksum with another protocol id or version, sequence wrap-around, ack bits, reliable ordering, resend interval, window and overflow, fragmentation and reassembly with missing fragments, each reject reason in order, name rules, property limits, timeouts and keepalive with a controllable time, chat filter and rate limit, statistics.
- Contract tests (`network` test JAR, ADR-0045): one transport suite run on `LoopbackNetwork` and on `UdpTransport` bound to the local loopback address.
- Integration tests: a server and three clients over loopback with `ConditionedTransport` (latency 0.1 s, jitter 0.02 s, loss 0.1, duplication 0.05, reordering 0.05, fixed seed): every reliable message delivered once and in order, identical player lists, chat delivered, disconnect and timeout detected.
- Platform tests: two processes over UDP on a real network, kept apart from the headless suite; Android device test with the multicast lock.

2026-12-22, review ([ADR-0466](../decisions/0466-what-a-peer-can-make-a-server-do.md)):
- A join: the player exists on the server once its client answered the acceptance, one server update after `onConnected`; a game sends to a player from `onPlayerJoined`.
- Limits: 2 s to answer an acceptance; 32 name and property requests in a row then 16 per second per player (`ServerConfig.withRequestLimit`, `RejectReason.RATE_LIMITED`); 256 refusals remembered; 2,048 datagrams per transport and update; 100 dropped datagrams per UDP poll; 64 TCP connections, the oldest that never sent a datagram giving its place; port 0 refused.
- API: `NetworkClient.disconnect()`, `addConnectionListener`; `ServerConfig.toClient`; `NetworkConditions.PERFECT` with its `with` methods; `NetWriter.writeBytes`, `copyTo`, `varIntBytes`, `NetReader.readBytes`, `skip`; `getMaxUnreliableSize` and `getMessageTypeCount` removed.
- Tests: `HostilePeerTest`, `StreamTransportTest`, `UdpTransportTest.testPollBounded`, `TransportContract`.

2026-12-23, follow-up of the review ([ADR-0474](../decisions/0474-joins-challenged-with-a-cookie-and-one-address-per-stream-peer.md), owner answers to `OQ-284` and `OQ-320`):
- The protocol is version 2: a request is answered by a challenge first, and a spoofed address holds no slot. A join takes one more round trip; peers of versions 1 and 2 refuse each other (`PROTOCOL_MISMATCH`).
- `StreamTransport`: a second connection announcing the address of a live one is closed; the datagrams of a connection refused when it is finished (Windows) count in `getSendFailures()`, as those of one refused at once.
- `ContentHash` is public, to compute the extra content hash of a game.
- JDK APIs: `javax.crypto.Mac` (`HmacSHA256`) and `SecretKeySpec`.
- Tests: `JoinCookiesTest`, `JoinChallengeTest`, `HostilePeerTest.testSpoofedJoinsHoldNoSlot`, `StreamTransportTest.testAnnouncedAddressHeld`, `testAnnouncedAddressReleased`, `testOpenedByBoth` and `testSendToClosedPort`, `ContentHashTest`.
- Editor impact: the desktop editor attaches to a game over these sessions, so both are built at the same engine revision.

2026-12-23, follow-up of the review ([ADR-0485](../decisions/0485-one-clock-one-read-of-an-entry-and-the-levels-in-a-package-of-composition.md), owner answer to `OQ-319`): `NetworkTime` is removed for the `Clock` of `core`, which the loop reads too; the contract is the same, and a game gives the clock of its loop as it is. Editor impact: `GameAttachment` takes a `Clock`.

## Acceptance criteria

- [x] `REQ-NET-015` verified, and `REQ-NET-003` for the header, checksum, sequences, acks and malformed packets (batch 1).
- [x] `REQ-NET-002` verified (batch 2).
- [x] `REQ-NET-003` token and address checks, `REQ-NET-005`, `REQ-NET-006`, `REQ-NET-012` and `REQ-NET-014` verified (batch 3).
- [x] `REQ-NET-004` and `REQ-NET-016` verified (batch 4; `REQ-NET-016` with the wire path of batch 1, the transports of batch 2 and the sessions of batch 3).
- [x] `REQ-NET-007` to `REQ-NET-009` verified (batch 5).
- [x] `REQ-NET-010` and `REQ-NET-011` verified (batch 6).
- [x] `REQ-NET-001` (the sessions and a host on two transports with batch 3, the players and the host flag with batch 5, the chat and the game messages of a host and two clients with batch 6, the discovery of a host with batch 7), `REQ-NET-013` (batch 7) and `REQ-NET-017` (the transports and the time source with batch 2, the sessions with batch 3, the channels and the players with batches 4 and 5, the game messages and the chat with batch 6, the discovery with batch 7) verified.
- [x] Automated tests added and passing; complete Javadoc (units, thread, limits) (the wire encoding, batch 1, the transports, batch 2, the sessions, batch 3, the channels, batch 4, the players, batch 5, the chat and game messages, batch 6, the information and the discovery, batch 7).
- [x] Headless example (host and two clients, players and chat) and `api-index.md` entry: `ChatExample` and the chat and game messages row (batch 6); the wire-encoding example `MoveOrderExample` and its row exist, batch 1; the transport example `PingExample` and its row, batch 2; the session example `JoinExample` and its row, batch 3; the lobby example `LobbyExample` and its row, batch 5; the discovery example `DiscoveryExample` and its row, batch 7.
- [x] No forbidden coupling; Android/DEX compatibility of the socket APIs verified (the wire code path runs on API 21 in `NetworkTest`, batch 1; the UDP, loopback and conditioned transports, batch 2; `SecureRandom` and the sessions, batch 3; the broadcast and the multicast lock, batch 7, `NetworkTest` and `MulticastLockTest`).

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 230
phase: 5
modules: `network`
requirements: REQ-NET-*
batches: 7
done: 1 (2026-11-30, ADR-0100), 2 (2026-11-30, ADR-0101), 3 (2026-11-30, ADR-0103), 4 (2026-11-30, ADR-0106), 5 (2026-11-30, ADR-0108), 6 (2026-11-30, ADR-0109), 7 (2026-12-01, ADR-0110)
remaining: none
-->
