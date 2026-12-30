# Requests to web servers: HTTP and WebSocket

A game asks a web server for a table of scores, a message of the day or a level, sends it a score, or keeps a connection open with it for a chat or a lobby. The sessions of the engine between players, over WebSocket too, are in [`network.md`](network.md).

- State: Available
- Modules: `network` (`com.b3dgs.lionengine.network.http`, `com.b3dgs.lionengine.network.websocket`), `network-web`
- Requirements: `REQ-NET-019`, `REQ-NET-020`
- Decision records (the reasons, opened by number): ADR-0561, ADR-0021, ADR-0545, ADR-0621

## What it does

- Sends an HTTP request on a worker of the platform and gives its answer on the runtime thread.
- Opens a WebSocket connection (RFC 6455), encrypted or not, and exchanges texts and binary messages in order.
- Never stops the game: no call waits for the network.

## Rules

### HTTP

- `HttpRequest.get(url)`, `HttpRequest.post(url, contentType, text)`, or `new HttpRequest(method, url)` with `withHeader`, `withContent`, `withTimeout` (10 s by default, 300 s at most) and `withMaxBytes` (16 MiB by default). An address is `http://` or `https://`.
- `new HttpClient(workers, inbox).send(request)` gives an `AsyncHandle<HttpResponse>`, looked at once per step. An answer of the server is `READY` whatever its status: `getStatus()`, `isSuccess()` for `200` to `299`. A server not reached, silent for the timeout, or whose answer is larger than the limit is `FAILED` with a `NetworkException`.
- A request takes a worker, which loads the resources of the game too: keep the timeout short. A request cancelled may still reach the server.
- Redirections are followed, but from `https` to `http`. The certificates are checked by the platform.

### WebSocket

- `WebSockets.open(config, listener)` makes a connection: `new SocketWebSockets(workers)` on the desktop and on Android, `new BrowserWebSockets()` in a page. The game takes the interface `WebSockets` from its launcher.
- `WebSocketConfig(url)`, `ws://` or `wss://`, `withProtocols`, `withTimeout` (the opening, 10 s by default, 60 s at most), `withMaxMessage` (1 MiB by default).
- `update()` once per step goes on with the connection, calls the listener, then sends what waits. `send(text)` and `send(bytes, offset, length)` give `false` when the connection is not open, or when 16 MiB already wait.
- `close(code, reason)` says goodbye, and `onClosed(code, reason)` tells the end; `close()` ends at once. Codes: `1000` for an ordinary end, `3000` to `4999` for a game; `1006` is told for a connection lost or never opened.
- On the desktop and on Android, the name of the host, the certificates and the encryption take a worker; the rest runs in the updates, over a non-blocking socket. A server silent for 30 s is asked whether it is there, and given up 30 s later. A server that breaks the protocol is left with the code of its fault.

In the showcase, Copper Coast asks for the scores to beat when the player chooses their row: a file of the website of the engine, read as JSON. Without an answer the row says that the game is offline.

## API

Signatures: [`lionengine-network.txt`](../agent-pack/api/lionengine-network.txt), [`network-web.txt`](../agent-pack/api/network-web.txt).

| Types | Example |
|---|---|
| `HttpClient`, `HttpRequest`, `HttpResponse`, `HttpMethod` | `LeaderboardExample` |
| `WebSockets`, `WebSocket`, `WebSocketConfig`, `WebSocketListener`, `WebSocketState`, `SocketWebSockets` | `WebSocketChatExample` |
| `BrowserWebSockets` | `Verification` of `web/verification` |

## Files and formats

No file. The content of a request and of a message is the one of the game and its server.

## Lifecycle and threads

- Runtime thread. No thread is started: the workers are those of the platform.
- The handle of a request is delivered by the inbox of the loop.
- A connection is closed by the game, at the end of the scene that uses it.

## Platforms

- Android: the game declares `android.permission.INTERNET`; from API 28 the system refuses `http://` unless the application allows it.
- A page: the browser reaches its own server, and the others only when they allow it (CORS). It decides how long a silent server is waited for, whatever the timeout of the request; its single worker sends one request at a time; it sends no question to a silent WebSocket server; a fault of the protocol is told as `1006`; the messages received wait while the page makes no update.

## Editor impact

None: no file format, no parameter schema and no view.

## Tests

- `HttpClientTest`: a server of the JDK on `127.0.0.1`: methods, headers, contents, statuses, a server absent, silent, or too long to answer.
- `SocketWebSocketTest`: a server of the test on `127.0.0.1`, plain and encrypted: the opening and its refusals, texts and bytes in fragments, the limits, the ends from both sides, the faults of the protocol.
- `BrowserWebSocketTest`, over a page of the test; `web/verification` sends a request and a message from a browser, in both outputs.
- One test per example, in `examples`.

## Not done

- No proxy, no compression of the messages, no cookie, no download to a file and no progress of a long answer.
- Not verified on iOS.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 231
-->
