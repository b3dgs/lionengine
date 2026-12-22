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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.DatagramChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

/**
 * Test {@link UdpTransport} beyond the transport contract: the wildcard address, IPv6, datagrams of a foreign program
 * above the highest maximum payload, refused sends, the sender cache and its clearing, and bind failures
 * (REQ-NET-002, REQ-NET-016, ADR-0039 section 1, ADR-0101).
 */
final class UdpTransportTest
{
    /** Longest wait for a datagram, in nanoseconds. */
    private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(5L);
    /** Pause between two polls, in nanoseconds. */
    private static final long PAUSE = TimeUnit.MILLISECONDS.toNanos(1L);
    /** Local IPv4 loopback address. */
    private static final String LOOPBACK = "127.0.0.1";
    /** Size of a foreign datagram above the highest maximum payload. */
    private static final int FOREIGN = 2000;
    /** Value written in the datagrams. */
    private static final int VALUE = 0x0BAD_CAFE;

    /**
     * Opens a raw channel bound to an ephemeral port of the IPv4 loopback address.
     *
     * @return The channel.
     * @throws IOException If the channel cannot be opened.
     */
    private static DatagramChannel raw() throws IOException
    {
        final DatagramChannel channel = DatagramChannel.open();
        channel.socket().bind(new InetSocketAddress(LOOPBACK, 0));
        return channel;
    }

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
     * Polls until a datagram arrives.
     *
     * @param transport The transport.
     * @param into The reader.
     * @return The sender, {@code null} if nothing arrived before the timeout.
     */
    private static NetAddress receive(Transport transport, NetReader into)
    {
        NetAddress sender = transport.poll(into);
        final long start = System.nanoTime();
        while (sender == null && System.nanoTime() - start < TIMEOUT)
        {
            LockSupport.parkNanos(PAUSE);
            sender = transport.poll(into);
        }
        return sender;
    }

    /** Transports and channels opened by the test, closed after it. */
    private final List<AutoCloseable> opened = new ArrayList<>();
    /** Reader of the tests. */
    private final NetReader reader = new NetReader(UdpTransport.HIGHEST_MAX_PAYLOAD);

    /**
     * Closes what the test opened.
     *
     * @throws Exception If a channel cannot be closed.
     */
    @AfterEach
    void closeOpened() throws Exception
    {
        for (int i = 0; i < opened.size(); i++)
        {
            opened.get(i).close();
        }
    }

    /**
     * Keeps a transport or channel to close after the test.
     *
     * @param <T> The type.
     * @param closeable The transport or channel.
     * @return The transport or channel.
     */
    private <T extends AutoCloseable> T keep(T closeable)
    {
        opened.add(closeable);
        return closeable;
    }

    /**
     * A transport on the wildcard address receives on the loopback address; the default maximum payload applies.
     */
    @Test
    void testWildcard()
    {
        final Transport server = keep(UdpTransport.open(UdpTransport.EPHEMERAL_PORT));
        final int port = server.getLocalAddress().getPort();
        final Transport client = keep(UdpTransport.open(NetAddress.parse(LOOPBACK, 0),
                                                        UdpTransport.DEFAULT_MAX_PAYLOAD));

        client.send(datagram(VALUE), NetAddress.parse(LOOPBACK, port));

        assertEquals(client.getLocalAddress(), receive(server, reader));
        assertEquals(VALUE, reader.readInt());
        assertEquals(UdpTransport.DEFAULT_MAX_PAYLOAD, server.getMaxPayload());
        assertNotEquals(0, port);
    }

    /**
     * Two transports exchange over the IPv6 loopback address, where the system has one.
     */
    @Test
    void testIpv6()
    {
        final NetAddress local = NetAddress.parse("::1", 0);
        final Transport a;
        try
        {
            a = keep(UdpTransport.open(local, UdpTransport.DEFAULT_MAX_PAYLOAD));
        }
        catch (final NetworkException exception)
        {
            Assumptions.abort("No IPv6 loopback address: " + exception.getMessage());
            return;
        }
        final Transport b = keep(UdpTransport.open(local, UdpTransport.DEFAULT_MAX_PAYLOAD));

        a.send(datagram(VALUE), b.getLocalAddress());

        final NetAddress sender = receive(b, reader);
        assertEquals(a.getLocalAddress(), sender);
        assertEquals("::1", sender.getHost());
    }

    /**
     * A datagram above the highest maximum payload, sent by a foreign program, is dropped and counted, and the next
     * one arrives.
     *
     * @throws IOException If the raw channel fails.
     */
    @Test
    void testForeignOversized() throws IOException
    {
        final Transport transport = keep(UdpTransport.open(NetAddress.parse(LOOPBACK, 0),
                                                           UdpTransport.HIGHEST_MAX_PAYLOAD));
        final DatagramChannel foreign = keep(raw());
        final InetSocketAddress target = transport.getLocalAddress().getSocketAddress();

        foreign.send(ByteBuffer.allocate(FOREIGN), target);
        foreign.send(ByteBuffer.allocate(UdpTransport.HIGHEST_MAX_PAYLOAD + 1), target);
        foreign.send(ByteBuffer.allocate(UdpTransport.HIGHEST_MAX_PAYLOAD), target);

        assertNotNull(receive(transport, reader));
        assertEquals(UdpTransport.HIGHEST_MAX_PAYLOAD, reader.getSize());
        assertEquals(2, transport.getOversizedDrops());
    }

    /**
     * One poll drops a bounded number of oversized datagrams, the next polls return what waits after them.
     *
     * @throws IOException If the raw channel fails.
     */
    @Test
    void testPollBounded() throws IOException
    {
        final UdpTransport transport = keep(UdpTransport.open(NetAddress.parse(LOOPBACK, 0),
                                                              UdpTransport.LOWEST_MAX_PAYLOAD));
        final DatagramChannel foreign = keep(raw());
        final InetSocketAddress target = transport.getLocalAddress().getSocketAddress();
        int drops = 0;
        for (int i = 0; i < UdpTransport.MAX_DROPS + 1; i++)
        {
            foreign.send(ByteBuffer.allocate(UdpTransport.LOWEST_MAX_PAYLOAD + 1), target);
        }
        foreign.send(ByteBuffer.allocate(1), target);

        NetAddress sender = null;
        final long start = System.nanoTime();
        while (sender == null && System.nanoTime() - start < TIMEOUT)
        {
            sender = transport.poll(reader);
            assertTrue(transport.getOversizedDrops() - drops <= UdpTransport.MAX_DROPS);
            drops = transport.getOversizedDrops();
        }

        assertNotNull(sender);
        assertEquals(1, reader.getSize());
        assertEquals(UdpTransport.MAX_DROPS + 1, drops);
    }

    /**
     * A datagram the system refuses to send is counted with its failure, not thrown.
     */
    @Test
    void testSendFailure()
    {
        final UdpTransport transport = keep(UdpTransport.open(NetAddress.parse(LOOPBACK, 0),
                                                              UdpTransport.DEFAULT_MAX_PAYLOAD));
        assertNull(transport.getSendFailure());

        transport.send(datagram(VALUE), NetAddress.parse("100::1", UdpTransport.DEFAULT_PORT));

        assertEquals(1, transport.getSendFailures());
        assertNotNull(transport.getSendFailure());
    }

    /**
     * A sender seen again gives the same address instance; more senders than the cache holds clear it, and each
     * sender is still reported right.
     *
     * @throws IOException If a raw channel fails.
     */
    @Test
    void testSenderCache() throws IOException
    {
        final Transport transport = keep(UdpTransport.open(NetAddress.parse(LOOPBACK, 0),
                                                           UdpTransport.DEFAULT_MAX_PAYLOAD));
        final InetSocketAddress target = transport.getLocalAddress().getSocketAddress();
        final List<DatagramChannel> senders = new ArrayList<>();
        for (int i = 0; i <= UdpTransport.SENDER_CACHE; i++)
        {
            senders.add(keep(raw()));
        }

        final List<NetAddress> first = new ArrayList<>();
        for (int i = 0; i < senders.size(); i++)
        {
            final DatagramChannel sender = senders.get(i);
            sender.send(ByteBuffer.allocate(1), target);
            final NetAddress address = receive(transport, reader);
            assertEquals(NetAddress.of((InetSocketAddress) sender.socket().getLocalSocketAddress()), address);
            first.add(address);
        }

        senders.get(senders.size() - 1).send(ByteBuffer.allocate(1), target);
        assertSame(first.get(first.size() - 1), receive(transport, reader));
        senders.get(0).send(ByteBuffer.allocate(1), target);
        final NetAddress again = receive(transport, reader);
        assertEquals(first.get(0), again);
        assertNotSame(first.get(0), again);
    }

    /**
     * A port in use is a network failure with its cause, and the socket is released; a missing local address is
     * refused.
     */
    @Test
    void testBindFailure()
    {
        final Transport a = keep(UdpTransport.open(NetAddress.parse(LOOPBACK, 0), UdpTransport.DEFAULT_MAX_PAYLOAD));
        final NetAddress taken = a.getLocalAddress();

        final NetworkException failure = assertThrows(NetworkException.class,
                                                      () -> UdpTransport.open(taken, UdpTransport.DEFAULT_MAX_PAYLOAD));

        assertInstanceOf(IOException.class, failure.getCause());
        assertTrue(failure.getMessage().contains(taken.toString()), failure.getMessage());
        assertThrows(IllegalArgumentException.class, () -> UdpTransport.open(null, UdpTransport.DEFAULT_MAX_PAYLOAD));
        assertThrows(IllegalArgumentException.class, () -> UdpTransport.open(1));
    }

    /**
     * A local address that is not on the machine cannot be bound.
     */
    @Test
    void testBindForeignAddress()
    {
        final NetAddress foreign = NetAddress.parse("192.0.2.1", 0);

        assertThrows(NetworkException.class, () -> UdpTransport.open(foreign, UdpTransport.DEFAULT_MAX_PAYLOAD));
    }
}
