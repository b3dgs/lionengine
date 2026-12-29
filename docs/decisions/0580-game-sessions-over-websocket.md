# ADR-0580 — Game sessions over WebSocket

- Status: ACCEPTED
- Date: 2026-12-29
- Decision makers: owner (multiplayer in the web page, 2026-12-29) and agent (its shape, left to the review of the pull request)
- Related requirements: added: `REQ-NET-021`; kept: `REQ-NET-002`, `REQ-NET-016`, `REQ-NET-020`
- Open questions resolved: none
- Supersedes / superseded by: supersedes decision 5 of [ADR-0561](0561-http-requests-and-websocket-connections.md); completes [ADR-0400](0400-stream-transport-over-tcp-in-network.md) and [ADR-0554](0554-showcase-games-played-from-the-website.md)

## Context

A page of a browser has no datagram and cannot listen: a game with `NetworkServer` and `NetworkClient` loses its network play there. It has WebSocket, which the engine opens since ADR-0561. A page read over `https://` may open `wss://` only.

## Decision

1. **Two transports in `network.websocket`, the protocol of the sessions unchanged above them.** `WebSocketServerTransport` accepts connections on a TCP port, on the desktop and on Android; a server takes it with `addTransport`, so a player in a page meets one over UDP. `WebSocketTransport` is the end of a client, over any `WebSockets`: the one of the browser, or `SocketWebSockets`. One datagram is one binary message.
2. **A client joins `WebSocketTransport.SERVER`.** A `NetAddress` is an IP literal, without lookup nor encryption, and a page needs a name: the URL is given to the transport, and the session joins a fixed address of the range reserved for documentation, which names the other end.
3. **The bounds of `StreamTransport`**: 64 connections, a new one in the place of the oldest never used, 64 KiB waiting for a client, then the datagram is counted as not sent. A request has 10 s; a client silent for 60 s is closed; one that breaks the protocol is left with its code.
4. **Encryption is that of the platform.** `openSecure` takes the `SSLContext` of the server; without it, the server stands behind a proxy or a tunnel that has the certificate. The engine makes, stores and renews no certificate.
5. **Bog and Bone uses it.** Its host on a computer listens on WebSocket too, and its page joins by address or by a link. The page neither hosts nor searches the local network.
6. **No server is run for the players.** Two pages alone meet through a program that listens, which would have a cost and a keeper: the owner may add one, over the same transports.

## Options considered

### WebRTC data channels

Datagrams, without the delay a lost packet gives to those behind it, and pages facing each other. It needs a server to introduce them, another to relay those it cannot connect, and an implementation of DTLS, SCTP and ICE on the desktop and on Android: a large native dependency.

### `NetAddress` with a host name

It changes the type every transport, session and discovery shares, for one of them.

### WebSocket inside `StreamTransport`

The two protocols on one port. The bytes of the first frame tell them apart, but the class would hold two framings and two rules of addresses.

## Consequences

- Positive consequences: network play in a page, and an encrypted link for any game that joins by URL.
- Costs / constraints: TCP delivers in order, so a lost packet delays the next ones; a datagram received by a client allocates its array. The transport does not look at the page a request comes from (`Origin`): any page a player opens may ask to join a server on its machine, as any program may over UDP, and the session refuses it as it refuses them.
- Impact on modules and APIs: two public classes in `network`; the frames and the handshake of ADR-0561 also read and write the side of a server. No new module, no dependency.
- Impact on tests and documentation (including Android/DEX compatibility): [`features/network.md`](../features/network.md), [`features/web-frontend.md`](../features/web-frontend.md), [`features/real-time-strategy.md`](../features/real-time-strategy.md); APIs of Android 26 only.

## Validation

`WebSocketTransportTest`, `WebSocketSessionExampleTest`, `WebLanTest`, and the session of the check page of `web/verification` in a browser, in both outputs. A match of Bog and Bone between a page in Chromium and a host on the desktop, plain and encrypted.
