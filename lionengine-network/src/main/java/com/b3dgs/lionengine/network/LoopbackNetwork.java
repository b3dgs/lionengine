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

import java.util.HashMap;
import java.util.Map;

/**
 * In-process network linking transports with no socket: the host's own client and the headless tests
 * (REQ-NET-002, REQ-NET-013, REQ-NET-017, ADR-0039 sections 1 and 11, ADR-0101,
 * ADR-0110).
 *
 * <p>
 * {@link #open(int, int)} binds a {@link Transport} to a port of this network. A datagram sent to the address of an
 * open transport of the same network is copied and returned by that transport's next {@link Transport#poll(NetReader)},
 * in sending order; nothing is lost, duplicated or reordered (wrap a transport in a {@link ConditionedTransport} for
 * that), and a datagram to an address where nothing is bound is lost without error, as with UDP. A datagram to the
 * IPv4 broadcast address {@code 255.255.255.255} reaches the transport bound to its port, the only host of the
 * network, so that a {@link Discovery} finds a server of the network (ADR-0110). The size rules of {@link Transport}
 * apply: a transport drops and counts a received datagram above its own maximum payload.
 * </p>
 *
 * <p>
 * Addresses: every transport of a loopback network has the host {@code 100::}, the IPv6 discard-only prefix of RFC
 * 6666, which no real peer uses, so that a session polling a loopback transport and a UDP transport never confuses a
 * local peer with a remote one; the port is the one asked, or for {@link UdpTransport#EPHEMERAL_PORT} the next free
 * port of the dynamic range of RFC 6335 ({@code [49152, 65535]}), in increasing order. Two networks are independent.
 * </p>
 *
 * <p>
 * Allocation: the copies are pooled; once the pool holds as many datagrams as ever waited at once, sending and polling
 * allocate nothing. Runtime thread, like the sessions that use it; not thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class LoopbackNetwork
{
    /** First ephemeral port: the start of the dynamic port range of RFC 6335. */
    static final int FIRST_EPHEMERAL = 49_152;
    /** First byte of the host of every loopback address, {@code 100::}: the IPv6 discard-only prefix of RFC 6666. */
    private static final byte DISCARD_PREFIX = 1;

    /** Number of ephemeral ports. */
    private static final int EPHEMERAL_PORTS = UdpTransport.HIGHEST_PORT - FIRST_EPHEMERAL + 1;
    /** Error message of a port already bound. */
    private static final String ERROR_BOUND = "Loopback port already bound: ";
    /** Error message of ephemeral ports exhausted. */
    private static final String ERROR_FULL = "No ephemeral loopback port left";

    /**
     * Returns the address {@code 100::} with port {@code 0}, built from its bytes.
     *
     * @return The address.
     */
    private static NetAddress discardAddress()
    {
        final byte[] ip = new byte[IpLiterals.IPV6_BYTES];
        ip[0] = DISCARD_PREFIX;
        return NetAddress.create(ip, UdpTransport.EPHEMERAL_PORT);
    }

    /**
     * Returns the ephemeral port after another one, back to the first after the last.
     *
     * @param port The port.
     * @return The next port.
     */
    private static int next(int port)
    {
        final int next;
        if (port == UdpTransport.HIGHEST_PORT)
        {
            next = FIRST_EPHEMERAL;
        }
        else
        {
            next = port + 1;
        }
        return next;
    }

    /** Open transports by address. */
    private final Map<NetAddress, LoopbackTransport> transports = new HashMap<>();
    /** Copies of the datagrams sent, sized for the highest maximum payload. */
    private final DatagramPool pool = new DatagramPool(UdpTransport.HIGHEST_MAX_PAYLOAD);
    /** Host address {@code 100::}, port {@code 0}. */
    private final NetAddress host = discardAddress();
    /** Next ephemeral port tried. */
    private int nextEphemeral = FIRST_EPHEMERAL;

    /**
     * Creates a network with no transport.
     */
    public LoopbackNetwork()
    {
        super();
    }

    /**
     * Opens a transport with the default maximum payload ({@link UdpTransport#DEFAULT_MAX_PAYLOAD}).
     *
     * @param port The port, {@link UdpTransport#EPHEMERAL_PORT} for the next free ephemeral port, or in
     *            {@code [1024, 65535]}.
     * @return The transport, open, bound to {@code [100::]:port}.
     * @throws IllegalArgumentException If the port is out of range.
     * @throws NetworkException If the port is already bound, or no ephemeral port is left.
     */
    public Transport open(int port)
    {
        return open(port, UdpTransport.DEFAULT_MAX_PAYLOAD);
    }

    /**
     * Opens a transport.
     *
     * @param port The port, {@link UdpTransport#EPHEMERAL_PORT} for the next free ephemeral port, or in
     *            {@code [1024, 65535]}.
     * @param maxPayload The maximum payload, in bytes, in {@code [512, 1472]}.
     * @return The transport, open, bound to {@code [100::]:port}.
     * @throws IllegalArgumentException If the port or the maximum payload is out of range.
     * @throws NetworkException If the port is already bound, or no ephemeral port is left.
     */
    public Transport open(int port, int maxPayload)
    {
        TransportChecks.checkPort(port);
        TransportChecks.checkMaxPayload(maxPayload);
        final NetAddress address;
        if (port == UdpTransport.EPHEMERAL_PORT)
        {
            address = ephemeral();
        }
        else
        {
            address = host.withPort(port);
            if (transports.containsKey(address))
            {
                throw new NetworkException(ERROR_BOUND + address);
            }
        }
        final LoopbackTransport transport = new LoopbackTransport(this, address, maxPayload);
        transports.put(address, transport);
        return transport;
    }

    /**
     * Copies a datagram to the transport bound to an address, if any; for the broadcast address, to the transport bound
     * to its port.
     *
     * @param datagram The datagram, at most {@link UdpTransport#HIGHEST_MAX_PAYLOAD} bytes.
     * @param from The address of the sender.
     * @param target The destination.
     */
    void deliver(NetWriter datagram, NetAddress from, NetAddress target)
    {
        LoopbackTransport destination = transports.get(target);
        if (destination == null && target.isBroadcast())
        {
            destination = transports.get(host.withPort(target.getPort()));
        }
        if (destination != null)
        {
            destination.receive(pool.obtain(datagram.getBuffer(), datagram.getSize(), from));
        }
    }

    /**
     * Gives a polled or discarded datagram back to the pool.
     *
     * @param datagram The datagram.
     */
    void recycle(Datagram datagram)
    {
        pool.recycle(datagram);
    }

    /**
     * Frees the address of a closed transport.
     *
     * @param address The address.
     */
    void unbind(NetAddress address)
    {
        transports.remove(address);
    }

    /**
     * Returns the next free ephemeral address.
     *
     * @return The address.
     * @throws NetworkException If every ephemeral port is bound.
     */
    private NetAddress ephemeral()
    {
        NetAddress address = host.withPort(nextEphemeral);
        int tried = 1;
        while (transports.containsKey(address) && tried < EPHEMERAL_PORTS)
        {
            address = host.withPort(next(address.getPort()));
            tried++;
        }
        if (transports.containsKey(address))
        {
            throw new NetworkException(ERROR_FULL);
        }
        nextEphemeral = next(address.getPort());
        return address;
    }
}
