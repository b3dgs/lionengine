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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Test {@link ConditionedTransport} with fixed seeds and a controllable time: exact latency, jitter bounds and mean,
 * order kept by jitter, delays clamped at zero, loss, duplication and reordering ratios, the reordering rule and its
 * deadline, determinism for a seed and a time sequence, times that wrap, sending passing through, closing and
 * delegation (REQ-NET-002, REQ-NET-017, ADR-0039 section 1, ADR-0101).
 */
final class ConditionedTransportTest
{
    /** Nanoseconds per millisecond. */
    private static final long MILLIS = 1_000_000L;
    /** Datagrams of the ratio tests. */
    private static final int MANY = 10_000;
    /** Tolerance of a measured ratio. */
    private static final double RATIO_TOLERANCE = 0.015;

    /**
     * Writes a datagram holding an index.
     *
     * @param index The index.
     * @return The writer.
     */
    private static NetWriter datagram(int index)
    {
        final NetWriter writer = new NetWriter(Integer.BYTES);
        writer.writeInt(index);
        return writer;
    }

    /**
     * Creates conditions with a seed.
     *
     * @param latency The latency, in seconds.
     * @param jitter The jitter, in seconds.
     * @param loss The loss probability.
     * @param duplication The duplication probability.
     * @param reordering The reordering probability.
     * @return The conditions, seed 7.
     */
    private static NetworkConditions conditions(double latency,
                                                double jitter,
                                                double loss,
                                                double duplication,
                                                double reordering)
    {
        return new NetworkConditions(latency, jitter, loss, duplication, reordering, 7L);
    }

    /**
     * Runs a scenario: a datagram sent every {@code interval} milliseconds, the receiver polled every millisecond
     * until every datagram is due.
     *
     * @param link The link.
     * @param count The datagrams sent.
     * @param interval The milliseconds between two datagrams.
     * @return The arrivals.
     */
    private static List<Arrival> run(Link link, int count, int interval)
    {
        final List<Arrival> arrivals = new ArrayList<>();
        final int sending = count * interval;
        final int end = sending + 1000;
        for (int millis = 0; millis < end; millis++)
        {
            if (millis < sending && millis % interval == 0)
            {
                link.send(millis / interval);
            }
            link.pollAll(millis, arrivals);
            link.time.advance(MILLIS);
        }
        return arrivals;
    }

    /**
     * The delay is the latency exactly with no jitter: nothing before it, the datagram at it.
     */
    @Test
    void testLatency()
    {
        final Link link = new Link(conditions(0.1, 0.0, 0.0, 0.0, 0.0), 0L);
        final NetReader reader = new NetReader(UdpTransport.DEFAULT_MAX_PAYLOAD);
        link.send(1);

        assertNull(link.receiver.poll(reader));
        link.time.advance(99 * MILLIS);
        assertNull(link.receiver.poll(reader));
        link.time.advance(MILLIS);
        assertEquals(link.sender.getLocalAddress(), link.receiver.poll(reader));
        assertEquals(1, reader.readInt());
        assertNull(link.receiver.poll(reader));
    }

    /**
     * Delays are spread over {@code [latency - jitter, latency + jitter]} around the latency.
     */
    @Test
    void testJitter()
    {
        final List<Arrival> arrivals = run(new Link(conditions(0.1, 0.02, 0.0, 0.0, 0.0), 0L), 2000, 50);

        assertEquals(2000, arrivals.size());
        long sum = 0L;
        int min = Integer.MAX_VALUE;
        int max = 0;
        for (int i = 0; i < arrivals.size(); i++)
        {
            final Arrival arrival = arrivals.get(i);
            assertEquals(i, arrival.index);
            final int delay = arrival.millis - arrival.index * 50;
            min = Math.min(min, delay);
            max = Math.max(max, delay);
            sum += delay;
        }
        assertTrue(min >= 80 && min <= 81, "Shortest delay: " + min);
        assertTrue(max >= 119 && max <= 120, "Longest delay: " + max);
        final double mean = (double) sum / arrivals.size();
        assertEquals(100.5, mean, 1.0);
    }

    /**
     * Jitter alone never reorders: dense traffic arrives in sending order.
     */
    @Test
    void testJitterKeepsOrder()
    {
        final List<Arrival> arrivals = run(new Link(conditions(0.05, 0.04, 0.0, 0.0, 0.0), 0L), 5000, 1);

        assertEquals(5000, arrivals.size());
        for (int i = 0; i < arrivals.size(); i++)
        {
            assertEquals(i, arrivals.get(i).index);
        }
    }

    /**
     * A delay drawn below zero is zero: the datagram arrives at the poll that takes it.
     */
    @Test
    void testDelayClampedAtZero()
    {
        final List<Arrival> arrivals = run(new Link(conditions(0.01, 0.05, 0.0, 0.0, 0.0), 0L), 1000, 100);

        int immediate = 0;
        for (int i = 0; i < arrivals.size(); i++)
        {
            final Arrival arrival = arrivals.get(i);
            final int delay = arrival.millis - arrival.index * 100;
            assertTrue(delay >= 0 && delay <= 60, () -> "Delay: " + delay);
            if (delay == 0)
            {
                immediate++;
            }
        }
        assertEquals(0.4, (double) immediate / arrivals.size(), 0.05);
    }

    /**
     * The ratio of lost datagrams is the loss probability.
     */
    @Test
    void testLoss()
    {
        final List<Arrival> arrivals = run(new Link(conditions(0.0, 0.0, 0.1, 0.0, 0.0), 0L), MANY, 1);

        assertEquals(0.9, (double) arrivals.size() / MANY, RATIO_TOLERANCE);
        assertIncreasing(arrivals);
    }

    /**
     * The ratio of datagrams delivered twice is the duplication probability; a copy follows its original.
     */
    @Test
    void testDuplication()
    {
        final List<Arrival> arrivals = run(new Link(conditions(0.02, 0.01, 0.0, 0.05, 0.0), 0L), MANY, 1);

        assertEquals(0.05, (double) (arrivals.size() - MANY) / MANY, RATIO_TOLERANCE);
        final int[] seen = new int[MANY];
        int last = -1;
        for (int i = 0; i < arrivals.size(); i++)
        {
            final int index = arrivals.get(i).index;
            seen[index]++;
            assertTrue(index >= last, "Out of order");
            last = index;
        }
        for (int i = 0; i < MANY; i++)
        {
            assertTrue(seen[i] == 1 || seen[i] == 2, "Delivered " + seen[i] + " times");
        }
    }

    /**
     * The ratio of datagrams held is the reordering probability, and a held datagram arrives just after the next
     * datagram that is not held.
     */
    @Test
    void testReordering()
    {
        final List<Arrival> arrivals = run(new Link(conditions(0.01, 0.0, 0.0, 0.0, 0.3), 0L), 2000, 1);

        assertEquals(2000, arrivals.size());
        final boolean[] held = new boolean[2000];
        int max = -1;
        int count = 0;
        for (int i = 0; i < arrivals.size(); i++)
        {
            final int index = arrivals.get(i).index;
            if (index < max)
            {
                held[index] = true;
                count++;
            }
            max = Math.max(max, index);
        }
        assertEquals(0.3, (double) count / arrivals.size(), 0.03);

        max = -1;
        for (int i = 0; i < arrivals.size(); i++)
        {
            final int index = arrivals.get(i).index;
            if (held[index])
            {
                int next = index + 1;
                while (held[next])
                {
                    next++;
                }
                assertEquals(next, max, "Held datagram " + index);
            }
            max = Math.max(max, index);
        }
    }

    /**
     * A held datagram with no datagram after it is released one latency plus jitter after its own delay.
     */
    @Test
    void testReorderingDeadline()
    {
        final Link link = new Link(conditions(0.1, 0.0, 0.0, 0.0, 1.0), 0L);
        final NetReader reader = new NetReader(UdpTransport.DEFAULT_MAX_PAYLOAD);
        link.send(1);
        assertNull(link.receiver.poll(reader));

        link.time.advance(199 * MILLIS);
        assertNull(link.receiver.poll(reader));
        link.time.advance(MILLIS);
        assertEquals(link.sender.getLocalAddress(), link.receiver.poll(reader));
        assertEquals(1, reader.readInt());
    }

    /**
     * A held datagram is released just after its own copy, which is not held.
     */
    @Test
    void testReorderedAfterCopy()
    {
        final Link link = new Link(conditions(0.1, 0.0, 0.0, 1.0, 1.0), 0L);
        final NetReader reader = new NetReader(UdpTransport.DEFAULT_MAX_PAYLOAD);
        link.send(1);
        assertNull(link.receiver.poll(reader));

        link.time.advance(99 * MILLIS);
        assertNull(link.receiver.poll(reader));
        link.time.advance(MILLIS);
        assertEquals(link.sender.getLocalAddress(), link.receiver.poll(reader));
        assertEquals(link.sender.getLocalAddress(), link.receiver.poll(reader));
        assertNull(link.receiver.poll(reader));
    }

    /**
     * The same seed and time sequence give the same arrivals; another seed gives others.
     */
    @Test
    void testDeterministic()
    {
        final NetworkConditions conditions = new NetworkConditions(0.05, 0.02, 0.1, 0.05, 0.05, 11L);
        final NetworkConditions other = new NetworkConditions(0.05, 0.02, 0.1, 0.05, 0.05, 12L);

        final List<Arrival> first = run(new Link(conditions, 0L), 2000, 1);
        final List<Arrival> second = run(new Link(conditions, 0L), 2000, 1);
        final List<Arrival> third = run(new Link(other, 0L), 2000, 1);

        assertEquals(first, second);
        assertNotEquals(first, third);
    }

    /**
     * Times that wrap past {@code Long.MAX_VALUE} give the same arrivals as times from {@code 0}.
     */
    @Test
    void testTimeWraps()
    {
        final NetworkConditions conditions = new NetworkConditions(0.05, 0.02, 0.1, 0.05, 0.05, 13L);

        final List<Arrival> reference = run(new Link(conditions, 0L), 2000, 1);
        final List<Arrival> wrapping = run(new Link(conditions, Long.MAX_VALUE - 1000 * MILLIS), 2000, 1);

        assertEquals(reference, wrapping);
    }

    /**
     * Sending passes through at once: conditions apply to what the wrapper receives only.
     */
    @Test
    void testSendPassesThrough()
    {
        final Link link = new Link(conditions(1.0, 0.0, 0.0, 0.0, 0.0), 0L);
        final NetReader reader = new NetReader(UdpTransport.DEFAULT_MAX_PAYLOAD);

        link.receiver.send(datagram(2), link.sender.getLocalAddress());

        assertEquals(link.receiver.getLocalAddress(), link.sender.poll(reader));
        assertEquals(2, reader.readInt());
    }

    /**
     * Closing closes the wrapped transport, discards the delayed datagrams and is idempotent; the address, maximum
     * payload and counters are those of the wrapped transport.
     */
    @Test
    void testCloseAndDelegation()
    {
        final LoopbackNetwork network = new LoopbackNetwork();
        final ControllableNetworkTime time = new ControllableNetworkTime();
        final Transport inner = network.open(UdpTransport.EPHEMERAL_PORT, UdpTransport.LOWEST_MAX_PAYLOAD);
        final Transport sender = network.open(UdpTransport.EPHEMERAL_PORT, UdpTransport.HIGHEST_MAX_PAYLOAD);
        final ConditionedTransport wrapper = new ConditionedTransport(inner,
                                                                      new NetworkConditions(0.1, 0.0, 0.0, 0.0, 1.0, 1L),
                                                                      time);
        final NetReader reader = new NetReader(UdpTransport.LOWEST_MAX_PAYLOAD);
        final NetWriter large = new NetWriter(UdpTransport.HIGHEST_MAX_PAYLOAD);
        large.writeBoolean(true);
        while (large.getRemaining() > 0)
        {
            large.writeByte((byte) 0);
        }
        sender.send(large, inner.getLocalAddress());
        sender.send(datagram(1), inner.getLocalAddress());
        sender.send(datagram(2), inner.getLocalAddress());
        assertNull(wrapper.poll(reader));

        assertEquals(inner.getLocalAddress(), wrapper.getLocalAddress());
        assertEquals(UdpTransport.LOWEST_MAX_PAYLOAD, wrapper.getMaxPayload());
        assertEquals(1, wrapper.getOversizedDrops());
        assertEquals(0, wrapper.getSendFailures());

        wrapper.close();
        wrapper.close();

        assertThrows(IllegalStateException.class, () -> inner.poll(reader));
        assertThrows(IllegalStateException.class, () -> wrapper.poll(reader));
        final NetWriter writer = datagram(1);
        final NetAddress target = sender.getLocalAddress();
        assertThrows(IllegalStateException.class, () -> wrapper.send(writer, target));
    }

    /**
     * A missing transport, conditions or time is refused.
     */
    @Test
    void testArguments()
    {
        final LoopbackNetwork network = new LoopbackNetwork();
        final Transport inner = network.open(UdpTransport.EPHEMERAL_PORT);
        final NetworkConditions conditions = conditions(0.0, 0.0, 0.0, 0.0, 0.0);
        final ControllableNetworkTime time = new ControllableNetworkTime();

        assertThrows(IllegalArgumentException.class, () -> new ConditionedTransport(null, conditions, time));
        assertThrows(IllegalArgumentException.class, () -> new ConditionedTransport(inner, null, time));
        assertThrows(IllegalArgumentException.class, () -> new ConditionedTransport(inner, conditions, null));
    }

    /**
     * Asserts that arrivals are in sending order with no repeat.
     *
     * @param arrivals The arrivals.
     */
    private static void assertIncreasing(List<Arrival> arrivals)
    {
        for (int i = 1; i < arrivals.size(); i++)
        {
            assertTrue(arrivals.get(i).index > arrivals.get(i - 1).index, "Out of order at " + i);
        }
    }

    /**
     * Arrival of a datagram.
     *
     * @param millis The poll time, in milliseconds from the start.
     * @param index The index of the datagram.
     */
    private record Arrival(int millis, int index)
    {
    }

    /**
     * A plain loopback sender and a conditioned loopback receiver on a controllable time.
     */
    private static final class Link
    {
        /** Time of the link. */
        private final ControllableNetworkTime time;
        /** Sender, without conditions. */
        private final Transport sender;
        /** Receiver, conditioned. */
        private final Transport receiver;
        /** Reader of the arrivals. */
        private final NetReader reader = new NetReader(UdpTransport.DEFAULT_MAX_PAYLOAD);

        /**
         * Creates a link.
         *
         * @param conditions The conditions of the receiver.
         * @param start The first time, in nanoseconds.
         */
        Link(NetworkConditions conditions, long start)
        {
            final LoopbackNetwork network = new LoopbackNetwork();
            time = new ControllableNetworkTime(start);
            sender = network.open(UdpTransport.EPHEMERAL_PORT);
            receiver = new ConditionedTransport(network.open(UdpTransport.EPHEMERAL_PORT), conditions, time);
        }

        /**
         * Sends a datagram to the receiver.
         *
         * @param index The index written.
         */
        void send(int index)
        {
            sender.send(datagram(index), receiver.getLocalAddress());
        }

        /**
         * Polls every datagram due.
         *
         * @param millis The current time, in milliseconds from the start.
         * @param arrivals The arrivals, completed.
         */
        void pollAll(int millis, List<Arrival> arrivals)
        {
            while (receiver.poll(reader) != null)
            {
                arrivals.add(new Arrival(millis, reader.readInt()));
            }
        }
    }
}
