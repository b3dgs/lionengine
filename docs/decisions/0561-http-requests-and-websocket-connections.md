# ADR-0561 — HTTP requests and WebSocket connections

- Status: ACCEPTED
- Date: 2026-12-28
- Decision makers: owner (the point to add, 2026-12-28) and agent (its shape, left to the review of the pull request)
- Related requirements: added: `REQ-NET-019`, `REQ-NET-020`; kept: `REQ-NET-016`
- Open questions resolved: none
- Supersedes / superseded by: completes [ADR-0039](0039-network-protocol-transport-sessions-and-defaults.md) and [ADR-0545](0545-web-front-end-with-teavm.md)

## Context

The module `network` joins machines that run the engine. A game also talks to ordinary web servers: a table of scores, a message of the day, a chat, a lobby. `java.net.http`, which does both on the desktop, does not exist on Android nor in a page.

## Decision

1. **HTTP in `network.http`** over `java.net.HttpURLConnection`, which the desktop, Android and the Java library of TeaVM have. `HttpClient(workers, inbox).send(request)` gives an `AsyncHandle`, as a resource does: a worker waits, the runtime thread reads. Every status is an answer; only a server that gave none fails.
2. **WebSocket in `network.websocket`**: the interface `WebSockets` and two implementations. `SocketWebSockets`, in `network`, writes RFC 6455 over a non-blocking `SocketChannel` and `SSLEngine`, polled by `update()` as the sessions are, without a thread. `BrowserWebSockets`, in the module `network-web` of the web build, uses the one of the browser.
3. **No dependency is added.** The workers of the platform resolve the name of the host and compute the encryption; a connection that lives for hours keeps none.
4. **What a browser decides is documented, not hidden**: the silence of a server, the servers it may reach, the code of a fault.
5. **The sessions of the engine do not run over WebSocket.** `NetworkServer` would need a transport that accepts such connections, and its clients the encryption of a page; it is another change, written in "Not done" of [`features/web-requests.md`](../features/web-requests.md).

## Options considered

### A library (OkHttp, Java-WebSocket)

Tried code, but a dependency of the shared module, with its own threads, its licence and its size in an APK, and none that TeaVM compiles.

### `java.net.http.HttpClient`

Both protocols on the desktop alone.

### A thread per connection

Simpler to write than a non-blocking encryption. The engine starts no thread of its own in `network` (ADR-0038), and the listeners would need another way back.

## Consequences

- Positive consequences: the same code reaches a web server on the desktop, on Android and in a page.
- Costs / constraints: the engine maintains a WebSocket client; no proxy, no compression, no cookie. A slow HTTP server holds a worker for its timeout.
- Impact on modules and APIs: `network` (two sub-packages), the new module `network-web`. `verify-web.py` answers the requests of the check page.
- Impact on tests and documentation (including Android/DEX compatibility): [`features/web-requests.md`](../features/web-requests.md); APIs of Android 26 only. Not verified on iOS.

## Validation

`HttpClientTest`, `SocketWebSocketTest`, `BrowserWebSocketTest`, `LeaderboardExampleTest`, `WebSocketChatExampleTest`, and the check page of `web/verification` in a browser, in both outputs.
