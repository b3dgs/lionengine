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

/**
 * The last {@value Protocol#LOSS_WINDOW} packets sent on a connection with a sequence number: their sending time and
 * whether the peer acknowledged them, for the round trip and the loss of {@link ConnectionStats} (REQ-NET-012,
 * ADR-0039 section 10, ADR-0103).
 *
 * <p>
 * A ring indexed by the sequence number modulo {@value Protocol#LOSS_WINDOW}; preallocated, no allocation. Runtime
 * thread; not thread-safe.
 * </p>
 */
final class SentPackets
{
    /** Mask of the ring index. */
    private static final int MASK = Protocol.LOSS_WINDOW - 1;

    /** Sequence number of each slot. */
    private final int[] sequences = new int[Protocol.LOSS_WINDOW];
    /** Sending time of each slot, in nanoseconds. */
    private final long[] times = new long[Protocol.LOSS_WINDOW];
    /** {@code true} when the packet of the slot was acknowledged. */
    private final boolean[] acked = new boolean[Protocol.LOSS_WINDOW];
    /** {@code true} when the slot holds a sent packet. */
    private final boolean[] used = new boolean[Protocol.LOSS_WINDOW];
    /** Newest acknowledged sequence number, valid when {@link #anyAcked}. */
    private int newestAcked;
    /** {@code true} once a packet was acknowledged. */
    private boolean anyAcked;

    /**
     * Creates an empty ring.
     */
    SentPackets()
    {
        super();
    }

    /**
     * Forgets every packet, at the start of a connection.
     */
    void reset()
    {
        for (int i = 0; i < Protocol.LOSS_WINDOW; i++)
        {
            used[i] = false;
            acked[i] = false;
        }
        anyAcked = false;
        newestAcked = 0;
    }

    /**
     * Records a sent packet, replacing the one sent {@value Protocol#LOSS_WINDOW} packets before.
     *
     * @param sequence Its sequence number.
     * @param now Its sending time, in nanoseconds.
     */
    void sent(int sequence, long now)
    {
        final int index = sequence & MASK;
        sequences[index] = sequence;
        times[index] = now;
        acked[index] = false;
        used[index] = true;
    }

    /**
     * Records the acknowledgements of a received packet: each recorded packet newly acknowledged adds a round trip
     * measure; then the loss is updated.
     *
     * @param ack The newest sequence number the peer received.
     * @param ackBits Bit {@code i} set when the peer received {@code ack - 1 - i}.
     * @param now The receiving time, in nanoseconds.
     * @param stats The measurements to update.
     */
    void acknowledge(int ack, int ackBits, long now, ConnectionStats stats)
    {
        acknowledge(ack, now, stats);
        for (int i = 0; i < AckWindow.BITS; i++)
        {
            if ((ackBits & (1 << i)) != 0)
            {
                acknowledge((ack - 1 - i) & Sequences.MASK, now, stats);
            }
        }
        stats.setPacketLoss(loss());
    }

    /**
     * Records the acknowledgement of one sequence number, if its packet is in the ring and not acknowledged yet.
     *
     * @param sequence The sequence number.
     * @param now The receiving time, in nanoseconds.
     * @param stats The measurements to update.
     */
    private void acknowledge(int sequence, long now, ConnectionStats stats)
    {
        final int index = sequence & MASK;
        if (used[index] && !acked[index] && sequences[index] == sequence)
        {
            acked[index] = true;
            stats.measureRoundTrip(Protocol.seconds(now - times[index]));
            if (!anyAcked || Sequences.isNewer(sequence, newestAcked))
            {
                newestAcked = sequence;
                anyAcked = true;
            }
        }
    }

    /**
     * Computes the loss: among the recorded packets not newer than the newest acknowledged one, the ratio of those not
     * acknowledged.
     *
     * @return The loss, in {@code [0, 1]}, {@code 0} when no packet can be judged.
     */
    private double loss()
    {
        int judged = 0;
        int lost = 0;
        for (int i = 0; i < Protocol.LOSS_WINDOW; i++)
        {
            if (anyAcked && used[i] && !Sequences.isNewer(sequences[i], newestAcked))
            {
                judged++;
                if (!acked[i])
                {
                    lost++;
                }
            }
        }
        final double loss;
        if (judged > 0)
        {
            loss = (double) lost / judged;
        }
        else
        {
            loss = 0.0;
        }
        return loss;
    }
}
