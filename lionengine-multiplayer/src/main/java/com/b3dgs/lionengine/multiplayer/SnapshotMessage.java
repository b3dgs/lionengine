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
package com.b3dgs.lionengine.multiplayer;

import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;

/**
 * The bytes of one encoded snapshot, reused: the value of the message type of the snapshots (ADR-0113).
 *
 * <p>
 * Wire layout of a complete snapshot: the kind byte {@value #COMPLETE}, the server tick (varint), the object count
 * (varint), then for each object by ascending network id: the network id, the rank of its object type and its owner
 * (varints), the mask of its replicated traits (varlong, bit {@code r} for the trait of rank {@code r}), then for each
 * trait of the mask by ascending rank, the number of bytes its codec wrote (varint) and those bytes.
 * </p>
 */
final class SnapshotMessage
{
    /** Largest snapshot, in bytes: the largest game message of {@code network}. */
    static final int CAPACITY = 65_536;
    /** Kind of a complete snapshot. */
    static final byte COMPLETE = 0;
    /** Tick of a message whose header is malformed. */
    static final long INVALID = -1L;

    /** Bits of a varint group. */
    private static final int GROUP_BITS = 7;
    /** Mask of the value bits of a varint byte. */
    private static final int GROUP_MASK = 0x7F;
    /** Bit of a varint byte telling that another byte follows. */
    private static final int GROUP_MORE = 0x80;
    /** Largest bytes of an {@code int} varint. */
    private static final int MAX_VARINT_BYTES = 5;

    /** The bytes. */
    private final byte[] data = new byte[CAPACITY];
    /** The number of bytes used. */
    private int length;

    /**
     * Creates an empty message.
     */
    SnapshotMessage()
    {
        super();
    }

    /**
     * Returns the number of bytes.
     *
     * @return The length.
     */
    int getLength()
    {
        return length;
    }

    /**
     * Takes the remaining bytes of a reader; a reader holding more than {@value #CAPACITY} bytes fails and leaves an
     * empty message.
     *
     * @param reader The reader, read to its end.
     */
    void copyFrom(NetReader reader)
    {
        final int remaining = reader.getRemaining();
        if (remaining > CAPACITY)
        {
            reader.fail();
            length = 0;
        }
        else
        {
            for (int i = 0; i < remaining; i++)
            {
                data[i] = reader.readByte();
            }
            length = remaining;
        }
    }

    /**
     * Takes the bytes of another message.
     *
     * @param other The message.
     */
    void copyFrom(SnapshotMessage other)
    {
        System.arraycopy(other.data, 0, data, 0, other.length);
        length = other.length;
    }

    /**
     * Writes the bytes into a writer.
     *
     * @param writer The writer.
     */
    void writeTo(NetWriter writer)
    {
        for (int i = 0; i < length; i++)
        {
            writer.writeByte(data[i]);
        }
    }

    /**
     * Loads the bytes into a reader.
     *
     * @param reader The reader, at least {@value #CAPACITY} bytes.
     */
    void loadInto(NetReader reader)
    {
        reader.load(data, 0, length);
    }

    /**
     * Reads the tick of the header without a reader.
     *
     * @return The tick, in {@code [0, Integer.MAX_VALUE]}, or {@value #INVALID} if the kind is not {@value #COMPLETE}
     *         or the tick is malformed or negative.
     */
    long peekTick()
    {
        long tick = INVALID;
        if (length > 1 && data[0] == COMPLETE)
        {
            long value = 0L;
            int index = 1;
            boolean more = true;
            while (more && index < length && index <= MAX_VARINT_BYTES)
            {
                final int group = data[index];
                value |= (long) (group & GROUP_MASK) << (GROUP_BITS * (index - 1));
                more = (group & GROUP_MORE) != 0;
                index++;
            }
            if (!more && value <= Integer.MAX_VALUE)
            {
                tick = value;
            }
        }
        return tick;
    }
}
