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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/**
 * Test {@link LoopbackNetwork} beyond the transport contract: the {@code 100::} addresses, the order of the ephemeral
 * ports, their exhaustion, independent networks and destinations outside the network (REQ-NET-002, REQ-NET-017,
 * ADR-0101).
 */
final class LoopbackNetworkTest
{
    /** Number of ephemeral ports. */
    private static final int EPHEMERAL_PORTS = UdpTransport.HIGHEST_PORT - LoopbackNetwork.FIRST_EPHEMERAL + 1;

    /**
     * Writes a datagram holding an {@code int}.
     *
     * @param value The value.
     * @return The writer.
     */
    private static NetWriter datagram(int value)
    {
        final NetWriter writer = new NetWriter(Integer.BYTES);
        writer.writeInt(value);
        return writer;
    }

    /**
     * Transports are bound to {@code [100::]:port}, ephemeral ports counting up from 49152 and skipping bound ones.
     */
    @Test
    void testAddresses()
    {
        final LoopbackNetwork network = new LoopbackNetwork();
        final Transport server = network.open(UdpTransport.DEFAULT_PORT);
        final Transport bound = network.open(LoopbackNetwork.FIRST_EPHEMERAL + 1);

        assertEquals("[100::]:19880", server.getLocalAddress().toString());
        assertEquals(LoopbackNetwork.FIRST_EPHEMERAL, network.open(0).getLocalAddress().getPort());
        assertEquals(LoopbackNetwork.FIRST_EPHEMERAL + 2, network.open(0).getLocalAddress().getPort());
        assertEquals(LoopbackNetwork.FIRST_EPHEMERAL + 1, bound.getLocalAddress().getPort());
        assertEquals(UdpTransport.DEFAULT_MAX_PAYLOAD, server.getMaxPayload());
        assertEquals(0, server.getSendFailures());
    }

    /**
     * The ephemeral ports go back to the first after the last, and a network with every one bound refuses another.
     */
    @Test
    void testEphemeralExhausted()
    {
        final LoopbackNetwork network = new LoopbackNetwork();
        final Transport first = network.open(0);
        for (int i = 1; i < EPHEMERAL_PORTS; i++)
        {
            network.open(0);
        }

        assertThrows(NetworkException.class, () -> network.open(0));

        first.close();
        assertEquals(LoopbackNetwork.FIRST_EPHEMERAL, network.open(0).getLocalAddress().getPort());
    }

    /**
     * After the last ephemeral port, the search goes back to the first.
     */
    @Test
    void testEphemeralWraps()
    {
        final LoopbackNetwork network = new LoopbackNetwork();
        for (int i = 0; i < EPHEMERAL_PORTS; i++)
        {
            network.open(0).close();
        }

        assertEquals(LoopbackNetwork.FIRST_EPHEMERAL, network.open(0).getLocalAddress().getPort());
    }

    /**
     * Two networks are independent: the same port in both, and no datagram from one to the other.
     */
    @Test
    void testIndependentNetworks()
    {
        final LoopbackNetwork one = new LoopbackNetwork();
        final LoopbackNetwork other = new LoopbackNetwork();
        final Transport a = one.open(UdpTransport.DEFAULT_PORT);
        final Transport b = other.open(UdpTransport.DEFAULT_PORT);
        final Transport sender = other.open(0);
        final NetReader reader = new NetReader(UdpTransport.DEFAULT_MAX_PAYLOAD);

        sender.send(datagram(1), a.getLocalAddress());

        assertEquals(sender.getLocalAddress(), b.poll(reader));
        assertNull(a.poll(reader));
    }

    /**
     * A datagram to the IPv4 broadcast address reaches the transport bound to its port, and is lost when none is
     * (ADR-0110).
     */
    @Test
    void testBroadcast()
    {
        final LoopbackNetwork network = new LoopbackNetwork();
        final Transport server = network.open(UdpTransport.DEFAULT_PORT);
        final Transport other = network.open(UdpTransport.DEFAULT_PORT + 1);
        final Transport sender = network.open(UdpTransport.EPHEMERAL_PORT);

        sender.send(datagram(1), NetAddress.parse("255.255.255.255", UdpTransport.DEFAULT_PORT));
        sender.send(datagram(2), NetAddress.parse("255.255.255.255", UdpTransport.DEFAULT_PORT + 2));

        final NetReader reader = new NetReader(UdpTransport.DEFAULT_MAX_PAYLOAD);
        assertEquals(sender.getLocalAddress(), server.poll(reader));
        assertEquals(1, reader.readInt());
        assertNull(server.poll(reader));
        assertNull(other.poll(reader));
    }

    /**
     * A datagram to an address outside the network, such as a UDP peer, is lost without error.
     */
    @Test
    void testOutsideDestination()
    {
        final LoopbackNetwork network = new LoopbackNetwork();
        final Transport a = network.open(UdpTransport.DEFAULT_PORT);

        a.send(datagram(1), NetAddress.parse("127.0.0.1", UdpTransport.DEFAULT_PORT));

        assertNull(a.poll(new NetReader(UdpTransport.DEFAULT_MAX_PAYLOAD)));
        assertEquals(0, a.getSendFailures());
    }
}
