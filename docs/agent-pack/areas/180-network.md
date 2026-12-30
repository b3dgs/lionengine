# Network

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Write and read the values of a game message on the wire

- Module: `network`
- Types: `NetWriter`, `NetReader`
- Example: `MoveOrderExample`
- Since: 11.0.0

Big-endian; varints (one byte up to 127, zigzag for signed values), exact `float` and `double` bits, UTF-8 strings with a maximum in UTF-16 code units per call; a write that does not fit throws `IllegalArgumentException`; a malformed read never throws: the reader fails, later reads return `0`, `false` or `""`, and the caller drops the message when `hasFailed()`; a codec calls `fail()` for a value out of its range and checks a count before using it; runtime thread (`features/network.md`)

## Send and receive datagrams over UDP, in process or with simulated lag and loss

- Module: `network`, `core` (tests: the test JAR of `network`)
- Types: `Transport`, `UdpTransport`, `LoopbackNetwork`, `ConditionedTransport`, `NetworkConditions`, `NetAddress`, `Clock`
- Example: `PingExample`
- Since: 11.0.0

`UdpTransport.open(UdpTransport.DEFAULT_PORT)` for a server (19880), `UdpTransport.open(UdpTransport.EPHEMERAL_PORT)` for a client, or `new LoopbackNetwork().open(port)` in process. `transport.send(writer, NetAddress.parse("192.0.2.1", 19880))`: IP literals only, at most `getMaxPayload()` bytes (1,200 by default). Once per step, `NetAddress sender = transport.poll(reader)` until `null`. A datagram may be lost: a refused send is only counted, a socket failure is a `NetworkException`. `new ConditionedTransport(transport, conditions, time)` simulates a bad network on what it receives (wrap each end), from `NetworkConditions.PERFECT` with `withLatency(latency, jitter)`, `withLoss`, `withDuplication`, `withReordering`, `withSeed`. The clock is `System::nanoTime`, or `ControllableNetworkTime` in tests

## Carry the datagrams of a session over TCP, for a device reached through `adb forward`

- Module: `network`
- Types: `StreamTransport`, `NetworkServer`, `NetworkClient`
- Example: `StreamTransportExample`
- Since: 11.0.0

`StreamTransport.open(NetAddress.parse("127.0.0.1", 19890), UdpTransport.DEFAULT_MAX_PAYLOAD)` listens (or `open(port, maxPayload)` on every interface); `server.addTransport(tcp)` beside the UDP transport of the server; a client opens its own `StreamTransport` and joins the address of the server's; datagrams framed by their length, at most 64 connections (an idle one gives its place), one per peer address (a second one announcing the address of a live one is closed), the answer through the connection the peer opened; the protocol of `network` unchanged; runtime thread, nothing blocks (`features/network.md`)

## Host a network session and join it by address and name; refusals, leaving and connection statistics

- Module: `network`
- Types: `NetworkServer`, `NetworkClient`, `ServerConfig`, `ClientConfig`, `ConnectionListener`, `ConnectionState`, `RejectReason`, `DisconnectReason`, `Authenticator`, `ConnectionStats`, `ContentHash`, `DropCause`
- Example: `JoinExample`
- Since: 11.0.0

Server: `new NetworkServer(new ServerConfig("My server", "mygame:arena", 1).withMaxPlayers(8), UdpTransport.open(UdpTransport.DEFAULT_PORT), System::nanoTime)`; a host adds the loopback transport of its own client with `server.addHostTransport(...)`. `setJoinable`, `setAuthenticator` (`null`, or the text of a refusal). Client: `new NetworkClient(new ClientConfig(NetAddress.parse("192.0.2.1", 19880), "Ann", "mygame:arena", 1), UdpTransport.open(UdpTransport.EPHEMERAL_PORT), System::nanoTime)`, `addConnectionListener(...)` (`onConnecting()`, `onConnected()`, `onRejected(reason, text)`, `onDisconnected(reason, text)`), `connect()`, `disconnect()`. `update()` once per step on every session, `close()` at the end. The player exists on the server one update after its client is connected: send to it from `onPlayerJoined`. `withExtraContentHash` on both sides, with a `ContentHash` of the data files, refuses a client with other data. Timeout 10 s (`withTimeout`). `client.getStats()` and `server.getStats(playerId)`: round trip, loss, byte rates, `getSilence()`

## List the players of a session, give them properties (team, ready), rename, kick

- Module: `network`
- Types: `PlayerList`, `PlayerInfo`, `PlayerListener`, `PropertyValidator`, `NetworkServer`, `NetworkClient`
- Example: `LobbyExample`
- Since: 11.0.0

`getPlayers()` of the server and of the client: the same list, ordered by id (`size()`, `get(index)`, `find(playerId)`, `has(playerId)`). A `PlayerInfo`, updated in place: `getId()`, `getName()`, `isHost()`, `getRoundTrip()` (s), `getProperty(key)`. `addPlayerListener(...)` on both sides: `onPlayerJoined(player)`, `onPlayerLeft(player, reason, text)`, `onPlayerRenamed`, `onPropertyChanged(player, key, previousValue)`, and on the client `onNameRefused`, `onPropertyRefused`; a joining client first hears the players already there. Server: `setProperty(playerId, key, value)` (at most 16 per player, keys `[a-z][a-z0-9_-]*` of 32 characters, values of 128), `removeProperty`, `kick(playerId, text)`, `setJoinable(false)`, `setServerName(name)`, `setPropertyValidator((player, key, value) -> null or a refusal text)`. Client: `requestProperty(key, value)` (`null` removes), `requestName(name)`, limited to 32 in a row then 16 per second (`ServerConfig.withRequestLimit`)

## Chat, send game messages

- Module: `network`
- Types: `MessageType`, `MessageCodec`, `MessageListener`, `Delivery`, `ChatMessage`, `ChatListener`, `ChatFilter`, `ServerConfig`, `ClientConfig`, `NetworkServer`, `NetworkClient`
- Example: `ChatExample`
- Since: 11.0.0

Declare each type once, `new MessageType<>("game:emote", Delivery.RELIABLE, codec)`, with a `MessageCodec<T>` (`write(writer, message)`, `T read(reader)` reading exactly what was written, `reader.fail()` to refuse a value), and register the same types in the same order with `withMessageTypes(...)` of both configurations. `addMessageListener(type, (senderId, message) -> ...)` on both sides; client `send(type, message)`; server `send(playerId, type, message)`, `sendToAll`, `sendToAllExcept(playerId, type, message)` to relay. `RELIABLE` arrives once and in order, at most 65,536 bytes; `UNRELIABLE` may be lost, never arrives older than the last, at most 1,173 bytes. Chat: `client.sendChat(ChatMessage.EVERYONE, text)` or to a player id (1 to 256 characters), `server.sendChat(target, text)`, `addChatListener(message -> ...)` (a client gets its own messages back), `onChatLimited(targetId, text)` beyond 5 at once then 1 per second, `server.setChatFilter(message -> text or null)`

## Find servers on the local network, read the information of a known server before joining

- Module: `network`, `platform-api` (capability)
- Types: `Discovery`, `ServerInfo`, `UdpTransport`, `NetworkServer`, `MulticastLock`
- Example: `DiscoveryExample`
- Since: 11.0.0

`new Discovery(UdpTransport.openBroadcast(), System::nanoTime)`; per search `start()` (1 s, or `start(seconds)`), then `broadcast(UdpTransport.DEFAULT_PORT)` for the local network and/or `query(address)` for a known server; `update()` each step until `isSearching()` is `false`. `getServers()` gives a `ServerInfo` per answer: `getAddress()` for the `ClientConfig`, `getServerName()`, `getGameId()`, `getPlayerCount()`, `getMaxPlayers()`, `isJoinable()`, `getRoundTrip()` (s), `isCompatible(clientConfig)`. A server answers by itself. On Android the hosting device holds the multicast lock while its server runs: `platform.getCapability(MulticastLock.class)`, `null` on the desktop, `acquire()` then `release()`. `close()` at the end

## Ask a web server over HTTP: a table of scores, a message of the day, a level

- Module: `network`
- Types: `HttpClient`, `HttpRequest`, `HttpResponse`, `HttpMethod`
- Example: `LeaderboardExample`
- Since: 11.0.0

`new HttpClient(workers, inbox)` with the workers of the platform and the inbox of the loop; `AsyncHandle<HttpResponse> answer = client.send(HttpRequest.get(url))` or `HttpRequest.post(url, HttpRequest.JSON, text)`, completed by `withHeader`, `withContent`, `withTimeout(seconds)`, `withMaxBytes(bytes)`; look at `answer.getState()` once per step: `READY` for every answer (`getStatus()`, `isSuccess()`, `getHeader(name)`, `getText()`, `getContent()`), `FAILED` with a `NetworkException` for a server that gave none. A page reaches the servers that allow it (CORS); Android needs `android.permission.INTERNET` and refuses `http://` from API 28

## Keep a WebSocket connection with a server: a chat, a lobby, live scores

- Module: `network`, `network-web` (in a page)
- Types: `WebSockets`, `WebSocket`, `WebSocketConfig`, `WebSocketListener`, `WebSocketState`, `SocketWebSockets`, `BrowserWebSockets`
- Example: `WebSocketChatExample`
- Since: 11.0.0

The game takes a `WebSockets` from its launcher: `new SocketWebSockets(workers)` on the desktop and on Android, `new BrowserWebSockets()` in a page; `WebSocket socket = sockets.open(new WebSocketConfig("wss://..."), listener)`; `socket.update()` once per step calls the listener and sends what waits; `send(text)` or `send(bytes, offset, length)` gives `false` when the connection is not open or too much waits; `close(WebSocket.NORMAL, reason)` says goodbye, `close()` ends at once, and `onClosed(code, reason)` tells the end, `WebSocket.LOST` for a connection lost or never opened

## Run a session over WebSocket: a player in a web page, or an encrypted link

- Module: `network`, `network-web` (in a page)
- Types: `WebSocketServerTransport`, `WebSocketTransport`, `NetworkServer`, `NetworkClient`
- Example: `WebSocketSessionExample`
- Since: 11.0.0

Server, on the desktop or on Android: `server.addTransport(WebSocketServerTransport.open(port, UdpTransport.DEFAULT_MAX_PAYLOAD, clock))` beside its UDP transport, or `openSecure(address, maxPayload, clock, sslContext, workers)`; client: `new NetworkClient(new ClientConfig(WebSocketTransport.SERVER, name, gameId, version), new WebSocketTransport(sockets, new WebSocketConfig("wss://..."), UdpTransport.DEFAULT_MAX_PAYLOAD, clock), clock)`, `sockets` being `new BrowserWebSockets()` in a page, else `new SocketWebSockets(workers)`; a page read over `https://` joins `wss://` only; at most 64 connections; a page cannot listen

## Encrypt a session, and let the players know the host

- Module: `network`
- Types: `SecureServerTransport`, `SecureTransport`, `SecureState`, `HostKey`, `HostVerifier`
- Example: `SecureSessionExample`
- Since: 11.0.0

Host: `HostKey key = HostKey.generate()` once, `key.encode()` saved in the private files of the game, `HostKey.decode(bytes)` the next times; `new NetworkServer(config, new SecureServerTransport(UdpTransport.open(UdpTransport.DEFAULT_PORT), key, clock), clock)`, and `key.getFingerprint()` shown to the players. Client: `new SecureTransport(UdpTransport.open(UdpTransport.EPHEMERAL_PORT), verifier, clock)` given to its `NetworkClient`, `verifier` being `HostVerifier.trusting(fingerprint)`, or `(server, fingerprint) -> known.contains(fingerprint)`. While it joins, on `transport.getState() == SecureState.REFUSED` call `client.disconnect()`, show `transport.getFingerprint()`, and `connect()` again once the player accepts it, 1 s later or more. Both sides wrap their transport or the join times out; the maximum payload is 29 bytes smaller; a page uses `wss://` instead
