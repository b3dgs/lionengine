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

import org.junit.jupiter.api.Test;

import com.sun.management.ThreadMXBean;

/**
 * Allocation measure of the wire path: writing a packet (header, values of every type, a string), sealing it, loading
 * it, opening it, reading its values, closing it, recording its sequence in the ack window, and dropping corrupted,
 * truncated and malformed packets allocate nothing per packet (REQ-NET-003, REQ-NET-015, REQ-NET-016, ADR-0039,
 * ADR-0100). Reading a string creates it, so the string written is not read back here.
 *
 * <p>
 * Each measure follows a warm-up in rounds of {@value #PACKETS} packets, repeated until a round allocates nothing (at
 * most {@value #WARM_UP_ROUNDS} rounds), then keeps the smallest of up to {@value #MEASURES} measured rounds, as
 * {@code CameraAllocationTest} does: the JVM allocates a little once while it compiles the measured code; code that
 * allocates per packet allocates in every round and fails.
 * </p>
 */
final class NetworkAllocationTest
{
    /** Measured packets, also the packets of a warm-up round. */
    private static final int PACKETS = 10_000;
    /** Largest number of warm-up rounds before the measure. */
    private static final int WARM_UP_ROUNDS = 20;
    /** Largest number of measured rounds, the smallest kept. */
    private static final int MEASURES = 3;
    /** Allocation tolerance, in bytes, over every measured packet. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Capacity of a datagram, the default of ADR-0039. */
    private static final int CAPACITY = 1200;

    /** Codec of the packets. */
    private final PacketCodec codec = new PacketCodec();
    /** Header written. */
    private final PacketHeader sent = new PacketHeader();
    /** Header read. */
    private final PacketHeader received = new PacketHeader();
    /** Writer of the packets. */
    private final NetWriter writer = new NetWriter(CAPACITY);
    /** Reader of the packets. */
    private final NetReader reader = new NetReader(CAPACITY);
    /** Received sequences. */
    private final AckWindow window = new AckWindow();
    /** Copy of a packet, corrupted. */
    private final byte[] corrupted = new byte[CAPACITY];
    /** Dropped packets, by cause ordinal. */
    private final int[] drops = new int[DropCause.values().length];
    /** Sum of the values read, so that the reads are not removed. */
    private long total;
    /** Packets accepted. */
    private int accepted;

    /**
     * Creates the test.
     */
    NetworkAllocationTest()
    {
        super();
    }

    /**
     * Measures the bytes allocated by {@value #PACKETS} packets in steady state, after the warm-up rounds.
     *
     * @return The bytes allocated by the measured packets.
     */
    private long measureSteadyState()
    {
        final ThreadMXBean bean = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        final int[] index = new int[1];
        int round = 0;
        long warmUp;
        do
        {
            warmUp = measure(bean, index);
            round++;
        }
        while (warmUp > 0L && round < WARM_UP_ROUNDS);
        long allocated = measure(bean, index);
        for (int i = 1; i < MEASURES && allocated >= ALLOCATION_TOLERANCE; i++)
        {
            allocated = Math.min(allocated, measure(bean, index));
        }
        return allocated;
    }

    /**
     * Sends and receives {@value #PACKETS} packets and measures the bytes allocated by the thread meanwhile.
     *
     * @param bean The thread bean.
     * @param index The index of the next packet, increased by each packet.
     * @return The allocated bytes.
     */
    private long measure(ThreadMXBean bean, int[] index)
    {
        final long before = bean.getCurrentThreadAllocatedBytes();
        for (int i = 0; i < PACKETS; i++)
        {
            packet(index[0]);
            index[0]++;
        }
        return bean.getCurrentThreadAllocatedBytes() - before;
    }

    /**
     * Writes, seals, loads, opens, reads and closes one packet, then drops a corrupted, a truncated and a malformed
     * copy.
     *
     * @param step The index of the packet.
     */
    private void packet(int step)
    {
        final int sequence = Sequences.next(step & Sequences.MASK);
        sent.set(PacketType.DATA, 0x5EED_0000_0000_0001L, sequence, window.getAck(), window.getAckBits());
        PacketCodec.begin(writer, sent);
        writer.writeVarInt(step);
        writer.writeSignedVarInt(-step);
        writer.writeVarLong(step * 31L);
        writer.writeSignedVarLong(-step * 31L);
        writer.writeInt(step);
        writer.writeLong(step);
        writer.writeFloat(step * 0.5F);
        writer.writeDouble(step * 0.25);
        writer.writeBoolean((step & 1) == 0);
        writer.writeByte((byte) step);
        writer.writeString("frame", 8);
        codec.seal(writer);

        reader.load(writer);
        if (codec.open(reader, received) == null)
        {
            total += reader.readVarInt() + reader.readSignedVarInt() + reader.readVarLong() + reader.readSignedVarLong();
            total += reader.readInt() + reader.readLong() + (long) reader.readFloat() + (long) reader.readDouble();
            total += (reader.readBoolean() ? 1 : 0) + reader.readByte();
            if (PacketCodec.close(reader) == null && window.receive(received.getSequence()))
            {
                accepted++;
            }
        }

        System.arraycopy(writer.getBuffer(), 0, corrupted, 0, writer.getSize());
        corrupted[PacketHeader.SIZE + (step & 7)] ^= 1;
        reader.load(corrupted, 0, writer.getSize());
        count(codec.open(reader, received));
        reader.load(corrupted, 0, PacketHeader.SIZE - 1);
        count(codec.open(reader, received));
        reader.load(writer);
        count(codec.open(reader, received));
        reader.readLong();
        reader.readLong();
        reader.readLong();
        reader.readLong();
        reader.readLong();
        reader.readLong();
        count(PacketCodec.close(reader));
    }

    /**
     * Counts a drop cause as a session does.
     *
     * @param cause The cause, or {@code null} when accepted.
     */
    private void count(DropCause cause)
    {
        if (cause != null)
        {
            drops[cause.ordinal()]++;
        }
    }

    /**
     * The wire path of {@value #PACKETS} packets allocates nothing in steady state.
     */
    @Test
    void testPacketsAllocateNothing()
    {
        final long allocated = measureSteadyState();

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertNotEquals(0L, total);
        assertEquals(drops[DropCause.CHECKSUM.ordinal()], drops[DropCause.TRUNCATED.ordinal()]);
        assertEquals(drops[DropCause.CHECKSUM.ordinal()], drops[DropCause.MALFORMED.ordinal()]);
        assertEquals(drops[DropCause.CHECKSUM.ordinal()], accepted);
        assertTrue(AckWindow.isAcknowledged(window.getAck(), window.getAckBits(), received.getSequence()));
    }
}
