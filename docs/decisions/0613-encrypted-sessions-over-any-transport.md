# ADR-0613 — Encrypted sessions over any transport

- Status: ACCEPTED
- Date: 2026-12-29
- Decision makers: owner (encrypted game traffic, 2026-12-29) and agent (its shape, left to the review of the pull request)
- Related requirements: added: `REQ-NET-022`; changed: `REQ-NET-014`; kept: `REQ-NET-002`, `REQ-NET-013`, `REQ-NET-016`
- Open questions resolved: none
- Supersedes / superseded by: supersedes, in decision 12 of [ADR-0039](0039-network-protocol-transport-sessions-and-defaults.md), the place of the encryption (a new version of the protocol, keys agreed during the join); completes [ADR-0580](0580-game-sessions-over-websocket.md)

## Context

A session over UDP is readable by anyone on the way: the names, the chat, the orders, and the authentication data of the join, a password for some games. Nothing tells a player that the host is the one they want. Only the sessions over `wss://` are encrypted, with a certificate that a player who hosts at home does not have, and over TCP, where a lost packet delays the next ones.

## Decision

1. **Two transports wrap another one, below the session.** `SecureServerTransport` and `SecureTransport`, in `network.secure`, encrypt what the session gives them and give it what they decrypt. The protocol of the sessions, `NetworkServer`, `NetworkClient` and `multiplayer` do not change, and every transport may be wrapped. It is optional: a game that does not wrap its transport is as before.
2. **The handshake is one of the Noise Protocol Framework, revision 34: `Noise_NX_P256_AESGCM_SHA256`.** The client sends a key made for the session; the server answers with another one, its own key encrypted, and the proof that it holds it. The keys of the session come from all of them, so who later steals the key of the host reads no past session. The engine invents no exchange, and the messages are compared in a test with those of another implementation.
3. **The platform computes everything.** P-256, AES-256-GCM, SHA-256 and HMAC are in every Java 21 and in Android 8. The engine contains no cipher and gets no dependency. P-256 is not one of the curves of the Noise specification, which names Curve25519 and Curve448; other protocols use it in the same way, and Android 8 has none of these two.
4. **A host is known by its key, not by its address.** `HostKey` is generated once by the game and saved. Its fingerprint, 128 bits of the SHA-256 of its public part, is what a player reads, sends to a friend or accepts. The game answers through `HostVerifier`, once the host proved its key and before anything of the session is sent. The engine trusts nobody by default: the verifier is an argument of the constructor.
5. **Each datagram has its number, and is accepted once.** The numbers of the last 1,024 are remembered. The client asks a new handshake when the server is silent for 3 s, which finds a server that was started again.
6. **No handshake replaces a session in use.** A player has no key, so someone on the way who writes from their address could otherwise make keys of their own and read what the server sends next. The server drops such a handshake until the client was silent for 70 s, over the longest timeout of a session. The keys are therefore not renewed during a session; the number of a datagram never comes back, and AES-GCM is far from its limits after days of play.
7. **A stranger costs little.** The first answer is a cookie smaller than the request, nothing being kept; then at most one handshake per 50 ms and 256 clients, the ones that did not go on after their handshake giving their place.
8. **The information of a server stays in the clear.** Who searches for a server has no link with it yet. `Transport.sendInformation` tells a transport that a datagram is such an answer; it sends it as another one by default.

## Options considered

### DTLS

The standard for datagrams, and the JDK has it. Android has not: `SSLEngine` speaks TLS over a stream only there. It would need a native library or a Java one on Android, and certificates.

### A new version of the protocol, the keys agreed during the join

What ADR-0039 announced. The join itself carries the name and the authentication data, so the keys must be agreed before it; the transports then have to be told apart by the session. As a wrapper, the same code protects any use of a transport.

### Curve25519 and ChaCha20-Poly1305

What Noise is usually used with. Android has the first from API 33 and the second from API 28, and the engine runs on API 26.

### A password shared by the players instead of a key

Simple to understand, but who records one join can then try every password at home, unless with a protocol the platforms do not provide. The password of a game goes to its `Authenticator`, encrypted, to a host already known.

### A key for each player too

The server would know a returning player. The `Authenticator` does it for the games that need it, and a player would have a second secret to keep.

## Consequences

- Positive consequences: names, chat, orders and passwords are private, and a player can be sure of the host, on the desktop and on Android.
- Costs / constraints: 29 bytes per datagram and two exchanges more at the join; some microseconds and about 1 KB allocated by the platform per datagram on the desktop; some milliseconds of computation on the server for each join. The game has to show or carry the fingerprint: without it, only who listens is kept out. A client that is started again on the same port within 70 s is not heard until then; the free port that a client opens by default avoids it.
- Impact on modules and APIs: package `network.secure` with `SecureServerTransport`, `SecureTransport`, `SecureState`, `HostKey` and `HostVerifier`; a default method in `Transport`. No new module, no dependency.
- Impact on tests and documentation (including Android/DEX compatibility): [`features/network.md`](../features/network.md), [`android-compatibility.md`](../android-compatibility.md); not available in a page of a browser, which joins over `wss://`, and not verified on iOS.

## Validation

`HandshakeTest` (messages of the Python package `noiseprotocol`), `SecureTransportTest`, `HostKeyTest`, `ReplayWindowTest`, `SecureSessionExampleTest`, and `NetworkTest.testSecureSession` on an emulator of Android 8.
