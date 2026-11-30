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
 * Unreliable messages received from one peer: the newest delivered sequence of each stream, and the partial messages
 * being reassembled (REQ-NET-004, ADR-0039 section 3, ADR-0106).
 *
 * <ul>
 * <li>Newest wins: a message of a stream is delivered only if it is the first of its stream or newer than the last
 * delivered one (the sequence comparison of the packets, with wrap-around).</li>
 * <li>At most {@value Protocol#PARTIALS} partial messages are kept; a partial message is dropped
 * {@value Protocol#PARTIAL_LIFETIME} s after its first fragment, when a message of its stream at least as new is
 * delivered, or when a new partial message needs its place (the oldest first). A fragment whose count differs from
 * the one of its partial message is ignored.</li>
 * </ul>
 *
 * <p>
 * Arrays allocated once; the partial messages grow to the largest message they held. Runtime thread; not thread-safe.
 * </p>
 */
final class UnreliableReceiver
{
    /** Lifetime of a partial message, in nanoseconds. */
    private static final long LIFETIME = Protocol.nanos(Protocol.PARTIAL_LIFETIME);

    /** Last delivered sequence of each stream. */
    private final int[] last = new int[Protocol.STREAMS];
    /** {@code true} once a message of the stream was delivered. */
    private final boolean[] delivered = new boolean[Protocol.STREAMS];
    /** Partial messages. */
    private final PartialMessage[] partials = new PartialMessage[Protocol.PARTIALS];

    /**
     * Creates a receiver with nothing delivered.
     */
    UnreliableReceiver()
    {
        for (int i = 0; i < Protocol.PARTIALS; i++)
        {
            partials[i] = new PartialMessage();
        }
    }

    /**
     * Forgets every stream and partial message, at the start of a connection.
     */
    void reset()
    {
        for (int i = 0; i < Protocol.STREAMS; i++)
        {
            delivered[i] = false;
        }
        for (int i = 0; i < Protocol.PARTIALS; i++)
        {
            partials[i].clear();
        }
    }

    /**
     * Tells whether a message is newer than the last delivered one of its stream.
     *
     * @param stream The stream id.
     * @param sequence The stream sequence of the message.
     * @return {@code true} if it is the first of its stream or newer than the last delivered one.
     */
    boolean isWanted(int stream, int sequence)
    {
        return !delivered[stream] || Sequences.isNewer(sequence, last[stream]);
    }

    /**
     * Records a delivered message: the older messages of its stream are no longer wanted, and their partial messages
     * are dropped.
     *
     * @param stream The stream id.
     * @param sequence The stream sequence of the message.
     */
    void delivered(int stream, int sequence)
    {
        last[stream] = sequence;
        delivered[stream] = true;
        for (int i = 0; i < Protocol.PARTIALS; i++)
        {
            final PartialMessage partial = partials[i];
            if (partial.isUsed()
                && partial.getStream() == stream
                && !Sequences.isNewer(partial.getSequence(), sequence))
            {
                partial.clear();
            }
        }
    }

    /**
     * Returns the partial message of a fragment: the one being reassembled, or a new one, after dropping the expired
     * ones.
     *
     * @param stream The stream id.
     * @param sequence The stream sequence, {@linkplain #isWanted(int, int) wanted}.
     * @param count The fragments of the message.
     * @param fragmentSize The fragment size of the connection.
     * @param now The current time, in nanoseconds.
     * @return The partial message to put the fragment in, or {@code null} if the count differs from the one of the
     *         message being reassembled.
     */
    PartialMessage find(int stream, int sequence, int count, int fragmentSize, long now)
    {
        PartialMessage partial = null;
        for (int i = 0; i < Protocol.PARTIALS; i++)
        {
            if (partials[i].isExpired(now, LIFETIME))
            {
                partials[i].clear();
            }
            else if (partials[i].matches(stream, sequence))
            {
                partial = partials[i];
            }
        }
        if (partial == null)
        {
            partial = place();
            partial.start(stream, sequence, count, fragmentSize, now);
        }
        else if (partial.getCount() != count)
        {
            partial = null;
        }
        return partial;
    }

    /**
     * Returns the place of a new partial message: an unused one, otherwise the oldest.
     *
     * @return The partial message to start.
     */
    private PartialMessage place()
    {
        PartialMessage place = partials[0];
        for (int i = 1; place.isUsed() && i < Protocol.PARTIALS; i++)
        {
            final PartialMessage partial = partials[i];
            if (!partial.isUsed() || partial.getStart() - place.getStart() < 0L)
            {
                place = partial;
            }
        }
        return place;
    }
}
