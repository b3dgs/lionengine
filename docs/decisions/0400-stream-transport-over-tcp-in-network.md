# ADR-0400 — A stream transport over TCP in `network`, for the links that carry TCP only

- Status: ACCEPTED
- Date: 2026-12-15
- Decision makers: project owner (2026-12-15: every recommended option of [`editor-attachment.md`](../features/editor-attachment.md), decisions 1 to 13, among them decision 3: a TCP transport in `network` for the USB way); agent for the names and the details below that the page leaves to its batch 1, reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-NET-018` (new), `REQ-NET-002`, `REQ-EDIT-005`
- Open questions resolved: none
- Supersedes / superseded by: none; extends [ADR-0039](0039-network-protocol-transport-sessions-and-defaults.md) section 1 (the transports of `network`, UDP until now) with a second socket transport

## Context

[ADR-0335](0335-in-game-editor-for-developers-and-players.md) decision 4 lets the desktop editor attach to a running game through the transports of `network`, among them USB through `adb forward`. `adb forward` (and `adb reverse`) forward TCP and local sockets, never UDP, and `network` had UDP only ([ADR-0039](0039-network-protocol-transport-sessions-and-defaults.md)). Engine change request 1 of [`editor-attachment.md`](../features/editor-attachment.md) asks for a transport over TCP under which `NetworkServer` and `NetworkClient` run unchanged.

## Decision

1. **`StreamTransport`, a `Transport` over TCP.** Public, final, in the root package of `network`. `open(int port, int maxPayload)` listens on every local interface, `open(NetAddress local, int maxPayload)` on one local address; the port and maximum payload are checked as those of `UdpTransport` (`0` or `[1024, 65535]`; `[512, 1472]`). The listening socket is a non-blocking `ServerSocketChannel`; each connection a non-blocking `SocketChannel` with `TCP_NODELAY`.
2. **Peers named as over UDP.** Sending to an address with no open connection opens one to it (`connect`, ended by `finishConnect` at a later send or poll). The opening side first writes four bytes: `0x4C 0x53` and the port its transport listens on (big-endian); the accepting side names the connection by the host it comes from and that port. A datagram to a peer goes through the open connection named by that peer, whichever side opened it: the answer to a device reached through `adb forward` goes back through the forwarded connection. `poll` returns the same `NetAddress` instance for every datagram of a connection.
3. **Framing.** Each datagram is its length on two bytes (big-endian), then its bytes. A datagram longer than the receiver's maximum payload is skipped, over as many reads as needed, and counted (`getOversizedDrops()`). A wrong opening closes the connection.
4. **Nothing blocks, no thread.** `poll` accepts the waiting connections, writes what is pending and reads one datagram per call, reading the connections in turn. A write the socket does not take whole stays in the output buffer of its connection (64 KiB) and goes at the next send or poll; a datagram that does not fit there is not sent at all and counted in `getSendFailures()`.
5. **Bounds and losses.** At most `MAX_CONNECTIONS` (64) connections at once: one accepted beyond is closed at once, a datagram to a new peer beyond is counted as a send failure. A connection refused, reset or closed by its peer drops what it held, as a lost datagram, without error (the contract of `Transport`: a datagram to an address where nothing listens is lost); a later datagram to that peer opens a new connection. The session above times out as over UDP.
6. **The protocol above is unchanged.** The packets, acknowledgements, resends and keepalives of `network` run over the stream as over UDP; a resend is a duplicate the receiver drops. One code path, at the cost of a few bytes per packet on a local link. `NetworkServer.addTransport` lets a server listen on UDP and TCP at once.
7. **Android.** Calls of API 1 only (`ServerSocketChannel.open`, `socket().bind`, `configureBlocking`, `accept`, `SocketChannel.open`, `connect`, `finishConnect`, `read`, `write`, `socket().setTcpNoDelay`, `socket().getRemoteSocketAddress`), and the `Buffer` methods called through a `java.nio.Buffer` reference, as `UdpTransport` does.

## Options considered

- **Option A, a stream transport under the unchanged protocol (chosen).** One protocol over UDP and TCP; the contract suite of `Transport` checks it as it checks UDP.
- **Option B, a session protocol of its own over TCP, without the packets of `network`.** Rejected: a second implementation of joining, players, messages and timeouts.
- **Option C, UDP only, the USB way left out.** Rejected by the owner (decision 3 of the page): it would contradict [ADR-0335](0335-in-game-editor-for-developers-and-players.md) decision 4.

## Consequences

- **Positive consequences:** a game on a device is reached over USB with `adb forward tcp:19890 tcp:19890`; any game may offer TCP beside UDP.
- **Costs / constraints:** a resend over TCP is redundant; the head-of-line blocking of TCP applies to unreliable entries too (irrelevant on a local link).
- **Impact on modules and APIs:** `network` gains `StreamTransport` and its package-private `StreamConnection`; no other change.
- **Impact on tests and documentation (including Android/DEX compatibility):** `StreamContractTest` (the `Transport` contract on `127.0.0.1`), `StreamTransportTest` (a session over TCP beside UDP, a datagram in parts, an oversized one skipped in parts, a wrong opening, a peer closed, the bound of the connections, a full output buffer, the wildcard address), the example `StreamTransportExample`; `REQ-NET-018`; [`network.md`](../features/network.md) "Transport"; [`android-compatibility.md`](../android-compatibility.md) (its calls); the device test of the attachment ([`editor-attachment.md`](../features/editor-attachment.md) batch 7) runs it on the emulator.

## Validation

Accepted with the page by the owner on 2026-12-15. Batch 1 of [`editor-attachment.md`](../features/editor-attachment.md).
