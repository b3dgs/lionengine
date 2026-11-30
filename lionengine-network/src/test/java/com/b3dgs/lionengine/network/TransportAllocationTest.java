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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.management.ManagementFactory;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.sun.management.ThreadMXBean;

/**
 * Allocation measure of sending and polling in steady state (REQ-NET-016, ADR-0039 section 1, ADR-0101).
 *
 * <p>
 * Over a {@link LoopbackNetwork}, over {@link ConditionedTransport} with every condition, and over
 * {@link UdpTransport} from one sender, sending and polling allocate nothing once warmed up; the JDK keeps the address
 * of the last sender of a UDP channel, so it allocates nothing either. From senders that alternate, the JDK creates a
 * socket address per datagram whose sender differs from the previous one: 120 bytes measured on OpenJDK 25.0.5 on
 * Linux (ADR-0101); the engine adds nothing to it, which the bound of this test checks without depending on the JDK
 * version. Warm-up and measure as {@code NetworkAllocationTest}: rounds until one allocates nothing, then the smallest
 * of up to {@value #MEASURES} measured rounds.
 * </p>
 */
final class TransportAllocationTest
{
    /** Datagrams per round. */
    private static final int DATAGRAMS = 10_000;
    /** Largest number of warm-up rounds before the measure. */
    private static final int WARM_UP_ROUNDS = 20;
    /** Largest number of measured rounds, the smallest kept. */
    private static final int MEASURES = 3;
    /** Allocation tolerance, in bytes, over every measured datagram. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Bound of the JDK allocation per datagram from alternating UDP senders, in bytes (120 measured). */
    private static final long SENDER_ADDRESS_BOUND = 256L;
    /** Most polls waiting for one UDP datagram on the local loopback interface. */
    private static final int SPINS = 10_000_000;
    /** Local loopback address. */
    private static final String LOOPBACK = "127.0.0.1";
    /** Time step of the conditioned round, in nanoseconds: one millisecond. */
    private static final long STEP = 1_000_000L;

    /**
     * Opens a UDP transport on the local loopback address.
     *
     * @return The transport.
     */
    private static Transport udp()
    {
        return UdpTransport.open(NetAddress.parse(LOOPBACK, UdpTransport.EPHEMERAL_PORT),
                                 UdpTransport.DEFAULT_MAX_PAYLOAD);
    }

    /** Writer of the datagrams. */
    private final NetWriter writer = new NetWriter(UdpTransport.DEFAULT_MAX_PAYLOAD);
    /** Reader of the datagrams. */
    private final NetReader reader = new NetReader(UdpTransport.DEFAULT_MAX_PAYLOAD);
    /** Time of the conditioned round. */
    private final ControllableNetworkTime time = new ControllableNetworkTime();
    /** Datagrams received. */
    private int received;
    /** Sum of the values received, so that the reads are not removed. */
    private long total;
    /** Sending transports. */
    private Transport[] senders;
    /** Receiving transport. */
    private Transport receiver;

    /**
     * Closes the transports.
     */
    @AfterEach
    void close()
    {
        for (final Transport sender : senders)
        {
            sender.close();
        }
        receiver.close();
    }

    /**
     * Measures the bytes allocated by a round in steady state, after the warm-up rounds.
     *
     * @param round The round.
     * @return The bytes allocated by the measured round.
     */
    private long measureSteadyState(Round round)
    {
        final ThreadMXBean bean = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        int rounds = 0;
        long warmUp;
        do
        {
            warmUp = measure(bean, round);
            rounds++;
        }
        while (warmUp > 0L && rounds < WARM_UP_ROUNDS);
        long allocated = measure(bean, round);
        for (int i = 1; i < MEASURES && allocated >= ALLOCATION_TOLERANCE; i++)
        {
            allocated = Math.min(allocated, measure(bean, round));
        }
        return allocated;
    }

    /**
     * Runs a round of {@value #DATAGRAMS} datagrams and measures the bytes allocated by the thread meanwhile.
     *
     * @param bean The thread bean.
     * @param round The round.
     * @return The allocated bytes.
     */
    private static long measure(ThreadMXBean bean, Round round)
    {
        final long before = bean.getCurrentThreadAllocatedBytes();
        for (int i = 0; i < DATAGRAMS; i++)
        {
            round.step(i);
        }
        return bean.getCurrentThreadAllocatedBytes() - before;
    }

    /**
     * Sends a datagram from a sender in turn to the receiver.
     *
     * @param step The index of the datagram.
     */
    private void send(int step)
    {
        writer.clear();
        writer.writeInt(step);
        writer.writeLong(step * 31L);
        senders[step % senders.length].send(writer, receiver.getLocalAddress());
    }

    /**
     * Polls every datagram waiting at the receiver.
     */
    private void pollAll()
    {
        while (receiver.poll(reader) != null)
        {
            total += reader.readInt() + reader.readLong();
            received++;
        }
    }

    /**
     * Sends a datagram over UDP and polls until it arrives.
     *
     * @param step The index of the datagram.
     */
    private void sendUdp(int step)
    {
        send(step);
        int spins = 0;
        while (receiver.poll(reader) == null && spins < SPINS)
        {
            spins++;
        }
        total += reader.readInt();
        received++;
    }

    /**
     * Over a loopback network, sending and polling allocate nothing.
     */
    @Test
    void testLoopback()
    {
        final LoopbackNetwork network = new LoopbackNetwork();
        senders = new Transport[]
        {
            network.open(UdpTransport.EPHEMERAL_PORT), network.open(UdpTransport.EPHEMERAL_PORT)
        };
        receiver = network.open(UdpTransport.EPHEMERAL_PORT);

        final long allocated = measureSteadyState(step ->
        {
            send(step);
            pollAll();
        });

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertNotEquals(0L, total);
    }

    /**
     * Over a conditioned transport with latency, jitter, loss, duplication and reordering, sending and polling allocate
     * nothing once the pool holds the largest number of delayed datagrams.
     */
    @Test
    void testConditioned()
    {
        final LoopbackNetwork network = new LoopbackNetwork();
        final NetworkConditions conditions = new NetworkConditions(0.05, 0.01, 0.1, 0.05, 0.05, 42L);
        senders = new Transport[]
        {
            network.open(UdpTransport.EPHEMERAL_PORT)
        };
        receiver = new ConditionedTransport(network.open(UdpTransport.EPHEMERAL_PORT), conditions, time);

        final long allocated = measureSteadyState(step ->
        {
            time.advance(STEP);
            send(step);
            pollAll();
        });

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(received > 0);
    }

    /**
     * Over UDP from one sender, sending and polling allocate nothing, the JDK included.
     */
    @Test
    void testUdpOneSender()
    {
        senders = new Transport[]
        {
            udp()
        };
        receiver = udp();

        final long allocated = measureSteadyState(this::sendUdp);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertEquals(0, receiver.getOversizedDrops());
    }

    /**
     * Over UDP from two senders in turn, only the JDK allocates: a socket address per datagram, the sender changing
     * each time.
     */
    @Test
    void testUdpAlternatingSenders()
    {
        senders = new Transport[]
        {
            udp(), udp()
        };
        receiver = udp();

        final long allocated = measureSteadyState(this::sendUdp);

        final long perDatagram = allocated / DATAGRAMS;
        assertTrue(perDatagram <= SENDER_ADDRESS_BOUND, () -> "Allocated bytes per datagram: " + perDatagram);
        assertEquals(0, receiver.getSendFailures());
    }

    /**
     * One step of a measured round.
     */
    @FunctionalInterface
    private interface Round
    {
        /**
         * Runs a step.
         *
         * @param step The index of the step.
         */
        void step(int step);
    }
}
