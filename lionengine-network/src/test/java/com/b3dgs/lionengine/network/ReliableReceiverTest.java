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
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Test {@link ReliableReceiver}: the window, the copy of each message once, the delivery in order, the assembly of
 * the fragments and the failures of a broken protocol (REQ-NET-004, ADR-0039 section 3, ADR-0106).
 */
final class ReliableReceiverTest
{
    /** Length of a message in the tests. */
    private static final int LENGTH = 6;
    /** Length of a fragment in the tests. */
    private static final int FRAGMENT = 4;
    /** Length of a fragment of the size test. */
    private static final int BIG_FRAGMENT = 40_000;
    /** Messages that wrap the id space once, and a little more. */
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
     * Stores a whole message.
     *
     * @param receiver The receiver.
     * @param id The id.
     * @param message The message.
     */
    private static void storeWhole(ReliableReceiver receiver, int id, byte[] message)
    {
        receiver.store(id, 0, 1, message, 0, message.length);
    }

    /**
     * Stores a fragment.
     *
     * @param receiver The receiver.
     * @param id The id.
     * @param index The fragment index.
     * @param count The fragments of the message.
     * @param message The bytes of the fragment.
     */
    private static void storeFragment(ReliableReceiver receiver, int id, int index, int count, byte[] message)
    {
        receiver.store(id, index, count, message, 0, message.length);
    }

    /**
     * Asserts the message delivered.
     *
     * @param expected The expected bytes.
     * @param receiver The receiver, after a successful poll.
     */
    private static void assertDelivered(byte[] expected, ReliableReceiver receiver)
    {
        assertEquals(expected.length, receiver.getLength());
        assertArrayEquals(expected, Arrays.copyOf(receiver.getMessage(), receiver.getLength()));
    }

    /**
     * A new receiver has nothing to deliver and has not failed.
     */
    @Test
    void testEmpty()
    {
        final ReliableReceiver receiver = new ReliableReceiver();

        assertFalse(receiver.poll());
        assertFalse(receiver.hasFailed());
        assertEquals(0, receiver.getLength());
    }

    /**
     * An id is valid when it is delivered already or within 256 after the next one.
     *
     * @param id The id.
     * @param valid The expected result.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, true", "255, true", "256, false", "32767, false", "32768, true", "65535, true"
    })
    void testIsValid(int id, boolean valid)
    {
        assertEquals(Boolean.valueOf(valid), Boolean.valueOf(new ReliableReceiver().isValid(id)));
    }

    /**
     * A whole message is delivered once, from the bytes copied at the offset.
     */
    @Test
    void testWhole()
    {
        final ReliableReceiver receiver = new ReliableReceiver();
        final byte[] packet = message(LENGTH + 2, 10);

        receiver.store(0, 0, 1, packet, 1, LENGTH);

        assertTrue(receiver.poll());
        assertDelivered(Arrays.copyOfRange(packet, 1, 1 + LENGTH), receiver);
        assertFalse(receiver.poll());
    }

    /**
     * The packet bytes are copied: a change after the store does not change the message.
     */
    @Test
    void testCopy()
    {
        final ReliableReceiver receiver = new ReliableReceiver();
        final byte[] packet = message(LENGTH, 20);
        storeWhole(receiver, 0, packet);
        packet[0] = 0;

        assertTrue(receiver.poll());
        assertEquals(20, receiver.getMessage()[0]);
    }

    /**
     * A message received twice is kept once: the first copy is the one delivered.
     */
    @Test
    void testDuplicate()
    {
        final ReliableReceiver receiver = new ReliableReceiver();
        storeWhole(receiver, 0, message(LENGTH, 1));
        storeWhole(receiver, 0, message(LENGTH, 2));

        assertTrue(receiver.poll());
        assertDelivered(message(LENGTH, 1), receiver);
        assertFalse(receiver.poll());
    }

    /**
     * A message already delivered, or beyond the window, is ignored.
     */
    @Test
    void testIgnored()
    {
        final ReliableReceiver receiver = new ReliableReceiver();
        storeWhole(receiver, 256, message(LENGTH, 1));
        storeWhole(receiver, 0, message(LENGTH, 2));

        assertTrue(receiver.poll());
        assertDelivered(message(LENGTH, 2), receiver);

        storeWhole(receiver, 0, message(LENGTH, 3));

        assertFalse(receiver.poll());
        assertTrue(receiver.isValid(0));
        assertFalse(receiver.hasFailed());
    }

    /**
     * Messages received out of order are delivered in the order of their ids.
     */
    @Test
    void testOrder()
    {
        final ReliableReceiver receiver = new ReliableReceiver();
        storeWhole(receiver, 2, message(LENGTH, 3));
        storeWhole(receiver, 1, message(LENGTH, 2));

        assertFalse(receiver.poll());

        storeWhole(receiver, 0, message(LENGTH, 1));

        assertTrue(receiver.poll());
        assertDelivered(message(LENGTH, 1), receiver);
        assertTrue(receiver.poll());
        assertDelivered(message(LENGTH, 2), receiver);
        assertTrue(receiver.poll());
        assertDelivered(message(LENGTH, 3), receiver);
        assertFalse(receiver.poll());
    }

    /**
     * The last id of the window is kept and delivered when its turn comes.
     */
    @Test
    void testWindowEdge()
    {
        final ReliableReceiver receiver = new ReliableReceiver();
        for (int id = 0; id < Protocol.RELIABLE_WINDOW; id++)
        {
            storeWhole(receiver, id, message(1, id));
        }

        for (int id = 0; id < Protocol.RELIABLE_WINDOW; id++)
        {
            assertTrue(receiver.poll());
            assertDelivered(message(1, id), receiver);
        }
        assertFalse(receiver.poll());
        assertTrue(receiver.isValid(Protocol.RELIABLE_WINDOW));
        assertFalse(receiver.isValid(Protocol.RELIABLE_WINDOW * 2));
    }

    /**
     * The fragments of a message are assembled and delivered with the last one, in the order of the ids.
     */
    @Test
    void testFragments()
    {
        final ReliableReceiver receiver = new ReliableReceiver();
        final byte[] whole = message(2 * FRAGMENT + 2, 40);
        storeFragment(receiver, 2, 2, 3, Arrays.copyOfRange(whole, 2 * FRAGMENT, whole.length));
        storeFragment(receiver, 0, 0, 3, Arrays.copyOfRange(whole, 0, FRAGMENT));

        assertFalse(receiver.poll());
        assertFalse(receiver.hasFailed());

        storeFragment(receiver, 1, 1, 3, Arrays.copyOfRange(whole, FRAGMENT, 2 * FRAGMENT));

        assertTrue(receiver.poll());
        assertDelivered(whole, receiver);
        assertFalse(receiver.poll());
        assertFalse(receiver.hasFailed());
    }

    /**
     * Whole messages and fragmented ones follow each other, the assembly buffer being reused.
     */
    @Test
    void testMixed()
    {
        final ReliableReceiver receiver = new ReliableReceiver();
        final byte[] first = message(FRAGMENT + 1, 1);
        final byte[] second = message(FRAGMENT + 3, 50);
        storeFragment(receiver, 0, 0, 2, Arrays.copyOfRange(first, 0, FRAGMENT));
        storeFragment(receiver, 1, 1, 2, Arrays.copyOfRange(first, FRAGMENT, first.length));
        storeWhole(receiver, 2, message(LENGTH, 7));
        storeFragment(receiver, 3, 0, 2, Arrays.copyOfRange(second, 0, FRAGMENT));
        storeFragment(receiver, 4, 1, 2, Arrays.copyOfRange(second, FRAGMENT, second.length));

        assertTrue(receiver.poll());
        assertDelivered(first, receiver);
        assertTrue(receiver.poll());
        assertDelivered(message(LENGTH, 7), receiver);
        assertTrue(receiver.poll());
        assertDelivered(second, receiver);
        assertFalse(receiver.poll());
        assertFalse(receiver.hasFailed());
    }

    /**
     * A message of exactly 65,536 bytes is assembled.
     */
    @Test
    void testMaximumSize()
    {
        final ReliableReceiver receiver = new ReliableReceiver();
        final byte[] half = message(Protocol.MAX_RELIABLE_SIZE / 2, 9);
        storeFragment(receiver, 0, 0, 2, half);
        storeFragment(receiver, 1, 1, 2, half);

        assertTrue(receiver.poll());
        assertEquals(Protocol.MAX_RELIABLE_SIZE, receiver.getLength());
        assertFalse(receiver.hasFailed());
    }

    /**
     * A message over 65,536 bytes fails the receiver.
     */
    @Test
    void testTooLarge()
    {
        final ReliableReceiver receiver = new ReliableReceiver();
        storeFragment(receiver, 0, 0, 2, message(BIG_FRAGMENT, 1));
        storeFragment(receiver, 1, 1, 2, message(BIG_FRAGMENT, 1));

        assertFalse(receiver.poll());
        assertTrue(receiver.hasFailed());
    }

    /**
     * A first fragment that is not the index {@code 0} fails the receiver.
     */
    @Test
    void testFirstFragmentNotZero()
    {
        final ReliableReceiver receiver = new ReliableReceiver();
        storeFragment(receiver, 0, 1, 2, message(FRAGMENT, 1));

        assertFalse(receiver.poll());
        assertTrue(receiver.hasFailed());
    }

    /**
     * A fragment out of order, or restarting a message, fails the receiver.
     */
    @Test
    void testFragmentOutOfOrder()
    {
        final ReliableReceiver receiver = new ReliableReceiver();
        storeFragment(receiver, 0, 0, 3, message(FRAGMENT, 1));
        storeFragment(receiver, 1, 0, 3, message(FRAGMENT, 1));

        assertFalse(receiver.poll());
        assertTrue(receiver.hasFailed());
    }

    /**
     * A fragment with another count than the first one fails the receiver.
     */
    @Test
    void testCountChange()
    {
        final ReliableReceiver receiver = new ReliableReceiver();
        storeFragment(receiver, 0, 0, 3, message(FRAGMENT, 1));
        storeFragment(receiver, 1, 1, 4, message(FRAGMENT, 1));

        assertFalse(receiver.poll());
        assertTrue(receiver.hasFailed());
    }

    /**
     * A whole message inside a fragmented one fails the receiver.
     */
    @Test
    void testWholeInsideFragmented()
    {
        final ReliableReceiver receiver = new ReliableReceiver();
        storeFragment(receiver, 0, 0, 2, message(FRAGMENT, 1));
        storeWhole(receiver, 1, message(LENGTH, 1));

        assertFalse(receiver.poll());
        assertTrue(receiver.hasFailed());
    }

    /**
     * A failed receiver delivers nothing more, until it is reset.
     */
    @Test
    void testFailedThenReset()
    {
        final ReliableReceiver receiver = new ReliableReceiver();
        storeFragment(receiver, 0, 1, 2, message(FRAGMENT, 1));
        receiver.poll();
        storeWhole(receiver, 1, message(LENGTH, 1));

        assertFalse(receiver.poll());
        assertTrue(receiver.hasFailed());

        receiver.reset();

        assertFalse(receiver.hasFailed());
        assertEquals(0, receiver.getLength());
        assertFalse(receiver.poll());
        storeWhole(receiver, 0, message(LENGTH, 4));
        assertTrue(receiver.poll());
        assertDelivered(message(LENGTH, 4), receiver);
    }

    /**
     * A reset forgets the messages kept and restarts from the id {@code 0}.
     */
    @Test
    void testReset()
    {
        final ReliableReceiver receiver = new ReliableReceiver();
        storeWhole(receiver, 0, message(LENGTH, 1));
        storeWhole(receiver, 2, message(LENGTH, 1));
        receiver.poll();
        storeFragment(receiver, 1, 0, 2, message(FRAGMENT, 1));
        receiver.poll();

        receiver.reset();

        assertFalse(receiver.poll());
        assertEquals(0, receiver.getLength());
        assertTrue(receiver.isValid(0));
        assertFalse(receiver.isValid(256));
        storeWhole(receiver, 0, message(LENGTH, 5));
        storeWhole(receiver, 1, message(LENGTH, 6));
        assertTrue(receiver.poll());
        assertDelivered(message(LENGTH, 5), receiver);
        assertTrue(receiver.poll());
        assertDelivered(message(LENGTH, 6), receiver);
    }

    /**
     * The ids wrap around after 65535, and the window follows.
     */
    @Test
    void testIdWrap()
    {
        final ReliableReceiver receiver = new ReliableReceiver();
        for (int i = 0; i < WRAP_MESSAGES; i++)
        {
            final int id = i & Sequences.MASK;
            assertTrue(receiver.isValid(id));
            storeWhole(receiver, id, message(1, i));

            assertTrue(receiver.poll());
            assertDelivered(message(1, i), receiver);
        }

        assertFalse(receiver.poll());
        assertTrue(receiver.isValid(WRAP_MESSAGES & Sequences.MASK));
        assertTrue(receiver.isValid(WRAP_MESSAGES - 1 & Sequences.MASK));
        assertFalse(receiver.isValid(WRAP_MESSAGES + Protocol.RELIABLE_WINDOW & Sequences.MASK));
    }
}
