/*
 * Copyright (C) 2013-2026 Byron 3D Games Studio (www.b3dgs.com) Pierre-Alexandre (contact@b3dgs.com)
 * 
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package com.b3dgs.lionengine.network;

/**
 * Datagram transport of a network session: sends datagrams to addresses and polls the received ones (REQ-NET-002,
 * REQ-NET-016, REQ-NET-017, ADR-0039 section 1, ADR-0101).
 *
 * <p>
 * Implementations: {@link UdpTransport} (one non-blocking UDP socket), {@link StreamTransport} (TCP connections, for
 * the links that carry TCP only), {@code WebSocketServerTransport} and {@code WebSocketTransport} of the package
 * {@code websocket} (for a web page), {@code SecureServerTransport} and {@code SecureTransport} of the package
 * {@code secure} (wrappers that encrypt what another transport carries), the transports of a {@link LoopbackNetwork}
 * (in process, no socket) and {@link ConditionedTransport} (a wrapper adding latency, jitter, loss, duplication and
 * reordering to what another transport receives). The abstract suite {@code TransportContract} of the {@code network}
 * test JAR (ADR-0045) checks this contract on each of those whose peers have an address of their own.
 * </p>
 *
 * <ul>
 * <li>Binding: a transport is bound to its {@link #getLocalAddress() local address} from its creation to its
 * {@link #close()}; peers send to that address.</li>
 * <li>Sending: {@link #send(NetWriter, NetAddress)} sends the bytes written so far as one datagram, at once, without
 * blocking; the writer is unchanged and may be cleared and reused at once. Delivery is not guaranteed: on a real
 * network a datagram may be lost, duplicated or reordered, and a datagram to an address where nothing is bound is
 * lost without error.</li>
 * <li>Receiving: {@link #poll(NetReader)} loads the next received datagram into a reader and returns its sender, or
 * returns {@code null} when none waits, without blocking; a session calls it once per update until it returns
 * {@code null}, 2,048 times at most, the datagrams left being polled by its next update (ADR-0466). A datagram is
 * returned once. Its sender can be answered: its port is never {@code 0}, a transport dropping a datagram that names no
 * port (ADR-0466).</li>
 * <li>Size: a datagram larger than the {@link #getMaxPayload() maximum payload} is refused at sending with an
 * {@link IllegalArgumentException}; a received datagram larger than it (sent by a peer with a larger maximum, or by a
 * foreign program) is dropped and counted ({@link #getOversizedDrops()}), never returned.</li>
 * <li>Failures: a datagram the system refuses to send (unreachable network, full send buffer) is counted
 * ({@link #getSendFailures()}), never thrown; a socket that fails while receiving throws a
 * {@link NetworkException}.</li>
 * <li>Allocation: in steady state, sending and polling allocate nothing on the engine side; the sender of a received
 * datagram is the same {@link NetAddress} instance for a sender already seen (REQ-NET-016).</li>
 * </ul>
 *
 * <p>
 * Runtime thread; not thread-safe. The transport owns its socket; {@link #close()} releases it.
 * </p>
 *
 * @since 11.0.0
 */
public interface Transport extends AutoCloseable
{
    /**
     * Sends the bytes written in a writer as one datagram.
     *
     * @param datagram The writer holding the datagram (never {@code null}), from its first byte to its size; unchanged.
     * @param target The destination (never {@code null}), its port not {@code 0}.
     * @throws IllegalArgumentException If an argument is {@code null}, the target port is {@code 0}, or the datagram is
     *             larger than {@link #getMaxPayload()}.
     * @throws IllegalStateException If the transport is closed.
     */
    void send(NetWriter datagram, NetAddress target);

    /**
     * Sends the answer to an information request, which is for anyone who searches for a server. A transport that
     * encrypts its datagrams sends this one in the clear, since who asks has no encrypted link; the others send it as
     * any datagram, which is what this method does by default (ADR-0613).
     *
     * @param datagram The writer holding the datagram (never {@code null}), from its first byte to its size; unchanged.
     * @param target The destination (never {@code null}), its port not {@code 0}.
     * @throws IllegalArgumentException If an argument is {@code null}, the target port is {@code 0}, or the datagram is
     *             larger than {@link #getMaxPayload()}.
     * @throws IllegalStateException If the transport is closed.
     */
    default void sendInformation(NetWriter datagram, NetAddress target)
    {
        send(datagram, target);
    }

    /**
     * Loads the next received datagram into a reader, without blocking.
     *
     * @param into The reader receiving the datagram (never {@code null}), its capacity at least
     *            {@link #getMaxPayload()}; loaded from its first byte when a datagram is returned, unchanged otherwise.
     * @return The sender of the datagram, its port never {@code 0}, or {@code null} if none waits; a transport that
     *         drops many datagrams in a row may return {@code null} before the last one waiting, returned by a later
     *         poll.
     * @throws IllegalArgumentException If {@code into} is {@code null} or smaller than {@link #getMaxPayload()}.
     * @throws IllegalStateException If the transport is closed.
     * @throws NetworkException If the socket fails while receiving.
     */
    NetAddress poll(NetReader into);

    /**
     * Returns the address the transport is bound to, with its port (the port given by the system when an ephemeral
     * port was asked).
     *
     * @return The local address, also after {@link #close()}.
     */
    NetAddress getLocalAddress();

    /**
     * Returns the largest datagram the transport sends and receives.
     *
     * @return The maximum payload, in bytes, in {@code [512, 1472]} ({@link UdpTransport#DEFAULT_MAX_PAYLOAD} by
     *         default).
     */
    int getMaxPayload();

    /**
     * Returns the received datagrams dropped because they were larger than {@link #getMaxPayload()}.
     *
     * @return The number of datagrams dropped since the creation.
     */
    int getOversizedDrops();

    /**
     * Returns the datagrams the system refused to send (unreachable network or address family, full send buffer).
     *
     * @return The number of datagrams not sent since the creation.
     */
    int getSendFailures();

    /**
     * Releases the socket and discards the datagrams not yet polled; nothing is sent. Idempotent.
     *
     * @throws NetworkException If the socket cannot be closed; the transport is closed all the same.
     */
    @Override
    void close();
}
