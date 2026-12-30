# Network: sessions, players, chat and messages

A game hosts a session or runs a dedicated server; players join it by address with a name, are listed, chat, and exchange the messages of the game over UDP. The replication of objects is in [`multiplayer.md`](multiplayer.md), the requests to web servers in [`web-requests.md`](web-requests.md); a card game or a turn-based one needs this module only.

- State: Available
- Modules: `network`, `platform-api` and `platform-android` (the multicast lock)
- Requirements: `REQ-NET-001` to `REQ-NET-018`, `REQ-NET-021`, `REQ-NET-022`
- Decision records (the reasons, opened by number): ADR-0018, ADR-0020, ADR-0038, ADR-0039, ADR-0100, ADR-0101, ADR-0103, ADR-0106, ADR-0108, ADR-0109, ADR-0110, ADR-0115, ADR-0117, ADR-0400, ADR-0466, ADR-0474, ADR-0485, ADR-0520, ADR-0580, ADR-0613, ADR-0621

## What it does

- `NetworkServer` and `NetworkClient`: join with checks and reasons, liveness, leaving, statistics.
- The same list of players on every peer, with properties, and an administration for the server.
- A chat with a filter and a limit, and typed messages, reliable or not.
- The discovery of the servers of a local network.
- Transports over UDP, TCP, WebSocket and in the process, and a wrapper that simulates a bad network from a seed.
- An optional wrapper that encrypts a session over any of them, and lets a player know the host.

## Rules

Durations are in seconds. Everything runs on the runtime thread: the game calls `update()` once per step on each session, which polls, calls the listeners and sends what is due. No thread is started, nothing blocks. The time is a `Clock` of `core`, which may be that of the loop.

### Transports

- `UdpTransport`: a non-blocking `DatagramChannel`, IPv4 and IPv6 literals only, without a lookup of names. Default port 19880, `[1024, 65535]`; a client binds an ephemeral port. A datagram has at most 1,200 bytes by default, `[512, 1472]`.
- `LoopbackNetwork` links transports in the process, delivered at the next poll in the order sent.
- `StreamTransport` carries the same datagrams over TCP, each framed by its length on two bytes, for a link that forwards TCP only (`adb forward`). The opening side announces the port it listens on; an answer uses the connection the peer opened. At most 64 connections, the oldest that never sent a datagram giving its place, and one connection per announced address. A server takes it beside UDP with `addTransport`.
- `WebSocketServerTransport` and `WebSocketTransport` carry them over WebSocket, one binary message each, for a player in a web page or an encrypted link. The server, on the desktop or on Android, opens the first with `open`, or with `openSecure` and its certificate, beside UDP with `addTransport`. The client gives the URL of the server to the second, over the `WebSockets` of its platform ([`web-requests.md`](web-requests.md)), and joins `WebSocketTransport.SERVER`.
  - A page read over `https://` joins `wss://` only, but on its own computer: the server has a certificate the browser accepts, or stands behind a proxy or a tunnel that has one. The clients then all have the host of the proxy, each its port.
  - The server looks for new connections every 50 ms and has 64 at most, the oldest that never sent a datagram giving its place. A request has 10 s, a silent client 60 s; a request that is no WebSocket gets the status `426`. When 64 KiB wait for a client, a datagram is counted in `getSendFailures`.
  - The first datagram of a client opens its connection, 32 waiting meanwhile; a connection lost is opened again by a datagram sent 1 s later or more. A lost packet delays those behind it.
- `ConditionedTransport` applies `NetworkConditions` to what another transport receives: latency, jitter, and the ratios of loss, duplication and reordering, the same for the same seed and times. The jitter alone never reorders. `NetworkConditions.PERFECT` changes nothing.
- `send` refuses an oversized datagram; one received is dropped and counted (`getOversizedDrops`), as is one the system refuses to send (`getSendFailures`). A socket that cannot open or fails is a `NetworkException`. An update handles at most 2,048 datagrams per transport; a datagram from the port 0 is dropped.
- `NetAddress.parse(literal, port)` refuses a host name, a leading zero in IPv4, and brackets or a zone in IPv6. An IPv4-mapped address becomes IPv4.

### Encryption

- `SecureServerTransport` and `SecureTransport` wrap the transport of the server and the one of a client, and the session runs over them unchanged. Both sides have it or the join gives up: a server that encrypts does not hear a client that does not, nor the reverse. Without them, a session over UDP or TCP is readable and can be changed on the way.
- **What is protected**: everything of the session, from the join on, is encrypted and authenticated with keys made for it: names, authentication data, chat, messages, replication. A datagram changed, forged or sent a second time is dropped and counted (`getDrops`). Who steals the key of the host later cannot read the sessions of before.
- **What is not**: who listens sees the addresses, and the size and the time of each datagram, and who holds the way can still cut it. The information of a server (`Discovery`) is in the clear and can be forged. The host reads everything, being the server, and is told who a player is by its `Authenticator` only.
- **Which host**: a host has a `HostKey`, generated once, saved with `encode()` in the private files of the game, and proves to each client that it holds it. The game tells through a `HostVerifier` whether its fingerprint is the wanted one, before anything of the session is sent.
  - The fingerprint came with the address, in an invitation or in the game for its own server: `HostVerifier.trusting(fingerprint)`. Nobody can stand in for the host.
  - The server was found on the network: the game refuses, shows the fingerprint, and joins again once the player accepted it; it keeps the fingerprint to ask nothing the next times, and to warn when it changes. The first time relies on the player comparing it with the one the host shows.
  - A verifier that accepts every host keeps out who listens, not who answers in the place of the host.
- A refused host leaves the client `CONNECTING` until its timeout: the game looks at `SecureTransport.getState()` while it joins, and calls `disconnect()` on `REFUSED`. The verifier is asked again when the client joins 1 s later or more.
- The maximum payload is 29 bytes under the one of the transport wrapped, which has 541 at least: 1,171 bytes by default, so an unreliable message has 1,144. The join takes two exchanges more.
- The keys serve for the whole session. When the server was silent for 3 s, the client asks a new handshake, which a server started again answers, the verifier being asked again; a server that was only late does not, and the session goes on.
- Once a client used its session, no handshake from its address replaces it until it was silent for 70 s, so that someone on the way cannot take its place and read what the server sends. A client started again on the same port waits until then: it opens a free port (`UdpTransport.EPHEMERAL_PORT`).
- The server keeps nothing of an address before it sent a cookie back, computes one handshake per 50 ms at most, and knows 256 clients at most: one silent for 70 s is forgotten, one that did not go on after its handshake gives its place after 2 s when there is none left.
- A `ConditionedTransport` goes below the encryption, never above it. A page of a browser has not these transports, and joins over `wss://`.

```mermaid
sequenceDiagram
  participant C as SecureTransport
  participant S as SecureServerTransport
  C->>S: HELLO (session number, key of the session), padded to 256 bytes
  S-->>C: RETRY (cookie), nothing kept
  C->>S: HELLO with the cookie
  S-->>C: ANSWER (key of the session, key of the host encrypted, proof)
  Note over C: HostVerifier: is this fingerprint the wanted one?
  C->>S: DATA: CONNECT_REQUEST encrypted, then the whole session
```

### Packets and wire encoding

- The header has 21 bytes, big-endian: a CRC32 over the protocol id `0x4C494F4E`, the protocol version `2` and the rest of the packet; the type; the 64-bit token of the session; the sequence and the acknowledged one (`uint16`); 32 bits of earlier acknowledgements. A sequence `a` is newer than `b` when `(a - b) & 0xFFFF` is in `[1, 32767]`.
- A packet that is cut, corrupted, foreign, malformed, repeated or that matches no connection is dropped and counted by `DropCause`; nothing is thrown into the game.
- `NetWriter` and `NetReader` work over an array allocated once: `byte`, `boolean`, `int`, `long`, `float` and `double` with their exact bits, variable-length integers (signed ones in zigzag), and UTF-8 strings with a maximum in characters.
- Reading is strict: a longer encoding than needed, another boolean than `0` or `1`, malformed UTF-8, a string over its maximum or a read past the end mark the reader failed. It then gives `0`, `false` or an empty string until the next load. A codec refuses its own values with `fail()`.
- A write that does not fit is an `IllegalArgumentException` and writes nothing.

### Channels

- Unreliable: sent once; a message older than the last delivered one of its type is dropped.
- Reliable: delivered once and in order; sent again at most every 0.1 s until acknowledged. At most 1,024 wait for their acknowledgement, 256 of them in flight; beyond, the connection ends with `OVERFLOW` at the next update. Each fragment of a message counts as one; a fragment out of order ends the connection with `PROTOCOL_ERROR`.
- A message longer than a datagram is cut into fragments. A connection keeps at most 4 partial unreliable messages, for 1 s.
- The size of the datagrams of a connection is that of the transport of the client.
- An empty packet is sent after 0.1 s without traffic.
- Messages leave at the end of the next `update()`, the unreliable ones first, in at most 32 packets that carry reliable messages per update and peer.

### Join

- `ClientConfig`: address of the server, name of the player, id (`namespace:name`, at most 64 characters) and version of the game; options: message types, extra content hash, authentication data of at most 512 bytes, timeout.
- The content hash is a 32-bit FNV-1a over the ids, deliveries and order of the message types, then the extra hash (`ContentHash` helps to compute one). `multiplayer` puts the hash of its schema there.
- The request is padded to the maximum datagram, sent every 0.5 s, and given up after the timeout with `TIMEOUT`. A request without a valid cookie is answered by a challenge, of which the server keeps nothing; the client sends the request again at once with the cookie, valid 5 to 10 s.
- The server then checks, in this order, and answers with the first failure: `PROTOCOL_MISMATCH`, `GAME_MISMATCH`, `CONTENT_MISMATCH`, `NOT_JOINABLE`, `SERVER_FULL`, `NAME_INVALID`, `NAME_TAKEN`, `AUTH_FAILED` (the `Authenticator` of the game, which accepts by default and may give a text).
- The acceptance gives the player id, the token, the tick, the step rate (60 by default, `[1, 1000]`), the snapshot interval and the name of the server.
- The player exists on the server once its client has answered the acceptance, within 2 s: one server update after `onConnected`. A game sends to a player from `onPlayerJoined`. Until then nothing else is sent to its address.
- A repeated request gets the same answer. An address has one connection; the last 256 refusals are remembered.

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
    C->>S: DATA with the token
    S-->>C: reliable: player list, player joined
  else refused
    S-->>C: CONNECT_REJECT (reason, text)
  end
```

### Liveness and leaving

- A connection ends after 10 s without a packet, `withTimeout` in `[1, 60]`.
- A leave sends `DISCONNECT` three times with its `DisconnectReason`: `QUIT`, `KICKED`, `SERVER_SHUTDOWN`, `TIMEOUT`, `OVERFLOW`, `PROTOCOL_ERROR`.
- A `ConnectionListener` hears `onConnecting`, `onConnected`, `onRejected` and `onDisconnected`. A client that left (`disconnect()`) may call `connect()` again.

### Players

- `PlayerInfo`: an id from `1`, never reused in a session (`0` is the server), a name, a host flag, the round trip and properties. `PlayerList` is the same on every peer, ordered by id, and updated in place.
- A name has 1 to 24 characters once trimmed, no control character, and is unique whatever the case.
- A server takes 16 players by default, the host included, `withMaxPlayers` in `[1, 64]`. The host is who joins through `addHostTransport`.
- A player has at most 16 properties: a key `[a-z][a-z0-9_-]*` of at most 32 characters, a value of at most 128. The server sets them with `setProperty`; a client asks with `requestProperty`, which the `PropertyValidator` may refuse with a text of at most 128 characters; a request that changes nothing is ignored, one above the 16 properties is refused with an empty text.
- `requestName` is checked like the name of a join. The requests of a player are limited to 32 in a row, then 16 per second (`withRequestLimit`, `[1, 256]` and `[1, 100]`); beyond, the request is refused to its sender alone, with `RATE_LIMITED` for a name.
- A `PlayerListener` hears a player joined, left with its reason, renamed, a property changed, and on a client its own request refused. A client that joins hears a joined event for each player there, itself last; one whose connection ends hears a left event for each player, then `onDisconnected`.
- The round trips reach every peer once per second.
- The server kicks with a text of at most 128 characters, opens and closes the join (`setJoinable`), and changes its name. Its `close()` tells every player `SERVER_SHUTDOWN`.

### Chat

- `sendChat(targetId, text)` to everyone (`ChatMessage.EVERYONE`) or to one player, a text of 1 to 256 characters without a control character. The server relays it with the id and the name of its sender; the sender receives its own message, and the listeners of the server hear every message relayed, a private one included. The request of a client to a player who is not there is dropped without notice; the same call on the server is an `IllegalArgumentException`.
- A `ChatFilter` may change the text, or drop it with `null`. A text it returns that is not valid is an `IllegalStateException`.
- A player may send 5 messages in a row, then one per second; an excess is dropped and its sender hears `onChatLimited`. The messages of the server have the sender `0`, no limit and no filter.

### Game messages

- A `MessageType` is a registry id, a `Delivery` and a `MessageCodec`, given with `withMessageTypes` in the same order on both sides: at most 16,352 reliable types and 255 unreliable ones.
- `RELIABLE`: at most 65,536 bytes. `UNRELIABLE`: one datagram, 1,173 bytes at the default size. `UNRELIABLE_FRAGMENTED`: at most 255 fragments and 65,536 bytes, lost whole with one fragment; `getMaxFragmentedSize(playerId, fragments)` tells what a player receives. A larger message is an `IllegalArgumentException` when it is sent, and a broadcast then sends nothing.
- A client sends to the server; the server to one player, to all, or to all but one. A `MessageListener` gets the id of the sender and the message. A type without a listener is not read.
- A message that the codec does not read whole, or of an unknown type, ends the connection with `PROTOCOL_ERROR`.

### Statistics

`ConnectionStats`: the round trip and the bytes per second, smoothed by 0.1; the loss over the last 64 packets; the packets dropped by cause; the messages sent again; the attempts to join; the silence of the peer (`getSilence()`), the seconds without a valid packet at the last update, near 0.1 s while it lives, to tell the players that someone does not answer before the timeout. The server counts apart what comes from an address without a connection (`getDrops`).

### Discovery

- `Discovery.start()` searches for 1 s by default, `[0.1, 10]` s; `broadcast(port)` asks the local network at `255.255.255.255`, `query(address)` a known server. A request goes at once, then every 0.5 s; at most 64 targets and 256 servers.
- `getServers()` gives a `ServerInfo` per address: name, game, versions, content hash, players, maximum, joinable, round trip; `isCompatible(config)` tells whether a join would pass these checks.
- A server answers any sender through the transport its request came from, in a layout that every protocol version keeps, at most once every 0.1 s per address, over 256 addresses at a time; the rest is dropped as `DropCause.LIMIT`.
- Only `UdpTransport.openBroadcast()` may broadcast.

In the showcase, a match of Windfall Ridge is encrypted: the host makes its key for the time the game runs, the guest accepts it, and both show the first characters of its fingerprint, which the players compare.

## API

Signatures: [`lionengine-network.txt`](../agent-pack/api/lionengine-network.txt).

| Types | Example |
|---|---|
| `NetworkServer`, `ServerConfig`, `NetworkClient`, `ClientConfig`, `Authenticator`, `ConnectionListener`, `ConnectionStats` | `JoinExample` |
| `PlayerList`, `PlayerInfo`, `PlayerListener`, `PropertyValidator` | `LobbyExample` |
| `ChatMessage`, `ChatListener`, `ChatFilter`, `MessageType`, `MessageCodec`, `MessageListener`, `Delivery` | `ChatExample` |
| `NetWriter`, `NetReader` | `MoveOrderExample` |
| `Transport`, `UdpTransport`, `LoopbackNetwork`, `ConditionedTransport`, `NetworkConditions`, `NetAddress` | `PingExample` |
| `StreamTransport` | `StreamTransportExample` |
| `WebSocketServerTransport`, `WebSocketTransport` | `WebSocketSessionExample` |
| `SecureServerTransport`, `SecureTransport`, `SecureState`, `HostKey`, `HostVerifier` | `SecureSessionExample` |
| `Discovery`, `ServerInfo` | `DiscoveryExample` |

## Files and formats

No file of the engine; a game that hosts encrypted sessions saves its `HostKey`: a byte `1`, the public key (65 bytes), then the private key in PKCS #8. The layouts of the wire, which the classes named document byte by byte:

- `PacketHeader`: the header, then the content. `Entries`: a `DATA` packet holds entries one after another, each with a tag, `0` reliable (id, length, bytes), `1` unreliable (stream, sequence, length, bytes), `2` and `3` their fragments, with an index and a count.
- `SessionMessages`: a reliable message whose first byte is under `32` is of the session; a game message starts with the rank of its type plus `32`. An unreliable type is the stream of its rank; the stream `255` carries the round trips.
- `JoinRequest`: a connect request and an information request start with the protocol version and a nonce of 64 bits, a prefix that no later version changes, so that a peer of another version gets `PROTOCOL_MISMATCH` or the information. A request under 512 bytes is dropped, and every answer is smaller than its request.

- `Wire`: a datagram of an encrypted link has its kind in its fifth byte, where a packet has its type. The messages of the handshake start with `LNS1`, their kind (`64` to `66`) and the number of the session (64 bits), and hold those of `Noise_NX_P256_AESGCM_SHA256` ([Noise Protocol Framework](https://noiseprotocol.org/noise.html), revision 34), with the prologue `LionEngine secure transport 1` and this number, and without content. An encrypted datagram has the low 32 bits of the number of the session, the kind `67`, its own number (64 bits), then its bytes in AES-256-GCM and their tag (16 bytes).

## Lifecycle and threads

- A session owns its transports. `close()` tells the peers and releases the sockets; a second close does nothing. A session usually lives in the context of the scene flow, so that a lobby and a level share it.
- A listener registered during a dispatch is called from the next one.
- In steady state the unreliable traffic allocates nothing in the engine; on UDP, the JDK allocates an address when the sender changes; over WebSocket, a client allocates the array of each datagram received, and the encryption its own; `SecureTransport` allocates nothing itself, and the platform about 1 KB per datagram encrypted or decrypted. A join, a reliable message, a chat and an event may allocate.
- `network` depends on `core` only.

## Platforms

- Android: the game declares `android.permission.INTERNET`. A device that hosts holds the capability `MulticastLock` of `platform-api`, `null` on the desktop, for its server to be found; the `Host` of `multiplayer` does it, a game with `network` alone does it itself. `platform-android` declares `CHANGE_WIFI_MULTICAST_STATE`.
- A web page joins over WebSocket and cannot host. Its session stops with its updates while it is hidden, and may end by its timeout.
- The algorithms of the encryption are in every Java 21 and in Android 8. The first handshake may take some hundreds of milliseconds, while the platform loads them: `HostKey.generate()` or `decode()` called while the game loads does it before.
- The runtime thread is not the main thread of Android, where the system refuses network calls.

## Editor impact

No file format, no parameter schema and no view. The editor attaches to a running game over these sessions ([`editor-attachment.md`](editor-attachment.md)), so both are built at the same revision of the engine.

## Tests

- `TransportContract`, in the test JAR, on the transports that name their peers by address; `UdpTransportTest`, `StreamTransportTest`, `WebSocketTransportTest` (sessions plain and encrypted, refusals, faults, bounds), `ConditionedTransportTest`, `NetAddressTest`.
- `HandshakeTest` (the messages of another implementation of Noise, byte for byte, and every part changed), `SecureTransportTest` (sessions on good and bad networks and over UDP, nothing readable on the way, an impostor, copies, forged and malformed datagrams, a server started again, an address taken by another, bounds), `HostKeyTest`, `ReplayWindowTest`.
- `NetWriterTest`, `NetReaderTest`, `PacketCodecTest`, `SequencesTest`, `AckWindowTest`: the encoding and every malformed form.
- `NetworkJoinTest`, `JoinChallengeTest`, `JoinCookiesTest`, `NetworkLivenessTest`, `NetworkChecksTest`, `HostilePeerTest`: the join, the refusals in their order, what a hostile peer cannot do.
- `ReliableChannelTest`, `UnreliableChannelTest`, `FragmentationTest`, `FragmentedMessageTest`, `PlayerSessionTest`, `PlayerRequestTest`, `PlayerProtocolTest`, `ChatTest`, `GameMessageTest`, `MessageTypeTest`, `DiscoveryTest`.
- `SessionConditionsTest`, `ChannelConditionsTest`, `PlayerConditionsTest`, `MessageConditionsTest`: a server and three clients on a bad network, on fixed seeds.
- `NetworkAllocationTest`, `TransportAllocationTest`, `SessionAllocationTest`, `ChannelAllocationTest`, `MessageAllocationTest`.
- `DiscoveryUdpTest`, the real broadcast under the tag `platform`; `NetworkTest` and `MulticastLockTest` of the Android verification job.

## Not done

- Encryption is a choice of the game: a server does not tell in its `ServerInfo` that it encrypts.
- The encryption over UDP and TCP is not verified on iOS. A player has no key: the `Authenticator` alone tells who they are.
- No NAT traversal, relay, matchmaking or list of servers on the internet, no host name.
- No migration of the host, no return to the same slot, no voice.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 230
-->
