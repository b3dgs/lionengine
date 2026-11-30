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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.RandomSource;

/**
 * Test {@link AckWindow}: the ack and the 32 ack bits after in-order, missing, reordered and duplicated packets, with
 * wrap-around, and the acknowledgement of sent sequences (REQ-NET-003, ADR-0039 section 2, ADR-0100).
 */
final class AckWindowTest
{
    /** Number of packets of the reference comparison: wraps around the sequence space three times. */
    private static final int PACKETS = 200_000;

    /**
     * Asserts the ack and ack bits of a window.
     *
     * @param ack The expected ack.
     * @param ackBits The expected ack bits.
     * @param window The window.
     */
    private static void assertWindow(int ack, int ackBits, AckWindow window)
    {
        assertEquals(ack, window.getAck());
        assertEquals(Integer.toBinaryString(ackBits), Integer.toBinaryString(window.getAckBits()));
    }

    /**
     * An empty window acknowledges the sequence before {@code 0} and nothing else.
     */
    @Test
    void testEmpty()
    {
        final AckWindow window = new AckWindow();

        assertFalse(window.hasReceived());
        assertWindow(65535, 0, window);
        assertFalse(AckWindow.isAcknowledged(window.getAck(), window.getAckBits(), 0));
    }

    /**
     * The first sequence received is the ack, whatever its value, with no bit.
     *
     * @param sequence The first sequence received.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        0, 1, 32768, 65535
    })
    void testFirst(int sequence)
    {
        final AckWindow window = new AckWindow();

        assertTrue(window.receive(sequence));
        assertTrue(window.hasReceived());
        assertWindow(sequence, 0, window);
        assertFalse(window.receive(sequence));
    }

    /**
     * In-order packets fill the bits from bit 0; a gap leaves its bit clear.
     */
    @Test
    void testInOrderAndGap()
    {
        final AckWindow window = new AckWindow();
        window.receive(0);
        window.receive(1);
        window.receive(2);

        assertWindow(2, 0b11, window);

        assertTrue(window.receive(5));

        assertWindow(5, 0b11100, window);
        assertTrue(AckWindow.isAcknowledged(5, window.getAckBits(), 2));
        assertFalse(AckWindow.isAcknowledged(5, window.getAckBits(), 3));
        assertFalse(AckWindow.isAcknowledged(5, window.getAckBits(), 4));
        assertTrue(AckWindow.isAcknowledged(5, window.getAckBits(), 5));
    }

    /**
     * A late packet within 32 sets its bit once; a duplicate is not recorded again; a packet older than 32 cannot be
     * acknowledged.
     */
    @Test
    void testLateAndDuplicate()
    {
        final AckWindow window = new AckWindow();
        window.receive(100);

        assertTrue(window.receive(99));
        assertTrue(window.receive(68));
        assertFalse(window.receive(67));
        assertFalse(window.receive(99));
        assertFalse(window.receive(100));
        assertWindow(100, 0x80000001, window);
    }

    /**
     * A newer packet moves the window: by 31, 32, 33 and more than 32 at once.
     *
     * @param distance The distance to the new ack.
     * @param ackBits The expected ack bits.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "1, 3", "31, 0xC0000000", "32, 0x80000000", "33, 0", "1000, 0", "32767, 0"
    })
    void testMove(int distance, String ackBits)
    {
        final AckWindow window = new AckWindow();
        window.receive(65534);
        window.receive(65535);

        assertTrue(window.receive((65535 + distance) & 0xFFFF));
        assertWindow((65535 + distance) & 0xFFFF, Integer.parseUnsignedInt(ackBits.replace("0x", ""), 16), window);
    }

    /**
     * A packet exactly half the sequence space away is neither newer nor within the window.
     */
    @Test
    void testHalfSpace()
    {
        final AckWindow window = new AckWindow();
        window.receive(10);

        assertFalse(window.receive(32778));
        assertWindow(10, 0, window);
    }

    /**
     * The window wraps around from {@code 65535} to {@code 0}, in order and out of order.
     */
    @Test
    void testWrapAround()
    {
        final AckWindow window = new AckWindow();
        window.receive(65533);
        window.receive(65535);
        window.receive(1);

        assertWindow(1, 0b1010, window);
        assertTrue(window.receive(0));
        assertTrue(window.receive(65534));
        assertWindow(1, 0b1111, window);
        assertTrue(AckWindow.isAcknowledged(1, window.getAckBits(), 65533));
        assertFalse(AckWindow.isAcknowledged(1, window.getAckBits(), 65532));
    }

    /**
     * A header acknowledges its ack and the sequences of its set bits, up to 32 before the ack.
     *
     * @param ack The ack.
     * @param ackBits The ack bits.
     * @param sequence The sequence sent.
     * @param acknowledged The expected result.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "10, 0, 10, true", "10, 0, 9, false", "10, 1, 9, true", "10, 1, 8, false", "10, -2147483648, 65514, true",
        "10, -1, 65513, false", "10, -1, 11, false", "0, 1, 65535, true", "0, -2147483648, 65504, true",
        "0, -1, 32768, false"
    })
    void testIsAcknowledged(int ack, int ackBits, int sequence, boolean acknowledged)
    {
        assertEquals(Boolean.valueOf(acknowledged), Boolean.valueOf(AckWindow.isAcknowledged(ack, ackBits, sequence)));
    }

    /**
     * Over 200,000 packets with loss, duplication and reordering up to 40 sequences, wrapping around the sequence
     * space, the window matches a reference set of received absolute numbers, and each sent packet received within
     * the window is acknowledged.
     */
    @Test
    void testReference()
    {
        final RandomSource random = new RandomSource(2026L);
        final AckWindow window = new AckWindow();
        final Set<Long> received = new HashSet<>();
        long newest = -1L;
        long next = 0L;
        for (int i = 0; i < PACKETS; i++)
        {
            final long packet = Math.max(0L, next - random.nextInt(40));
            next += random.nextInt(3);
            final boolean expected = newest < 0L || !received.contains(Long.valueOf(packet)) && packet >= newest - 32L;
            received.add(Long.valueOf(packet));

            assertEquals(Boolean.valueOf(expected), Boolean.valueOf(window.receive((int) (packet & 0xFFFF))));

            newest = Math.max(newest, packet);
            assertEquals((int) (newest & 0xFFFF), window.getAck());
            int bits = 0;
            for (int bit = 0; bit < AckWindow.BITS; bit++)
            {
                if (received.contains(Long.valueOf(newest - 1L - bit)))
                {
                    bits |= 1 << bit;
                }
            }
            assertEquals(bits, window.getAckBits());
            assertTrue(AckWindow.isAcknowledged(window.getAck(), window.getAckBits(), (int) (newest & 0xFFFF)));
        }
    }
}
