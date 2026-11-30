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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test {@link ReliableSender}: the queue, the window, the fragments, the resend interval and the acknowledgements by
 * any of the last copies (REQ-NET-004, ADR-0039 section 3, ADR-0106).
 */
final class ReliableSenderTest
{
    /** Datagram size used by the tests. */
    private static final int PAYLOAD = 512;
    /** Largest fragment of a reliable message, for {@link #PAYLOAD}. */
    private static final int FRAGMENT = 484;
    /** Length of a message in the tests. */
    private static final int LENGTH = 10;
    /** Length of a message cut into 3 fragments. */
    private static final int LONG_LENGTH = 1000;
    /** Capacity of the writer of the tests. */
    private static final int CAPACITY = 1024;
    /** Time of the first copy, in nanoseconds. */
    private static final long START = 5_000_000_000L;
    /** Resend interval, in nanoseconds. */
    private static final long INTERVAL = 100_000_000L;
    /** Packets that wrap the id space once, and a little more. */
    private static final int WRAP_MESSAGES = 65_540;

    /**
     * Returns a message.
     *
     * @param length The length.
     * @param seed The value of its first byte, the next ones following.
     * @return The message.
     */
    private static byte[] message(int length, int seed)
    {
        final byte[] message = new byte[length];
        for (int i = 0; i < length; i++)
        {
            message[i] = (byte) (seed + i);
        }
        return message;
    }

    /**
     * Fills the queue with whole messages.
     *
     * @param sender The sender.
     * @param count The messages to add.
     */
    private static void fill(ReliableSender sender, int count)
    {
        for (int i = 0; i < count; i++)
        {
            assertTrue(sender.add(message(LENGTH, i), PAYLOAD));
        }
    }

    /**
     * A new queue is empty.
     */
    @Test
    void testEmpty()
    {
        final ReliableSender sender = new ReliableSender();

        assertEquals(0, sender.size());
        assertEquals(0, sender.getInFlight());
        assertEquals(0, sender.getSendable());
    }

    /**
     * A message is queued whole with the next id, due at once, written as a whole entry.
     */
    @Test
    void testWholeMessage()
    {
        final ReliableSender sender = new ReliableSender();
        final byte[] message = message(LENGTH, 1);

        assertTrue(sender.add(message, PAYLOAD));

        assertEquals(1, sender.size());
        assertEquals(1, sender.getSendable());
        assertEquals(0, sender.idAt(0));
        assertTrue(sender.isDue(0, START));
        assertEquals(Entries.reliableBytes(1, LENGTH), sender.getEntryBytes(0));

        final NetWriter writer = new NetWriter(CAPACITY);
        sender.write(writer, 0);

        assertEquals(sender.getEntryBytes(0), writer.getSize());
        final NetReader reader = new NetReader(CAPACITY);
        reader.load(writer);
        assertEquals(Entries.RELIABLE, reader.readByte());
        assertEquals(0, reader.readUnsignedShort());
        assertEquals(LENGTH, reader.readVarInt());
        assertArrayEquals(message, Arrays.copyOfRange(writer.getBuffer(), reader.getPosition(), writer.getSize()));
    }

    /**
     * A message larger than a packet is cut into fragments with consecutive ids, each written with its own bytes.
     */
    @Test
    void testFragments()
    {
        final ReliableSender sender = new ReliableSender();
        final byte[] message = message(LONG_LENGTH, 3);

        assertTrue(sender.add(message, PAYLOAD));

        assertEquals(3, sender.size());
        assertEquals(3, sender.getSendable());
        final int[] lengths =
        {
            FRAGMENT, FRAGMENT, LONG_LENGTH - 2 * FRAGMENT
        };
        for (int i = 0; i < lengths.length; i++)
        {
            assertEquals(i, sender.idAt(i));
            assertEquals(Entries.reliableBytes(3, lengths[i]), sender.getEntryBytes(i));
            final NetWriter writer = new NetWriter(CAPACITY);
            sender.write(writer, i);
            final NetReader reader = new NetReader(CAPACITY);
            reader.load(writer);

            assertEquals(Entries.RELIABLE_FRAGMENT, reader.readByte());
            assertEquals(i, reader.readUnsignedShort());
            assertEquals(i, reader.readByte());
            assertEquals(3, reader.readByte());
            assertEquals(lengths[i], reader.readVarInt());
            assertArrayEquals(Arrays.copyOfRange(message, i * FRAGMENT, i * FRAGMENT + lengths[i]),
                              Arrays.copyOfRange(writer.getBuffer(), reader.getPosition(), writer.getSize()));
        }
    }

    /**
     * Only the first 256 messages from the oldest one are sendable.
     */
    @Test
    void testWindow()
    {
        final ReliableSender sender = new ReliableSender();
        fill(sender, Protocol.RELIABLE_WINDOW + 1);

        assertEquals(Protocol.RELIABLE_WINDOW + 1, sender.size());
        assertEquals(Protocol.RELIABLE_WINDOW, sender.getSendable());
        assertEquals(Protocol.RELIABLE_WINDOW - 1, sender.idAt(Protocol.RELIABLE_WINDOW - 1));
    }

    /**
     * The queue holds 1,024 messages; one more is refused and nothing is queued.
     */
    @Test
    void testQueueFull()
    {
        final ReliableSender sender = new ReliableSender();
        fill(sender, Protocol.RELIABLE_QUEUE);

        assertFalse(sender.add(message(LENGTH, 0), PAYLOAD));
        assertEquals(Protocol.RELIABLE_QUEUE, sender.size());
    }

    /**
     * A message whose fragments exceed the queue is refused whole.
     */
    @Test
    void testQueueFullFragments()
    {
        final ReliableSender sender = new ReliableSender();
        fill(sender, Protocol.RELIABLE_QUEUE - 2);

        assertFalse(sender.add(message(LONG_LENGTH, 0), PAYLOAD));
        assertEquals(Protocol.RELIABLE_QUEUE - 2, sender.size());
        assertTrue(sender.add(message(FRAGMENT + 3, 0), PAYLOAD));
        assertEquals(Protocol.RELIABLE_QUEUE, sender.size());
    }

    /**
     * A copy is sent once, then due again 0.1 s after its last copy, and a resend is reported.
     */
    @Test
    void testResendInterval()
    {
        final ReliableSender sender = new ReliableSender();
        fill(sender, 1);

        assertFalse(sender.sent(0, 0, START));

        assertEquals(1, sender.getInFlight());
        assertFalse(sender.isDue(0, START));
        assertFalse(sender.isDue(0, START + INTERVAL - 1L));
        assertTrue(sender.isDue(0, START + INTERVAL));
        assertTrue(sender.sent(0, 1, START + INTERVAL));
        assertEquals(1, sender.getInFlight());
        assertFalse(sender.isDue(0, START + INTERVAL + INTERVAL - 1L));
        assertTrue(sender.isDue(0, START + INTERVAL + INTERVAL));
    }

    /**
     * A packet that carried the message acknowledges it: it is released and not due any more.
     */
    @Test
    void testAcknowledge()
    {
        final ReliableSender sender = new ReliableSender();
        fill(sender, 1);
        sender.sent(0, 5, START);

        sender.acknowledge(5, 0);

        assertEquals(0, sender.size());
        assertEquals(0, sender.getInFlight());
        assertEquals(0, sender.getSendable());
        assertEquals(1, sender.idAt(0));
    }

    /**
     * An acknowledgement without the sequence of any copy acknowledges nothing.
     */
    @Test
    void testAcknowledgeOther()
    {
        final ReliableSender sender = new ReliableSender();
        fill(sender, 1);
        sender.sent(0, 5, START);

        sender.acknowledge(6, 0);
        sender.acknowledge(4, -1);

        assertEquals(1, sender.size());
        assertEquals(1, sender.getInFlight());
        assertTrue(sender.isDue(0, START + INTERVAL));
    }

    /**
     * An acknowledgement of a packet by the ack bits acknowledges its messages.
     */
    @Test
    void testAcknowledgeBits()
    {
        final ReliableSender sender = new ReliableSender();
        fill(sender, 1);
        sender.sent(0, 5, START);

        sender.acknowledge(7, 0b10);

        assertEquals(0, sender.size());
    }

    /**
     * A message not sent yet is not acknowledged by the acknowledgement of the one before it.
     */
    @Test
    void testAcknowledgeNotSent()
    {
        final ReliableSender sender = new ReliableSender();
        fill(sender, 2);
        sender.sent(0, 5, START);

        sender.acknowledge(5, 0);

        assertEquals(1, sender.size());
        assertEquals(0, sender.getInFlight());
        assertEquals(1, sender.idAt(0));
        assertTrue(sender.isDue(1, START));
    }

    /**
     * A message acknowledged out of order stays queued until the older ones are acknowledged; it is not due and not
     * acknowledged twice.
     */
    @Test
    void testAcknowledgeOutOfOrder()
    {
        final ReliableSender sender = new ReliableSender();
        fill(sender, 2);
        sender.sent(0, 1, START);
        sender.sent(1, 2, START);

        sender.acknowledge(2, 0);
        sender.acknowledge(2, 0);

        assertEquals(2, sender.size());
        assertEquals(1, sender.getInFlight());
        assertTrue(sender.isDue(0, START + INTERVAL));
        assertFalse(sender.isDue(1, START + INTERVAL));

        sender.acknowledge(1, 0);

        assertEquals(0, sender.size());
        assertEquals(0, sender.getInFlight());
        assertEquals(2, sender.idAt(0));
    }

    /**
     * A message is acknowledged by its first copy while it is among the last 8 copies.
     *
     * @param copies The copies sent, the first one acknowledged.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        1, 8
    })
    void testLastCopies(int copies)
    {
        final ReliableSender sender = new ReliableSender();
        fill(sender, 1);
        for (int i = 0; i < copies; i++)
        {
            sender.sent(0, i, START + i);
        }

        sender.acknowledge(0, 0);

        assertEquals(0, sender.size());
    }

    /**
     * The 9th copy replaces the oldest one: an acknowledgement of the first copy alone does not acknowledge the
     * message, one of the newest does.
     */
    @Test
    void testCopiesForgotten()
    {
        final ReliableSender sender = new ReliableSender();
        fill(sender, 1);
        for (int i = 0; i <= Protocol.COPIES; i++)
        {
            sender.sent(0, 100 + i, START + i);
        }

        sender.acknowledge(100, 0);

        assertEquals(1, sender.size());

        sender.acknowledge(101, 0);

        assertEquals(0, sender.size());
    }

    /**
     * The ids wrap around after 65535 and the queue keeps working.
     */
    @Test
    void testIdWrap()
    {
        final ReliableSender sender = new ReliableSender();
        for (int i = 0; i < WRAP_MESSAGES; i++)
        {
            assertTrue(sender.add(message(1, i), PAYLOAD));
            final int id = sender.idAt(0);
            assertEquals(i & Sequences.MASK, id);
            assertTrue(sender.isDue(id, START));
            sender.sent(id, i & Sequences.MASK, START);
            sender.acknowledge(i & Sequences.MASK, 0);
            assertEquals(0, sender.size());
        }

        assertTrue(sender.add(message(LENGTH, 0), PAYLOAD));

        final int id = WRAP_MESSAGES & Sequences.MASK;
        assertEquals(id, sender.idAt(0));
        assertEquals(Entries.reliableBytes(1, LENGTH), sender.getEntryBytes(id));
        final NetWriter writer = new NetWriter(CAPACITY);
        sender.write(writer, id);
        final NetReader reader = new NetReader(CAPACITY);
        reader.load(writer);
        assertEquals(Entries.RELIABLE, reader.readByte());
        assertEquals(id, reader.readUnsignedShort());
    }

    /**
     * A reset forgets the messages and restarts the ids from {@code 0}.
     */
    @Test
    void testReset()
    {
        final ReliableSender sender = new ReliableSender();
        fill(sender, 3);
        sender.sent(0, 1, START);
        sender.sent(1, 2, START);
        sender.acknowledge(1, 0);
        sender.acknowledge(2, 0);
        fill(sender, 2);
        sender.sent(2, 3, START);

        sender.reset();

        assertEquals(0, sender.size());
        assertEquals(0, sender.getInFlight());
        assertEquals(0, sender.getSendable());
        fill(sender, 1);
        assertEquals(0, sender.idAt(0));
        assertTrue(sender.isDue(0, START));
        assertFalse(sender.sent(0, 9, START));
    }
}
