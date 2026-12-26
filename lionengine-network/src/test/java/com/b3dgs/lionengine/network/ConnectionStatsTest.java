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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Test {@link ConnectionStats} with {@link SentPackets}: the round trip from acknowledged packets smoothed with a factor
 * of 0.1, the loss over the last 64 sent packets judged against the newest acknowledgement, the byte rates measured
 * per update, the counters and their reset (REQ-NET-012, ADR-0039 section 10, ADR-0103).
 */
final class ConnectionStatsTest
{
    /** Precision of the comparisons. */
    private static final double EPSILON = 1e-9;
    /** A tenth of a second, in nanoseconds. */
    private static final long TENTH = 100_000_000L;

    /**
     * Returns the ack bits acknowledging the sequences {@code ack - 1 - i} for the given offsets {@code i}.
     *
     * @param offsets The offsets.
     * @return The ack bits.
     */
    private static int bits(int... offsets)
    {
        int bits = 0;
        for (final int offset : offsets)
        {
            bits |= 1 << offset;
        }
        return bits;
    }

    /** Measurements. */
    private final ConnectionStats stats = new ConnectionStats();
    /** Sent packets. */
    private final SentPackets sent = new SentPackets();

    /**
     * Before any measure every value is {@code 0}.
     */
    @Test
    void testEmpty()
    {
        assertEquals(0.0, stats.getRoundTrip(), EPSILON);
        assertEquals(0.0, stats.getPacketLoss(), EPSILON);
        assertEquals(0.0, stats.getSentBytesPerSecond(), EPSILON);
        assertEquals(0.0, stats.getReceivedBytesPerSecond(), EPSILON);
        assertEquals(0, stats.getConnectionAttempts());
        assertEquals(0.0, stats.getSilence(), EPSILON);
        for (final DropCause cause : DropCause.values())
        {
            assertEquals(0, stats.getDrops(cause));
        }
        assertThrows(IllegalArgumentException.class, () -> stats.getDrops(null));
    }

    /**
     * The first round trip is taken as it is; the next ones are smoothed with a factor of 0.1; a packet acknowledged
     * again adds no measure.
     */
    @Test
    void testRoundTrip()
    {
        sent.sent(0, 0L);
        sent.acknowledge(0, 0, TENTH, stats);

        assertEquals(0.1, stats.getRoundTrip(), EPSILON);

        sent.sent(1, 2 * TENTH);
        sent.acknowledge(1, bits(0), 5 * TENTH, stats);

        assertEquals(0.1 + 0.1 * (0.3 - 0.1), stats.getRoundTrip(), EPSILON);

        sent.acknowledge(1, bits(0), 9 * TENTH, stats);

        assertEquals(0.12, stats.getRoundTrip(), EPSILON);
    }

    /**
     * Packets acknowledged through the ack bits measure their own round trip; unknown sequences are ignored.
     */
    @Test
    void testAckBits()
    {
        sent.sent(10, 0L);
        sent.sent(11, TENTH);
        sent.acknowledge(12, bits(0, 1), 2 * TENTH, stats);

        assertEquals(0.1 + 0.1 * (0.2 - 0.1), stats.getRoundTrip(), EPSILON);
        assertEquals(0.0, stats.getPacketLoss(), EPSILON);
    }

    /**
     * The loss is the ratio of judged packets not acknowledged; packets newer than the newest acknowledged one are in
     * flight and not judged.
     */
    @Test
    void testLoss()
    {
        for (int sequence = 0; sequence < 10; sequence++)
        {
            sent.sent(sequence, sequence);
        }
        sent.acknowledge(4, bits(0, 2, 3), TENTH, stats);

        assertEquals(1.0 / 5.0, stats.getPacketLoss(), EPSILON);

        sent.acknowledge(9, bits(0, 2, 3, 4, 6, 7, 8), TENTH, stats);

        assertEquals(1.0 / 10.0, stats.getPacketLoss(), EPSILON);
    }

    /**
     * The loss covers the last 64 sent packets only, also across the wrap of the sequence numbers.
     */
    @Test
    void testLossWindow()
    {
        for (int i = 0; i < 100; i++)
        {
            sent.sent((65_500 + i) & Sequences.MASK, i);
        }
        final int newest = (65_500 + 99) & Sequences.MASK;
        sent.acknowledge(newest, -1, TENTH, stats);

        assertEquals(31.0 / 64.0, stats.getPacketLoss(), EPSILON);
    }

    /**
     * Before any acknowledgement nothing is judged.
     */
    @Test
    void testNoAcknowledgement()
    {
        sent.sent(0, 0L);
        sent.acknowledge(AckWindow.INITIAL_ACK, 0, TENTH, stats);

        assertEquals(0.0, stats.getPacketLoss(), EPSILON);
        assertEquals(0.0, stats.getRoundTrip(), EPSILON);

        sent.reset();
        sent.sent(3, 0L);
        sent.acknowledge(3, 0, TENTH, stats);

        assertEquals(0.1, stats.getRoundTrip(), EPSILON);
    }

    /**
     * The byte rates: one measure over the time elapsed since the previous one, from 0.1 s on, the first taken as it
     * is, the next smoothed.
     */
    @Test
    void testRates()
    {
        stats.reset(0L);
        stats.sent(100);
        stats.received(50);
        stats.measureRates(5 * TENTH);

        assertEquals(200.0, stats.getSentBytesPerSecond(), EPSILON);
        assertEquals(100.0, stats.getReceivedBytesPerSecond(), EPSILON);

        stats.measureRates(5 * TENTH);
        stats.sent(10);
        stats.measureRates(5 * TENTH + TENTH - 1L);

        assertEquals(200.0, stats.getSentBytesPerSecond(), EPSILON);

        stats.measureRates(10 * TENTH);

        assertEquals(200.0 + 0.1 * (20.0 - 200.0), stats.getSentBytesPerSecond(), EPSILON);
        assertEquals(100.0 + 0.1 * (0.0 - 100.0), stats.getReceivedBytesPerSecond(), EPSILON);
    }

    /**
     * Drops and attempts are counted; a reset clears every value.
     */
    @Test
    void testCountersAndReset()
    {
        stats.drop(DropCause.TOKEN);
        stats.drop(DropCause.TOKEN);
        stats.drop(DropCause.ADDRESS);
        stats.attempt();
        sent.sent(0, 0L);
        sent.acknowledge(0, 0, TENTH, stats);
        stats.sent(10);
        stats.measureRates(TENTH);
        stats.setSilence(1.5);

        assertEquals(1.5, stats.getSilence(), EPSILON);
        assertEquals(2, stats.getDrops(DropCause.TOKEN));
        assertEquals(1, stats.getDrops(DropCause.ADDRESS));
        assertEquals(1, stats.getConnectionAttempts());
        assertTrue(stats.getRoundTrip() > 0.0);
        assertTrue(stats.getSentBytesPerSecond() > 0.0);

        stats.reset(TENTH);

        assertEquals(0.0, stats.getSilence(), EPSILON);
        assertEquals(0, stats.getDrops(DropCause.TOKEN));
        assertEquals(0, stats.getConnectionAttempts());
        assertEquals(0.0, stats.getRoundTrip(), EPSILON);
        assertEquals(0.0, stats.getSentBytesPerSecond(), EPSILON);

        stats.sent(10);
        stats.measureRates(2 * TENTH);

        assertEquals(100.0, stats.getSentBytesPerSecond(), EPSILON);
    }
}
