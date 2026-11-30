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

/**
 * Test {@link UnreliableSender}: the records of the messages queued for the next packets, the sequence of each stream
 * and the growth of the queue (REQ-NET-004, ADR-0039 section 3).
 */
final class UnreliableSenderTest
{
    /** Length of a message in the tests. */
    private static final int LENGTH = 10;
    /** Length of a message larger than the first queue. */
    private static final int LARGE = 5_000;
    /** Length of a message that grows the queue by doubling. */
    private static final int MEDIUM = 1_000;
    /** First stream of the tests. */
    private static final int STREAM = 3;
    /** Last stream. */
    private static final int LAST_STREAM = 255;
    /** Messages that wrap the sequences of a stream once. */
    private static final int WRAP_MESSAGES = 65_537;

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
     * Asserts the current record.
     *
     * @param sender The sender.
     * @param stream The expected stream.
     * @param sequence The expected sequence.
     * @param expected The expected bytes.
     */
    private static void assertRecord(UnreliableSender sender, int stream, int sequence, byte[] expected)
    {
        assertEquals(stream, sender.getStream());
        assertEquals(sequence, sender.getSequence());
        assertEquals(expected.length, sender.getLength());
        assertArrayEquals(expected,
                          Arrays.copyOfRange(sender.getQueue(),
                                             sender.getOffset(),
                                             sender.getOffset() + sender.getLength()));
    }

    /**
     * A new queue is empty and has no record.
     */
    @Test
    void testEmpty()
    {
        final UnreliableSender sender = new UnreliableSender();

        assertTrue(sender.isEmpty());
        assertFalse(sender.next());
    }

    /**
     * The records come in the order queued, then none; a rewind goes back to the first.
     */
    @Test
    void testRecords()
    {
        final UnreliableSender sender = new UnreliableSender();
        final byte[] first = message(LENGTH, 1);
        final byte[] second = message(0, 0);
        final byte[] third = message(LENGTH + 1, 7);
        sender.add(STREAM, first, first.length);
        sender.add(LAST_STREAM, second, second.length);
        sender.add(0, third, third.length);

        assertFalse(sender.isEmpty());
        for (int pass = 0; pass < 2; pass++)
        {
            assertTrue(sender.next());
            assertRecord(sender, STREAM, 0, first);
            assertTrue(sender.next());
            assertRecord(sender, LAST_STREAM, 0, second);
            assertTrue(sender.next());
            assertRecord(sender, 0, 0, third);
            assertFalse(sender.next());

            sender.rewind();
        }
    }

    /**
     * A record keeps the first bytes of the data given, up to the length.
     */
    @Test
    void testLengthLessThanData()
    {
        final UnreliableSender sender = new UnreliableSender();
        sender.add(STREAM, message(LENGTH, 1), LENGTH - 2);

        assertTrue(sender.next());
        assertRecord(sender, STREAM, 0, message(LENGTH - 2, 1));
    }

    /**
     * Each stream numbers its messages from {@code 0}, apart from the other streams.
     */
    @Test
    void testSequencesPerStream()
    {
        final UnreliableSender sender = new UnreliableSender();
        sender.add(STREAM, message(1, 0), 1);
        sender.add(0, message(1, 0), 1);
        sender.add(STREAM, message(1, 0), 1);
        sender.add(STREAM, message(1, 0), 1);

        assertTrue(sender.next());
        assertEquals(0, sender.getSequence());
        assertTrue(sender.next());
        assertEquals(0, sender.getSequence());
        assertTrue(sender.next());
        assertEquals(1, sender.getSequence());
        assertTrue(sender.next());
        assertEquals(2, sender.getSequence());
    }

    /**
     * A clear forgets the records but not the sequences.
     */
    @Test
    void testClear()
    {
        final UnreliableSender sender = new UnreliableSender();
        sender.add(STREAM, message(LENGTH, 1), LENGTH);
        sender.next();

        sender.clear();

        assertTrue(sender.isEmpty());
        assertFalse(sender.next());
        sender.add(STREAM, message(LENGTH, 2), LENGTH);
        assertTrue(sender.next());
        assertRecord(sender, STREAM, 1, message(LENGTH, 2));
    }

    /**
     * A reset forgets the records and restarts the sequences from {@code 0}.
     */
    @Test
    void testReset()
    {
        final UnreliableSender sender = new UnreliableSender();
        sender.add(STREAM, message(LENGTH, 1), LENGTH);
        sender.add(LAST_STREAM, message(LENGTH, 1), LENGTH);

        sender.reset();

        assertTrue(sender.isEmpty());
        sender.add(STREAM, message(LENGTH, 2), LENGTH);
        sender.add(LAST_STREAM, message(LENGTH, 3), LENGTH);
        assertTrue(sender.next());
        assertRecord(sender, STREAM, 0, message(LENGTH, 2));
        assertTrue(sender.next());
        assertRecord(sender, LAST_STREAM, 0, message(LENGTH, 3));
    }

    /**
     * The queue grows by doubling or to the needed size, and keeps the records already queued.
     */
    @Test
    void testGrowth()
    {
        final UnreliableSender sender = new UnreliableSender();
        final int initial = sender.getQueue().length;
        final byte[] first = message(MEDIUM, 1);
        final byte[] second = message(MEDIUM, 2);
        final byte[] third = message(MEDIUM, 3);
        sender.add(STREAM, first, MEDIUM);
        sender.add(STREAM, second, MEDIUM);

        assertEquals(initial * 2, sender.getQueue().length);

        sender.add(STREAM, third, MEDIUM);
        final byte[] large = message(LARGE, 4);
        sender.add(LAST_STREAM, large, LARGE);

        assertTrue(sender.getQueue().length >= 3 * (MEDIUM + 7) + LARGE + 7);
        assertTrue(sender.next());
        assertRecord(sender, STREAM, 0, first);
        assertTrue(sender.next());
        assertRecord(sender, STREAM, 1, second);
        assertTrue(sender.next());
        assertRecord(sender, STREAM, 2, third);
        assertTrue(sender.next());
        assertRecord(sender, LAST_STREAM, 0, large);
        assertFalse(sender.next());
    }

    /**
     * The sequence of a stream wraps around from {@code 65535} to {@code 0}.
     */
    @Test
    void testSequenceWrap()
    {
        final UnreliableSender sender = new UnreliableSender();
        for (int i = 0; i < WRAP_MESSAGES; i++)
        {
            sender.add(STREAM, message(0, 0), 0);
            assertTrue(sender.next());
            assertEquals(i & Sequences.MASK, sender.getSequence());
            sender.clear();
        }

        sender.add(STREAM, message(0, 0), 0);

        assertTrue(sender.next());
        assertEquals(WRAP_MESSAGES & Sequences.MASK, sender.getSequence());
    }
}
