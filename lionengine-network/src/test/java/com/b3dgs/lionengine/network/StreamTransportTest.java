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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Clock;

/**
 * Test {@link StreamTransport} beyond the transport contract: a session of {@code network} over TCP beside UDP, a
 * datagram read in parts, an oversized datagram skipped over several reads, a wrong opening, a connection closed by
 * its peer, the bound of the connections, a full output buffer and the wildcard address (REQ-NET-018, ADR-0400).
 */
final class StreamTransportTest
{
    /** Longest wait, in nanoseconds. */
    private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(5L);
    /** Pause between two polls, in nanoseconds. */
    private static final long PAUSE = TimeUnit.MILLISECONDS.toNanos(1L);
    /** Local IPv4 loopback address. */
    private static final String LOOPBACK = "127.0.0.1";
    /** Value written in the datagrams. */
    private static final int VALUE = 0x5EA1_0C0D;
    /**
     * First port announced by the raw peers: below the ports a system gives to a socket bound to port 0 (from 32,768
     * on Linux, from 49,152 elsewhere), so that the address a raw peer announces is never that of a transport of the
     * test, which a send would then reach through the raw connection.
     */
    private static final int RAW_PORT = 20_000;
    /** Size of an oversized datagram. */
    private static final int OVERSIZED = 900;
    /** Sends at most before the output buffer is full. */
    private static final int FLOOD = 1_000_000;

    /**
     * Writes a datagram holding an {@code int}.
     *
     * @param value The value.
     * @return The writer.
     */
    private static NetWriter datagram(int value)
    {
        final NetWriter writer = new NetWriter(UdpTransport.HIGHEST_MAX_PAYLOAD);
        writer.writeInt(value);
        return writer;
    }

    /** Transports and channels opened by the test, closed after it. */
    private final List<AutoCloseable> opened = new ArrayList<>();

    /**
     * Closes what the test opened.
     *
     * @throws Exception If a close fails.
     */
    @AfterEach
    void closeOpened() throws Exception
    {
        for (int i = opened.size() - 1; i >= 0; i--)
        {
            opened.get(i).close();
        }
    }

    /**
     * Opens a transport on the loopback address, closed after the test.
     *
     * @param maxPayload The maximum payload.
     * @return The transport.
     */
    private StreamTransport open(int maxPayload)
    {
        final StreamTransport transport = StreamTransport.open(NetAddress.parse(LOOPBACK, UdpTransport.EPHEMERAL_PORT),
                                                               maxPayload);
        opened.add(transport);
        return transport;
    }

    /**
     * Opens a raw TCP connection to a transport, blocking, closed after the test.
     *
     * @param transport The transport.
     * @return The channel.
     * @throws IOException If the connection fails.
     */
    private SocketChannel raw(StreamTransport transport) throws IOException
    {
        final SocketChannel channel = SocketChannel.open(transport.getLocalAddress().getSocketAddress());
        opened.add(channel);
        return channel;
    }

    /**
     * Writes bytes on a raw channel.
     *
     * @param channel The channel.
     * @param bytes The bytes, each an unsigned byte value.
     * @throws IOException If the write fails.
     */
    private static void write(SocketChannel channel, int... bytes) throws IOException
    {
        final ByteBuffer buffer = ByteBuffer.allocate(bytes.length);
        for (final int value : bytes)
        {
            buffer.put((byte) value);
        }
        buffer.flip();
        while (buffer.hasRemaining())
        {
            channel.write(buffer);
        }
    }

    /**
     * Polls a transport until a datagram arrives, the other transports of the test writing what they hold.
     *
     * @param transport The transport.
     * @param reader The reader.
     * @return The sender, {@code null} after the timeout.
     */
    private NetAddress receive(Transport transport, NetReader reader)
    {
        NetAddress sender = transport.poll(reader);
        final long start = System.nanoTime();
        while (sender == null && System.nanoTime() - start < TIMEOUT)
        {
            for (int i = 0; i < opened.size(); i++)
            {
                if (opened.get(i) instanceof final StreamTransport other)
                {
                    other.flush();
                }
            }
            LockSupport.parkNanos(PAUSE);
            sender = transport.poll(reader);
        }
        return sender;
    }

    /**
     * Polls a transport during a short wait, expecting nothing.
     *
     * @param transport The transport.
     * @param reader The reader.
     */
    private static void assertNothing(Transport transport, NetReader reader)
    {
        final long start = System.nanoTime();
        while (System.nanoTime() - start < TimeUnit.MILLISECONDS.toNanos(100L))
        {
            assertNull(transport.poll(reader));
            LockSupport.parkNanos(PAUSE);
        }
    }

    /**
     * Polls a transport until its connection count is reached.
     *
     * @param transport The transport.
     * @param count The expected count.
     */
    private static void awaitConnections(StreamTransport transport, int count)
    {
        final NetReader reader = new NetReader(transport.getMaxPayload());
        final long start = System.nanoTime();
        while (transport.getConnectionCount() != count && System.nanoTime() - start < TIMEOUT)
        {
            transport.poll(reader);
            LockSupport.parkNanos(PAUSE);
        }
        assertEquals(count, transport.getConnectionCount());
    }

    /**
     * A client over TCP joins a server that also listens on UDP, and both exchange reliable messages.
     */
    @Test
    void testSessionBesideUdp()
    {
        final Clock time = System::nanoTime;
        final ServerConfig config = new ServerConfig(SessionRig.SERVER_NAME, SessionRig.GAME, SessionRig.VERSION)
                                                                                                                .withMessageTypes(TestMessages.all());
        final NetworkServer server = new NetworkServer(config,
                                                       UdpTransport.open(NetAddress.parse(LOOPBACK, 0),
                                                                         UdpTransport.DEFAULT_MAX_PAYLOAD),
                                                       time);
        opened.add(server);
        final StreamTransport tcp = StreamTransport.open(NetAddress.parse(LOOPBACK, 0), UdpTransport.DEFAULT_MAX_PAYLOAD);
        server.addTransport(tcp);
        final StreamTransport clientTransport = open(UdpTransport.DEFAULT_MAX_PAYLOAD);
        final NetworkClient client = new NetworkClient(new ClientConfig(tcp.getLocalAddress(),
                                                                        "Editor",
                                                                        SessionRig.GAME,
                                                                        SessionRig.VERSION).withMessageTypes(TestMessages.all()),
                                                       clientTransport,
                                                       time);
        opened.add(client);
        final List<String> atServer = new ArrayList<>();
        final List<String> atClient = new ArrayList<>();
        server.addMessageListener(TestMessages.TEXT, (sender, text) -> atServer.add(text));
        client.addMessageListener(TestMessages.TEXT, (sender, text) -> atClient.add(text));

        client.connect();
        final long start = System.nanoTime();
        boolean sent = false;
        while ((atServer.isEmpty() || atClient.isEmpty()) && System.nanoTime() - start < TIMEOUT)
        {
            server.update();
            client.update();
            if (!sent && server.getConnectionCount() == 1)
            {
                client.send(TestMessages.TEXT, "to server");
                server.sendToAll(TestMessages.TEXT, "to client");
                sent = true;
            }
            LockSupport.parkNanos(PAUSE);
        }

        assertEquals(List.of("to server"), atServer);
        assertEquals(List.of("to client"), atClient);
        assertEquals(1, server.getConnectionCount());
    }

    /**
     * A datagram whose bytes arrive in several reads is returned whole, from the host and announced port.
     *
     * @throws IOException If the raw connection fails.
     */
    @Test
    void testDatagramInParts() throws IOException
    {
        final StreamTransport transport = open(UdpTransport.DEFAULT_MAX_PAYLOAD);
        final NetReader reader = new NetReader(transport.getMaxPayload());
        final SocketChannel channel = raw(transport);

        write(channel, 0x4C, 0x53, RAW_PORT >>> 8, RAW_PORT & 0xFF, 0);
        assertNothing(transport, reader);
        write(channel, 2, 7);
        assertNothing(transport, reader);
        write(channel, 9);

        assertEquals(NetAddress.parse(LOOPBACK, RAW_PORT), receive(transport, reader));
        assertEquals(2, reader.getSize());
        assertEquals(7, reader.readByte());
        assertEquals(9, reader.readByte());
    }

    /**
     * A datagram larger than the maximum payload is skipped across several reads and counted, the next one read.
     *
     * @throws IOException If the raw connection fails.
     */
    @Test
    void testOversizedInParts() throws IOException
    {
        final StreamTransport transport = open(UdpTransport.LOWEST_MAX_PAYLOAD);
        final NetReader reader = new NetReader(transport.getMaxPayload());
        final SocketChannel channel = raw(transport);
        write(channel, 0x4C, 0x53, RAW_PORT >>> 8, RAW_PORT & 0xFF, OVERSIZED >>> 8, OVERSIZED & 0xFF);
        write(channel, new int[OVERSIZED / 2]);
        assertNothing(transport, reader);
        write(channel, new int[OVERSIZED - OVERSIZED / 2]);
        write(channel, 0, 1, 5);

        assertNotNull(receive(transport, reader));
        assertEquals(5, reader.readByte());
        assertEquals(1, transport.getOversizedDrops());
    }

    /**
     * A connection whose opening is wrong is closed, and nothing is returned.
     *
     * @throws IOException If the raw connection fails.
     */
    @Test
    void testWrongOpening() throws IOException
    {
        final StreamTransport transport = open(UdpTransport.DEFAULT_MAX_PAYLOAD);
        final NetReader reader = new NetReader(transport.getMaxPayload());
        final SocketChannel channel = raw(transport);
        write(channel, 1, 2, 3, 4, 0, 1, 5);

        assertNothing(transport, reader);
        assertEquals(0, transport.getConnectionCount());
        assertEquals(-1, channel.read(ByteBuffer.allocate(1)));
    }

    /**
     * A second connection that announces the address of a live one is refused: its datagram is not read, and a
     * datagram sent to that address still goes to the first peer (ADR-0474).
     *
     * @throws IOException If a raw connection fails.
     */
    @Test
    void testAnnouncedAddressHeld() throws IOException
    {
        final StreamTransport transport = open(UdpTransport.DEFAULT_MAX_PAYLOAD);
        final StreamTransport peer = open(UdpTransport.DEFAULT_MAX_PAYLOAD);
        final NetReader reader = new NetReader(transport.getMaxPayload());
        final int port = peer.getLocalAddress().getPort();
        peer.send(datagram(VALUE), transport.getLocalAddress());
        assertEquals(peer.getLocalAddress(), receive(transport, reader));

        final SocketChannel thief = raw(transport);
        write(thief, 0x4C, 0x53, port >>> 8, port & 0xFF, 0, 1, 7);

        assertNothing(transport, reader);
        assertEquals(1, transport.getConnectionCount());
        assertEquals(1, transport.getRefusedConnections());
        assertEquals(-1, thief.read(ByteBuffer.allocate(1)));
        transport.send(datagram(VALUE + 1), peer.getLocalAddress());
        assertEquals(transport.getLocalAddress(), receive(peer, reader));
        assertEquals(VALUE + 1, reader.readInt());
    }

    /**
     * A peer whose connection ended is not refused when it comes back with the address it announced before, even when
     * the transport did not see the end of the first connection yet.
     *
     * @throws IOException If a raw connection fails.
     */
    @Test
    void testAnnouncedAddressReleased() throws IOException
    {
        final StreamTransport transport = open(UdpTransport.DEFAULT_MAX_PAYLOAD);
        final NetReader reader = new NetReader(transport.getMaxPayload());
        final NetAddress peer = NetAddress.parse(LOOPBACK, RAW_PORT);
        final SocketChannel first = raw(transport);
        write(first, 0x4C, 0x53, RAW_PORT >>> 8, RAW_PORT & 0xFF, 0, 1, 7);
        assertEquals(peer, receive(transport, reader));

        first.close();
        final SocketChannel second = raw(transport);
        write(second, 0x4C, 0x53, RAW_PORT >>> 8, RAW_PORT & 0xFF, 0, 1, 9);

        assertEquals(peer, receive(transport, reader));
        assertEquals(9, reader.readByte());
        assertEquals(0, transport.getRefusedConnections());
        assertEquals(1, transport.getConnectionCount());
    }

    /**
     * Two transports that open a connection to each other before any of them polls may lose their first datagrams; sent
     * again, as a session does, they pass both ways.
     */
    @Test
    void testOpenedByBoth()
    {
        final StreamTransport a = open(UdpTransport.DEFAULT_MAX_PAYLOAD);
        final StreamTransport b = open(UdpTransport.DEFAULT_MAX_PAYLOAD);
        final NetReader reader = new NetReader(a.getMaxPayload());
        final long start = System.nanoTime();
        boolean atA = false;
        boolean atB = false;
        while (!(atA && atB) && System.nanoTime() - start < TIMEOUT)
        {
            a.send(datagram(VALUE), b.getLocalAddress());
            b.send(datagram(VALUE), a.getLocalAddress());
            atA |= b.getLocalAddress().equals(a.poll(reader));
            atB |= a.getLocalAddress().equals(b.poll(reader));
            LockSupport.parkNanos(PAUSE);
        }

        assertTrue(atA);
        assertTrue(atB);
    }

    /**
     * A connection closed by its peer is dropped; a later datagram to that peer opens a new one.
     */
    @Test
    void testClosedByPeer()
    {
        final StreamTransport a = open(UdpTransport.DEFAULT_MAX_PAYLOAD);
        final StreamTransport b = open(UdpTransport.DEFAULT_MAX_PAYLOAD);
        final NetReader reader = new NetReader(b.getMaxPayload());
        a.send(datagram(VALUE), b.getLocalAddress());
        assertEquals(a.getLocalAddress(), receive(b, reader));
        assertEquals(1, a.getConnectionCount());

        b.close();
        awaitConnections(a, 0);

        final StreamTransport again = StreamTransport.open(b.getLocalAddress(), UdpTransport.DEFAULT_MAX_PAYLOAD);
        opened.add(again);
        a.send(datagram(VALUE + 1), again.getLocalAddress());
        assertEquals(a.getLocalAddress(), receive(again, reader));
        assertEquals(VALUE + 1, reader.readInt());
        assertEquals(0, a.getSendFailures());
    }

    /**
     * Fills a transport with raw connections.
     *
     * @param transport The transport.
     * @param used {@code true} to send a datagram through each connection.
     * @return The connections, in their order.
     * @throws IOException If a raw connection fails.
     */
    private List<SocketChannel> fill(StreamTransport transport, boolean used) throws IOException
    {
        final List<SocketChannel> channels = new ArrayList<>();
        final NetReader reader = new NetReader(transport.getMaxPayload());
        for (int i = 0; i < StreamTransport.MAX_CONNECTIONS; i++)
        {
            final SocketChannel channel = raw(transport);
            channels.add(channel);
            if (used)
            {
                write(channel, 0x4C, 0x53, RAW_PORT + i >>> 8, RAW_PORT + i & 0xFF, 0, 1, 7);
                assertNotNull(receive(transport, reader));
            }
            awaitConnections(transport, i + 1);
        }
        return channels;
    }

    /**
     * Connections that never sent a datagram do not lock the transport: a new peer takes the place of the oldest one,
     * and its datagram arrives (ADR-0466).
     *
     * @throws IOException If a raw connection fails.
     */
    @Test
    void testIdleConnectionsReleased() throws IOException
    {
        final StreamTransport transport = open(UdpTransport.DEFAULT_MAX_PAYLOAD);
        final List<SocketChannel> idle = fill(transport, false);
        final StreamTransport peer = open(UdpTransport.DEFAULT_MAX_PAYLOAD);
        final NetReader reader = new NetReader(transport.getMaxPayload());

        peer.send(datagram(VALUE), transport.getLocalAddress());

        assertEquals(peer.getLocalAddress(), receive(transport, reader));
        assertEquals(VALUE, reader.readInt());
        assertEquals(StreamTransport.MAX_CONNECTIONS, transport.getConnectionCount());
        assertEquals(-1, idle.get(0).read(ByteBuffer.allocate(1)));
    }

    /**
     * A transport full of idle connections still opens one to a peer it sends to; full of used ones, the datagram is
     * counted as not sent.
     *
     * @throws IOException If a raw connection fails.
     */
    @Test
    void testSendWhenFull() throws IOException
    {
        final StreamTransport idle = open(UdpTransport.DEFAULT_MAX_PAYLOAD);
        fill(idle, false);
        final StreamTransport used = open(UdpTransport.DEFAULT_MAX_PAYLOAD);
        fill(used, true);
        final StreamTransport peer = open(UdpTransport.DEFAULT_MAX_PAYLOAD);
        final NetReader reader = new NetReader(peer.getMaxPayload());

        idle.send(datagram(VALUE), peer.getLocalAddress());
        used.send(datagram(VALUE), peer.getLocalAddress());

        assertEquals(idle.getLocalAddress(), receive(peer, reader));
        assertEquals(0, idle.getSendFailures());
        assertEquals(1, used.getSendFailures());
        assertEquals(StreamTransport.MAX_CONNECTIONS, used.getConnectionCount());
        assertNull(used.getAcceptFailure());
    }

    /**
     * A datagram to an address the system refuses to reach is counted, never thrown, whether the system refuses the
     * connection at once (Linux) or when it is finished (Windows).
     */
    @Test
    void testSendToRefusedAddress()
    {
        final StreamTransport transport = open(UdpTransport.DEFAULT_MAX_PAYLOAD);

        transport.send(datagram(VALUE), NetAddress.BROADCAST.withPort(RAW_PORT));
        awaitConnections(transport, 0);

        assertEquals(1, transport.getSendFailures());
    }

    /**
     * The datagrams sent to a port where nothing listens are counted when their connection fails, each once.
     *
     * @throws IOException If the port cannot be found.
     */
    @Test
    void testSendToClosedPort() throws IOException
    {
        final StreamTransport transport = open(UdpTransport.DEFAULT_MAX_PAYLOAD);
        final NetAddress nobody;
        try (ServerSocketChannel listening = ServerSocketChannel.open())
        {
            listening.bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
            nobody = NetAddress.parse(LOOPBACK, listening.socket().getLocalPort());
        }

        transport.send(datagram(VALUE), nobody);
        transport.send(datagram(VALUE), nobody);
        awaitConnections(transport, 0);

        assertEquals(2, transport.getSendFailures());
    }

    /**
     * A connection accepted beyond {@link StreamTransport#MAX_CONNECTIONS} used ones is closed at once.
     *
     * @throws IOException If a raw connection fails.
     */
    @Test
    void testMaxConnections() throws IOException
    {
        final StreamTransport transport = open(UdpTransport.DEFAULT_MAX_PAYLOAD);
        fill(transport, true);
        final SocketChannel beyond = raw(transport);

        assertNothing(transport, new NetReader(transport.getMaxPayload()));
        assertEquals(-1, beyond.read(ByteBuffer.allocate(1)));
        assertNothing(transport, new NetReader(transport.getMaxPayload()));
        assertEquals(StreamTransport.MAX_CONNECTIONS, transport.getConnectionCount());
    }

    /**
     * A datagram that does not fit in the output buffer of a connection whose peer reads nothing is counted, never
     * sent in part.
     *
     * @throws IOException If the raw connection fails.
     */
    @Test
    void testOutputFull() throws IOException
    {
        final StreamTransport transport = open(UdpTransport.HIGHEST_MAX_PAYLOAD);
        final SocketChannel channel = raw(transport);
        write(channel, 0x4C, 0x53, RAW_PORT >>> 8, RAW_PORT & 0xFF);
        awaitConnections(transport, 1);
        final NetAddress peer = NetAddress.parse(LOOPBACK, RAW_PORT);
        final NetWriter writer = new NetWriter(UdpTransport.HIGHEST_MAX_PAYLOAD);
        for (int i = 0; i < UdpTransport.HIGHEST_MAX_PAYLOAD; i++)
        {
            writer.writeByte((byte) i);
        }
        int sends = 0;
        while (transport.getSendFailures() == 0 && sends < FLOOD)
        {
            transport.send(writer, peer);
            sends++;
        }

        assertTrue(transport.getSendFailures() > 0);
    }

    /**
     * A transport opened on every interface listens on its port, reached through the loopback address.
     */
    @Test
    void testWildcard()
    {
        final StreamTransport wildcard = StreamTransport.open(UdpTransport.EPHEMERAL_PORT,
                                                              UdpTransport.DEFAULT_MAX_PAYLOAD);
        opened.add(wildcard);
        final StreamTransport a = open(UdpTransport.DEFAULT_MAX_PAYLOAD);
        final NetReader reader = new NetReader(wildcard.getMaxPayload());

        a.send(datagram(VALUE), NetAddress.parse(LOOPBACK, wildcard.getLocalAddress().getPort()));

        assertEquals(a.getLocalAddress(), receive(wildcard, reader));
        assertEquals(VALUE, reader.readInt());
    }

    /**
     * A missing local address and a port or payload out of range are refused.
     */
    @Test
    void testRefused()
    {
        final NetAddress local = NetAddress.parse(LOOPBACK, 1);
        assertThrows(IllegalArgumentException.class,
                     () -> StreamTransport.open(null, UdpTransport.DEFAULT_MAX_PAYLOAD));
        assertThrows(IllegalArgumentException.class,
                     () -> StreamTransport.open(local, UdpTransport.DEFAULT_MAX_PAYLOAD));
        assertThrows(IllegalArgumentException.class, () -> StreamTransport.open(0, 1));
    }
}
