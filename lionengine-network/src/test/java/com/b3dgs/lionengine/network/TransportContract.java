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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Contract suite of {@link Transport} (REQ-NET-002, REQ-NET-016, REQ-NET-017, ADR-0039 section 1, ADR-0045, ADR-0101).
 *
 * <p>
 * Published in the {@code network} test JAR: every transport binds it by extending this class and opening transports
 * on one network (the local loopback interface for UDP, one {@link LoopbackNetwork} for the loopback transports). The
 * suite checks sending and polling with the sender's address, replies, order and count on a reliable local network,
 * the same sender instance for a known sender, the copy of the datagram sent, empty and maximum datagrams, the
 * refusal of an oversized datagram at sending and its drop and count at receiving, the argument checks, ports
 * (explicit, ephemeral, in use, out of range), maximum payloads out of range, the reader left unchanged when nothing
 * waits, and closing (idempotent, refusals after, port freed, waiting datagrams discarded). A transport that delivers
 * at the next poll ({@link #isImmediate()}) is polled once; another one is polled until the datagram arrives, at most
 * five seconds, and polled during 0.1 s where nothing must arrive.
 * </p>
 *
 * @since 11.0.0
 */
public abstract class TransportContract
{
    /** Longest wait for a datagram on a transport that is not immediate, in nanoseconds. */
    private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(5L);
    /** Wait during which nothing must arrive on a transport that is not immediate, in nanoseconds. */
    private static final long GRACE = TimeUnit.MILLISECONDS.toNanos(100L);
    /** Pause between two polls of a transport that is not immediate, in nanoseconds. */
    private static final long PAUSE = TimeUnit.MILLISECONDS.toNanos(1L);
    /** Datagrams of the order test. */
    private static final int DATAGRAMS = 100;
    /** Value written in the datagrams. */
    private static final int VALUE = 0x4C10_0E11;
    /** Size of the datagram the receiver of the oversized test refuses. */
    private static final int OVERSIZED = 1000;

    /**
     * Writes a datagram holding an {@code int}.
     *
     * @param value The value.
     * @return The writer.
     */
    private static NetWriter datagram(int value)
    {
        final NetWriter writer = new NetWriter(UdpTransport.HIGHEST_MAX_PAYLOAD + 1);
        writer.writeInt(value);
        return writer;
    }

    /**
     * Writes a datagram of a size, its bytes counting up from a value.
     *
     * @param size The size, in bytes.
     * @param first The first byte.
     * @return The writer.
     */
    private static NetWriter datagram(int size, int first)
    {
        final NetWriter writer = new NetWriter(UdpTransport.HIGHEST_MAX_PAYLOAD + 1);
        for (int i = 0; i < size; i++)
        {
            writer.writeByte((byte) (first + i));
        }
        return writer;
    }

    /** Transports opened by the test, closed after it. */
    private final List<Transport> opened = new ArrayList<>();

    /**
     * Opens a transport on the network of the suite.
     *
     * @param port The port, {@link UdpTransport#EPHEMERAL_PORT} for an ephemeral port; may be out of range, so that
     *            the transport refuses it.
     * @param maxPayload The maximum payload, in bytes; may be out of range, so that the transport refuses it.
     * @return The transport.
     */
    protected abstract Transport create(int port, int maxPayload);

    /**
     * Returns an address of the network of the suite.
     *
     * @param port The port.
     * @return The address, where a transport created with this port is bound.
     */
    protected abstract NetAddress address(int port);

    /**
     * Tells whether a datagram sent is returned by the next poll of its destination.
     *
     * @return {@code true} by default; {@code false} for a transport whose delivery takes real time, such as UDP.
     */
    protected boolean isImmediate()
    {
        return true;
    }

    /**
     * Lets a transport that is not polled write what it holds, called on each transport opened while a test waits for
     * a datagram: nothing by default, as a sent datagram leaves at once; a transport that may hold a datagram until its
     * next send or poll writes it.
     *
     * @param transport The transport.
     */
    protected void flush(Transport transport)
    {
        // Nothing held by default
    }

    /**
     * Closes the transports opened by the test.
     */
    @AfterEach
    final void closeOpened()
    {
        for (int i = 0; i < opened.size(); i++)
        {
            opened.get(i).close();
        }
    }

    /**
     * Opens a transport and closes it after the test.
     *
     * @param port The port.
     * @param maxPayload The maximum payload, in bytes.
     * @return The transport.
     */
    protected final Transport open(int port, int maxPayload)
    {
        final Transport transport = create(port, maxPayload);
        opened.add(transport);
        return transport;
    }

    /**
     * Opens a transport on an ephemeral port with the default maximum payload, closed after the test.
     *
     * @return The transport.
     */
    protected final Transport open()
    {
        return open(UdpTransport.EPHEMERAL_PORT, UdpTransport.DEFAULT_MAX_PAYLOAD);
    }

    /**
     * Polls a transport until a datagram arrives: once for an immediate transport, until the timeout otherwise.
     *
     * @param transport The transport.
     * @param into The reader.
     * @return The sender, {@code null} if nothing arrived.
     */
    protected final NetAddress receive(Transport transport, NetReader into)
    {
        NetAddress sender = transport.poll(into);
        final long start = System.nanoTime();
        while (sender == null && !isImmediate() && System.nanoTime() - start < TIMEOUT)
        {
            for (int i = 0; i < opened.size(); i++)
            {
                flush(opened.get(i));
            }
            LockSupport.parkNanos(PAUSE);
            sender = transport.poll(into);
        }
        return sender;
    }

    /**
     * Waits until a datagram just sent has reached the queue of its receiver, without polling it: nothing for an
     * immediate transport, the short wait otherwise. A datagram still on its way when its receiver closes would reach
     * the next transport opened on the same port (seen on macOS, where the loopback delivers after the send returns).
     */
    protected final void settle()
    {
        if (!isImmediate())
        {
            LockSupport.parkNanos(GRACE);
        }
    }

    /**
     * Asserts that nothing arrives: one poll for an immediate transport, polls during a short wait otherwise.
     *
     * @param transport The transport.
     * @param into The reader.
     */
    protected final void assertNothing(Transport transport, NetReader into)
    {
        assertNull(transport.poll(into));
        final long start = System.nanoTime();
        while (!isImmediate() && System.nanoTime() - start < GRACE)
        {
            LockSupport.parkNanos(PAUSE);
            assertNull(transport.poll(into));
        }
    }

    /**
     * A datagram is returned once with its sender, bytes and size, the reader positioned on its first byte.
     */
    @Test
    void testSendPoll()
    {
        final Transport a = open();
        final Transport b = open();
        final NetReader reader = new NetReader(b.getMaxPayload());
        final NetWriter writer = datagram(VALUE);
        writer.writeBoolean(true);

        a.send(writer, b.getLocalAddress());

        assertEquals(a.getLocalAddress(), receive(b, reader));
        assertEquals(Integer.BYTES + 1, reader.getSize());
        assertEquals(0, reader.getPosition());
        assertEquals(VALUE, reader.readInt());
        assertTrue(reader.readBoolean());
        assertNothing(b, reader);
        assertEquals(0, a.getSendFailures());
    }

    /**
     * The sender returned by a poll is a destination for the reply.
     */
    @Test
    void testReply()
    {
        final Transport a = open();
        final Transport b = open();
        final NetReader reader = new NetReader(UdpTransport.DEFAULT_MAX_PAYLOAD);
        a.send(datagram(1), b.getLocalAddress());
        final NetAddress sender = receive(b, reader);
        assertNotNull(sender);
        assertNotEquals(0, sender.getPort());

        b.send(datagram(2), sender);

        assertEquals(b.getLocalAddress(), receive(a, reader));
        assertEquals(2, reader.readInt());
    }

    /**
     * Datagrams sent in a row on a reliable local network arrive each once, in order, from the same sender instance
     * (REQ-NET-016).
     */
    @Test
    void testOrderAndSameSender()
    {
        final Transport a = open();
        final Transport b = open();
        final NetReader reader = new NetReader(UdpTransport.DEFAULT_MAX_PAYLOAD);
        for (int i = 0; i < DATAGRAMS; i++)
        {
            a.send(datagram(i), b.getLocalAddress());
        }

        final NetAddress first = receive(b, reader);
        assertEquals(a.getLocalAddress(), first);
        assertEquals(0, reader.readInt());
        for (int i = 1; i < DATAGRAMS; i++)
        {
            assertSame(first, receive(b, reader));
            assertEquals(i, reader.readInt());
        }
        assertNothing(b, reader);
    }

    /**
     * Sending copies the datagram and leaves the writer unchanged.
     */
    @Test
    void testWriterUnchanged()
    {
        final Transport a = open();
        final Transport b = open();
        final NetReader reader = new NetReader(UdpTransport.DEFAULT_MAX_PAYLOAD);
        final NetWriter writer = datagram(VALUE);

        a.send(writer, b.getLocalAddress());
        assertEquals(Integer.BYTES, writer.getSize());
        writer.clear();
        writer.writeInt(-1);

        assertNotNull(receive(b, reader));
        assertEquals(VALUE, reader.readInt());
    }

    /**
     * An empty datagram and a datagram of the maximum payload arrive whole.
     */
    @Test
    void testEmptyAndMaximum()
    {
        final Transport a = open();
        final Transport b = open();
        final NetReader reader = new NetReader(b.getMaxPayload());

        a.send(datagram(0, 0), b.getLocalAddress());
        assertNotNull(receive(b, reader));
        assertEquals(0, reader.getSize());

        a.send(datagram(a.getMaxPayload(), 1), b.getLocalAddress());
        assertNotNull(receive(b, reader));
        assertEquals(a.getMaxPayload(), reader.getSize());
        for (int i = 0; i < a.getMaxPayload(); i++)
        {
            assertEquals((byte) (1 + i), reader.readByte());
        }
    }

    /**
     * A datagram larger than the maximum payload is refused at sending, and nothing is sent.
     */
    @Test
    void testOversizedSendRefused()
    {
        final Transport a = open();
        final Transport b = open();
        final NetReader reader = new NetReader(b.getMaxPayload());
        final NetWriter writer = datagram(a.getMaxPayload() + 1, 0);
        final NetAddress target = b.getLocalAddress();

        assertThrows(IllegalArgumentException.class, () -> a.send(writer, target));

        assertNothing(b, reader);
        assertEquals(0, a.getSendFailures());
    }

    /**
     * A received datagram larger than the maximum payload of the receiver is dropped and counted; the next one
     * arrives.
     */
    @Test
    void testOversizedReceiveDropped()
    {
        final Transport a = open(UdpTransport.EPHEMERAL_PORT, UdpTransport.HIGHEST_MAX_PAYLOAD);
        final Transport b = open(UdpTransport.EPHEMERAL_PORT, UdpTransport.LOWEST_MAX_PAYLOAD);
        final NetReader reader = new NetReader(b.getMaxPayload());
        assertEquals(0, b.getOversizedDrops());

        a.send(datagram(OVERSIZED, 0), b.getLocalAddress());
        a.send(datagram(VALUE), b.getLocalAddress());

        assertEquals(a.getLocalAddress(), receive(b, reader));
        assertEquals(VALUE, reader.readInt());
        assertEquals(1, b.getOversizedDrops());
        assertNothing(b, reader);
    }

    /**
     * A poll with nothing waiting returns {@code null} and leaves the reader unchanged.
     */
    @Test
    void testNothingWaiting()
    {
        final Transport a = open();
        final NetReader reader = new NetReader(a.getMaxPayload());
        reader.load(datagram(VALUE));
        reader.readByte();

        assertNull(a.poll(reader));

        assertEquals(Integer.BYTES, reader.getSize());
        assertEquals(1, reader.getPosition());
    }

    /**
     * A missing or small reader is refused.
     */
    @Test
    void testPollRefused()
    {
        final Transport a = open();
        final NetReader small = new NetReader(a.getMaxPayload() - 1);

        assertThrows(IllegalArgumentException.class, () -> a.poll(null));
        assertThrows(IllegalArgumentException.class, () -> a.poll(small));
    }

    /**
     * A missing datagram, a missing destination and a destination of port {@code 0} are refused.
     */
    @Test
    void testSendRefused()
    {
        final Transport a = open();
        final NetWriter writer = datagram(VALUE);
        final NetAddress target = a.getLocalAddress();
        final NetAddress portZero = address(UdpTransport.EPHEMERAL_PORT);

        assertThrows(IllegalArgumentException.class, () -> a.send(null, target));
        assertThrows(IllegalArgumentException.class, () -> a.send(writer, null));
        assertThrows(IllegalArgumentException.class, () -> a.send(writer, portZero));
        assertEquals(0, a.getSendFailures());
    }

    /**
     * A datagram to an address where nothing is bound is lost without error.
     */
    @Test
    void testUnboundDestination()
    {
        final Transport b = open();
        final NetAddress closed = b.getLocalAddress();
        b.close();
        final Transport a = open();

        a.send(datagram(VALUE), closed);

        assertEquals(0, a.getSendFailures());
    }

    /**
     * An ephemeral port is a port of its own; an explicit port is bound as asked once free; a port in use is refused.
     */
    @Test
    void testPorts()
    {
        final Transport a = open();
        final Transport b = open();
        final int port = a.getLocalAddress().getPort();
        assertNotEquals(0, port);
        assertNotEquals(port, b.getLocalAddress().getPort());
        assertEquals(address(port), a.getLocalAddress());

        assertThrows(NetworkException.class, () -> create(port, UdpTransport.DEFAULT_MAX_PAYLOAD));

        a.close();
        final Transport again = open(port, UdpTransport.DEFAULT_MAX_PAYLOAD);
        assertEquals(address(port), again.getLocalAddress());
    }

    /**
     * A port out of {@code 0} and {@code [1024, 65535]} is refused.
     *
     * @param port The port.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        -1, 1, 1023, 65_536
    })
    void testPortRefused(int port)
    {
        assertThrows(IllegalArgumentException.class, () -> create(port, UdpTransport.DEFAULT_MAX_PAYLOAD));
    }

    /**
     * A maximum payload in {@code [512, 1472]} is kept; one out of it is refused.
     */
    @Test
    void testMaxPayload()
    {
        assertEquals(UdpTransport.DEFAULT_MAX_PAYLOAD, open().getMaxPayload());
        assertEquals(UdpTransport.LOWEST_MAX_PAYLOAD,
                     open(UdpTransport.EPHEMERAL_PORT, UdpTransport.LOWEST_MAX_PAYLOAD).getMaxPayload());
        assertEquals(UdpTransport.HIGHEST_MAX_PAYLOAD,
                     open(UdpTransport.EPHEMERAL_PORT, UdpTransport.HIGHEST_MAX_PAYLOAD).getMaxPayload());
        assertThrows(IllegalArgumentException.class,
                     () -> create(UdpTransport.EPHEMERAL_PORT, UdpTransport.LOWEST_MAX_PAYLOAD - 1));
        assertThrows(IllegalArgumentException.class,
                     () -> create(UdpTransport.EPHEMERAL_PORT, UdpTransport.HIGHEST_MAX_PAYLOAD + 1));
    }

    /**
     * Closing is idempotent, keeps the local address, refuses sending and polling, frees the port and discards the
     * datagrams not polled.
     */
    @Test
    void testClose()
    {
        final Transport a = open();
        final Transport b = open();
        final NetAddress local = b.getLocalAddress();
        final NetReader reader = new NetReader(UdpTransport.DEFAULT_MAX_PAYLOAD);
        final NetWriter writer = datagram(VALUE);
        a.send(writer, local);
        settle();

        b.close();
        b.close();

        assertEquals(local, b.getLocalAddress());
        assertThrows(IllegalStateException.class, () -> b.send(writer, local));
        assertThrows(IllegalStateException.class, () -> b.poll(reader));
        final Transport again = open(local.getPort(), UdpTransport.DEFAULT_MAX_PAYLOAD);
        assertNothing(again, reader);
        a.send(writer, local);
        assertEquals(a.getLocalAddress(), receive(again, reader));
    }
}
