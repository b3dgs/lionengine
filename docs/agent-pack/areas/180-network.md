# Network

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Write and read the values of a game message on the wire

- Module: `network`
- Types: `NetWriter`, `NetReader`
- Example: `MoveOrderExample`
- Since: 11.0.0

Big-endian; varints (one byte up to 127, zigzag for signed values), exact `float` and `double` bits, UTF-8 strings with a maximum in UTF-16 code units per call; a write that does not fit throws `IllegalArgumentException`; a malformed read never throws: the reader fails, later reads return `0`, `false` or `""`, and the caller drops the message when `hasFailed()`; a codec calls `fail()` for a value out of its range and checks a count before using it; runtime thread (`features/network.md`, ADR-0100)

## Send and receive datagrams over UDP, in process or with simulated lag and loss

- Module: `network`, `core` (tests: the test JAR of `network`)
- Types: `Transport`, `UdpTransport`, `LoopbackNetwork`, `ConditionedTransport`, `NetworkConditions`, `NetAddress`, `Clock`
- Example: `PingExample`
- Since: 11.0.0

`UdpTransport.open(UdpTransport.DEFAULT_PORT)` for a server (19880), `UdpTransport.open(UdpTransport.EPHEMERAL_PORT)` for a client, or `new LoopbackNetwork().open(port)` in process (host `100::`, delivered at the next poll); `transport.send(writer, NetAddress.parse("192.0.2.1", 19880))` (IP literals only, no lookup; `IllegalArgumentException` above `getMaxPayload()`, 1,200 by default, `[512, 1472]`); `NetAddress sender = transport.poll(reader)` until `null`, once per step, the reader at least the maximum payload; a larger received datagram is dropped and counted, a refused send counted, a socket failure a `NetworkException`; `new ConditionedTransport(transport, conditions, time)`, `conditions` from `NetworkConditions.PERFECT` with `withLatency(latency, jitter)`, `withLoss`, `withDuplication`, `withReordering`, `withSeed`, delays what it receives (wrap each end), the same for a seed and a time sequence; `Clock` of `core` in nanoseconds (`System::nanoTime`, or the clock of the loop; tests: `ControllableNetworkTime`, suite `TransportContract`); runtime thread; no allocation in steady state (`features/network.md`, ADR-0101, ADR-0485)

## Carry the datagrams of a session over TCP, for a device reached through `adb forward`

- Module: `network`
- Types: `StreamTransport`, `NetworkServer`, `NetworkClient`
- Example: `StreamTransportExample`
- Since: 11.0.0

`StreamTransport.open(NetAddress.parse("127.0.0.1", 19890), UdpTransport.DEFAULT_MAX_PAYLOAD)` listens (or `open(port, maxPayload)` on every interface); `server.addTransport(tcp)` beside the UDP transport of the server; a client opens its own `StreamTransport` and joins the address of the server's; datagrams framed by their length, at most 64 connections (an idle one gives its place, ADR-0466), one per peer address (a second one announcing the address of a live one is closed, ADR-0474), the answer through the connection the peer opened; the protocol of `network` unchanged; runtime thread, nothing blocks (`features/network.md`, ADR-0400)

## Host a network session and join it by address and name; refusals, leaving and connection statistics

- Module: `network`
- Types: `NetworkServer`, `NetworkClient`, `ServerConfig`, `ClientConfig`, `ConnectionListener`, `ConnectionState`, `RejectReason`, `DisconnectReason`, `Authenticator`, `ConnectionStats`, `ContentHash`, `DropCause`
- Example: `JoinExample`
- Since: 11.0.0

`new NetworkServer(new ServerConfig("My server", "mygame:arena", 1).withMaxPlayers(8), UdpTransport.open(UdpTransport.DEFAULT_PORT), System::nanoTime)`; a host adds the loopback transport of its own client with `server.addHostTransport(loopback.open(UdpTransport.DEFAULT_PORT))` (its player gets the host flag; `addTransport` for another socket); `new NetworkClient(new ClientConfig(NetAddress.parse("192.0.2.1", 19880), "Ann", "mygame:arena", 1), UdpTransport.open(UdpTransport.EPHEMERAL_PORT), System::nanoTime)`, `addConnectionListener(new ConnectionListener() { ... })`, override only what is needed (`onConnecting()`, `onConnected()`, `onRejected(reason, text)`, `onDisconnected(reason, text)`), then `connect()`; `disconnect()` leaves and lets `connect()` join again; the player exists on the server one update after its client is connected, so send to it from `onPlayerJoined` (ADR-0466); `update()` once per step on every session, `close()` to leave or stop; the server checks in the order of `RejectReason` (`setJoinable`, `setAuthenticator` returning `null` or a refusal text of at most 128 characters), refusals and acceptances repeated for a repeated request; a join first answers a challenge by itself, one more round trip, and an engine revision before protocol version 2 is refused (`PROTOCOL_MISMATCH`, ADR-0474); a hash of your data files made with `new ContentHash()` (`addText`, `addInt`, `addByte`, `get()`) and given to `withExtraContentHash` on both configurations refuses a client with other data; keepalive 0.1 s, timeout 10 s (`withTimeout`, `[1, 60]` s); `client.getStats()` and `server.getStats(playerId)` read the round trip, loss, byte rates, drops by `DropCause`, attempts, resent reliable messages (`getResentMessages()`) and the seconds without a packet from the peer (`getSilence()`, to show who does not answer before the timeout, ADR-0520) without allocation; runtime thread; no allocation in steady state (`features/network.md`, ADR-0103, ADR-0106)

## List the players of a session, give them properties (team, ready), rename, kick

- Module: `network`
- Types: `PlayerList`, `PlayerInfo`, `PlayerListener`, `PropertyValidator`, `NetworkServer`, `NetworkClient`
- Example: `LobbyExample`
- Since: 11.0.0

`server.getPlayers()` and `client.getPlayers()`: the same list on every peer, ordered by id, read without allocation (`size()`, `get(index)`, `find(playerId)` or `null`, `has(playerId)`); a `PlayerInfo` is updated in place (`getId()`, `getName()`, `isHost()`, `getRoundTrip()` in seconds broadcast once per second, `getProperty(key)` or `null`, `getPropertyCount()`, `getPropertyKey(i)`, `getPropertyValue(i)`) and keeps its last values once the player left; `addPlayerListener(new PlayerListener() { ... })` on both sessions, override only what is needed: `onPlayerJoined(player)`, `onPlayerLeft(player, reason, text)`, `onPlayerRenamed(player, previousName)`, `onPropertyChanged(player, key, previousValue)`, on the client `onNameRefused(name, reason)` and `onPropertyRefused(key, value, text)`; a joining client first gets a joined event per player already there, a client whose connection ends a left event per player before `DISCONNECTED`; the host's own player joins through `server.addHostTransport(...)` to have the host flag; server: `setProperty(playerId, key, value)`, `removeProperty(playerId, key)` (at most 16, key `[a-z][a-z0-9_-]*` of at most 32 characters, value of at most 128, `IllegalArgumentException` otherwise), `kick(playerId, text)`, `setJoinable(false)`, `setServerName(name)`, `setPropertyValidator((player, key, value) -> null or a refusal text)`; client: `requestProperty(key, value)` (`null` removes), `requestName(name)` (checked like a join: `NAME_INVALID`, `NAME_TAKEN`); at most 32 requests in a row then 16 per second and per player, `ServerConfig.withRequestLimit(burst, perSecond)`, an excess one refused (`RATE_LIMITED` for a name, an empty text for a property, ADR-0466); runtime thread, events during `update()` or the server call (`features/network.md`, ADR-0108)

## Chat, send game messages

- Module: `network`
- Types: `MessageType`, `MessageCodec`, `MessageListener`, `Delivery`, `ChatMessage`, `ChatListener`, `ChatFilter`, `ServerConfig`, `ClientConfig`, `NetworkServer`, `NetworkClient`
- Example: `ChatExample`
- Since: 11.0.0

Declare each type once, `new MessageType<>("game:emote", Delivery.RELIABLE, codec)` with a `MessageCodec<T>` (`write(writer, message)`, `T read(reader)` reading exactly what was written; `reader.fail()` refuses a value; a codec may fill and return one reused instance so that receiving allocates nothing), and register the same types in the same order with `ServerConfig.withMessageTypes(...)` and `ClientConfig.withMessageTypes(...)` (another list is refused with `CONTENT_MISMATCH`); `addMessageListener(type, (senderId, message) -> ...)` on both sessions; client: `send(type, message)`; server: `send(playerId, type, message)`, `sendToAll(type, message)`, `sendToAllExcept(playerId, type, message)` (relay the message of a player, stamping its id); `RELIABLE` arrives once and in order with the player events, at most 65,536 bytes; `UNRELIABLE` may be lost and never arrives older than the last of its type, at most the datagram size less 27 bytes (1,173 at 1,200); too large is an `IllegalArgumentException` at sending; chat: `client.sendChat(ChatMessage.EVERYONE or playerId, text)` (1 to 256 characters, no control character), `server.sendChat(target, text)` as sender 0, `addChatListener(message -> ...)` on both sessions (`getSenderId()`, `getSenderName()`, `getTargetId()`, `getText()`, `getTick()`; a client gets its own messages back as relayed), `onChatLimited(targetId, text)` when the rate limit (5 at once, then 1 per second) dropped a message, `server.setChatFilter(message -> text or null)`; runtime thread, during `update()` (REQ-NET-010, REQ-NET-011, `features/network.md`, ADR-0109)

## Find servers on the local network, read the information of a known server before joining

- Module: `network`, `platform-api` (capability)
- Types: `Discovery`, `ServerInfo`, `UdpTransport`, `NetworkServer`, `MulticastLock`
- Example: `DiscoveryExample`
- Since: 11.0.0

`new Discovery(UdpTransport.openBroadcast(), System::nanoTime)` (the only UDP transport allowed to broadcast; a `LoopbackNetwork` transport finds the server of that network), then per search `start()` (1 s, or `start(seconds)` in [0.1, 10] s), `broadcast(UdpTransport.DEFAULT_PORT)` (every server of the local network, through `255.255.255.255`) and/or `query(address)` (a known server, or a subnet broadcast address), at most 64 targets; `update()` each step until `isSearching()` is false; `getServers()`: a `ServerInfo` per answering address in the order of the first answers, at most 256 (`getAddress()` to give to `ClientConfig`, `getServerName()`, `getGameId()`, `getGameVersion()`, `getContentHash()`, `getProtocolVersion()`, `getPlayerCount()`, `getMaxPlayers()`, `isJoinable()`, `getRoundTrip()` in seconds, `isCompatible(clientConfig)`); requests sent at once then every 0.5 s; a server answers by itself, at most once per 0.1 s per address (`DropCause.LIMIT`), its game id at most 64 characters; on Android the hosting device holds the multicast lock while its server runs: `MulticastLock lock = platform.getCapability(MulticastLock.class)`, `null` on the desktop, `acquire()` when hosting and `release()` at the close (`AndroidMulticastLock` of `android/platform-android`); runtime thread, `close()` (REQ-NET-013, `features/network.md`, ADR-0110)

## Ask a web server over HTTP: a table of scores, a message of the day, a level

- Module: `network`
- Types: `HttpClient`, `HttpRequest`, `HttpResponse`, `HttpMethod`
- Example: `LeaderboardExample`
- Since: 11.0.0

`new HttpClient(workers, inbox)` with the workers of the platform and the inbox of the loop; `AsyncHandle<HttpResponse> answer = client.send(HttpRequest.get(url))` or `HttpRequest.post(url, HttpRequest.JSON, text)`, completed by `withHeader`, `withContent`, `withTimeout(seconds)`, `withMaxBytes(bytes)`; look at `answer.getState()` once per step: `READY` for every answer (`getStatus()`, `isSuccess()`, `getHeader(name)`, `getText()`, `getContent()`), `FAILED` with a `NetworkException` for a server that gave none. A page reaches the servers that allow it (CORS); Android needs `android.permission.INTERNET` and refuses `http://` from API 28 (REQ-NET-019, ADR-0561)

## Keep a WebSocket connection with a server: a chat, a lobby, live scores

- Module: `network`, `network-web` (in a page)
- Types: `WebSockets`, `WebSocket`, `WebSocketConfig`, `WebSocketListener`, `WebSocketState`, `SocketWebSockets`, `BrowserWebSockets`
- Example: `WebSocketChatExample`
- Since: 11.0.0

The game takes a `WebSockets` from its launcher: `new SocketWebSockets(workers)` on the desktop and on Android, `new BrowserWebSockets()` in a page; `WebSocket socket = sockets.open(new WebSocketConfig("wss://..."), listener)`; `socket.update()` once per step calls the listener and sends what waits; `send(text)` or `send(bytes, offset, length)` gives `false` when the connection is not open or too much waits; `close(WebSocket.NORMAL, reason)` says goodbye, `close()` ends at once, and `onClosed(code, reason)` tells the end, `WebSocket.LOST` for a connection lost or never opened (REQ-NET-020, ADR-0561)

## Run a session over WebSocket: a player in a web page, or an encrypted link

- Module: `network`, `network-web` (in a page)
- Types: `WebSocketServerTransport`, `WebSocketTransport`, `NetworkServer`, `NetworkClient`
- Example: `WebSocketSessionExample`
- Since: 11.0.0

Server, on the desktop or on Android: `server.addTransport(WebSocketServerTransport.open(port, UdpTransport.DEFAULT_MAX_PAYLOAD, clock))` beside its UDP transport, or `openSecure(address, maxPayload, clock, sslContext, workers)`; client: `new NetworkClient(new ClientConfig(WebSocketTransport.SERVER, name, gameId, version), new WebSocketTransport(sockets, new WebSocketConfig("wss://..."), UdpTransport.DEFAULT_MAX_PAYLOAD, clock), clock)`, `sockets` being `new BrowserWebSockets()` in a page, else `new SocketWebSockets(workers)`; a page read over `https://` joins `wss://` only; at most 64 connections; a page cannot listen (REQ-NET-021, ADR-0580)

## Encrypt a session, and let the players know the host

- Module: `network`
- Types: `SecureServerTransport`, `SecureTransport`, `SecureState`, `HostKey`, `HostVerifier`
- Example: `SecureSessionExample`
- Since: 11.0.0

Host: `HostKey key = HostKey.generate()` once, `key.encode()` saved in the private files of the game, `HostKey.decode(bytes)` the next times; `new NetworkServer(config, new SecureServerTransport(UdpTransport.open(UdpTransport.DEFAULT_PORT), key, clock), clock)`, and `key.getFingerprint()` shown to the players; client: `SecureTransport transport = new SecureTransport(UdpTransport.open(UdpTransport.EPHEMERAL_PORT), verifier, clock)` given to its `NetworkClient`, `verifier` being `HostVerifier.trusting(fingerprint)` for a known host, or `(server, fingerprint) -> known.contains(fingerprint)`; while it joins, on `transport.getState() == SecureState.REFUSED` call `client.disconnect()`, show `transport.getFingerprint()`, and `connect()` again once the player accepts it, 1 s later or more; both sides wrap their transport or the join times out; maximum payload 29 bytes smaller; a page uses `wss://` instead (REQ-NET-022, ADR-0613)
