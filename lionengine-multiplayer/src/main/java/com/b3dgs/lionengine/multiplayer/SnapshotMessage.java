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
 * The bytes of one encoded snapshot, reused: the value of the message type of the snapshots (ADR-0113, ADR-0115).
 *
 * <p>
 * Every snapshot is preceded on the wire by the world epoch of its server world (varint, ADR-0130), the
 * acknowledgement of the input frames of its player (varint, the tick of the newest frame the server took from that
 * player plus one, {@code 0} for none, ADR-0118), then by its input lead (varint, {@code 0} for none, otherwise the
 * zigzag form of the lead plus one, ADR-0125), held apart from the bytes by {@link #getEpoch()},
 * {@link #getFrameAck()} and {@link #getLead()}.
 * </p>
 *
 * <p>
 * Wire layout of a complete snapshot: the kind byte {@value #COMPLETE}, the server tick (varint), the object count
 * (varint), then for each object by ascending network id: the network id, the rank of its object type and its owner
 * (varints), the mask of its replicated traits (varlong, bit {@code r} for the trait of rank {@code r}), then for each
 * trait of the mask by ascending rank, the number of bytes its codec wrote (varint) and those bytes.
 * </p>
 *
 * <p>
 * Wire layout of a delta snapshot: the kind byte {@value #DELTA}, the server tick, the distance from its baseline tick
 * (varint, at least {@code 1}), the count of removed objects and their network ids ascending, the count of new or
 * changed objects, then for each of them by ascending network id: the network id, the type rank, the owner, the trait
 * mask (every replicated trait the object holds), the sent mask (the traits whose bytes differ from the baseline, every
 * trait for a new object), and for each trait of the sent mask by ascending rank its length and bytes. An object equal
 * to its baseline is left out; a trait of the mask not sent keeps the bytes of the baseline; a trait out of the mask is
 * removed.
 * </p>
 *
 * <p>
 * The bytes grow at a larger snapshot (a warm-up cost): a snapshot received holds at most {@value #CAPACITY} bytes,
 * the largest game message of {@code network}; a complete snapshot rebuilt by a client from a delta may hold more.
 * </p>
 */
final class SnapshotMessage
{
    /** Largest snapshot sent, in bytes: the largest game message of {@code network}. */
    static final int CAPACITY = 65_536;
    /** Kind of a complete snapshot. */
    static final byte COMPLETE = 0;
    /** Kind of a delta snapshot. */
    static final byte DELTA = 1;
    /** Tick of a message whose header is malformed. */
    static final long INVALID = -1L;
    /** No input lead: no frame taken from the player since its previous snapshot. */
    static final int NO_LEAD = Integer.MIN_VALUE;
    /** Largest input lead: a frame further ahead is dropped by the server. */
    static final int MAX_LEAD = PlayerInput.BUFFER - 1;

    /** Bits of a varint group. */
    private static final int GROUP_BITS = 7;
    /** Mask of the value bits of a varint byte. */
    private static final int GROUP_MASK = 0x7F;
    /** Bit of a varint byte telling that another byte follows. */
    private static final int GROUP_MORE = 0x80;
    /** Largest bytes of an {@code int} varint. */
    private static final int MAX_VARINT_BYTES = 5;
    /** Largest bytes of a {@code long} varint. */
    private static final int MAX_VARLONG_BYTES = 10;

    /** The bytes. */
    private byte[] data;
    /** The number of bytes used. */
    private int length;
    /** The world epoch. */
    private int epoch;
    /** The tick of the newest input frame acknowledged, {@link PlayerBaseline#NONE} for none. */
    private int frameAck = PlayerBaseline.NONE;
    /** The input lead, {@link #NO_LEAD} for none. */
    private int lead = NO_LEAD;
    /** The value of the last varint peeked. */
    private long peeked;
    /** The index after the last varint peeked, {@code -1} if malformed. */
    private int peekedEnd;

    /**
     * Returns the size of an unsigned varint.
     *
     * @param value The value, its 32 bits unsigned.
     * @return The bytes {@link NetWriter#writeVarInt(int)} writes for it.
     */
    static int sizeOfVarInt(int value)
    {
        int size = 1;
        int rest = value >>> GROUP_BITS;
        while (rest != 0)
        {
            size++;
            rest >>>= GROUP_BITS;
        }
        return size;
    }

    /**
     * Encodes an input lead for the wire: {@code 0} for none, otherwise its zigzag form plus one, an unsigned value.
     *
     * @param lead The lead, or {@link #NO_LEAD}.
     * @return The value to write as an unsigned varint.
     */
    static int encodeLead(int lead)
    {
        int code = 0;
        if (lead != NO_LEAD)
        {
            code = ((lead << 1) ^ (lead >> (Integer.SIZE - 1))) + 1;
        }
        return code;
    }

    /**
     * Decodes an input lead read from the wire.
     *
     * @param code The unsigned value read.
     * @return The lead, or {@link #NO_LEAD} for {@code 0}.
     */
    static int decodeLead(int code)
    {
        int lead = NO_LEAD;
        if (code != 0)
        {
            final int zigzag = code - 1;
            lead = (zigzag >>> 1) ^ -(zigzag & 1);
        }
        return lead;
    }

    /**
     * Creates an empty message of {@value #CAPACITY} bytes.
     */
    SnapshotMessage()
    {
        this(CAPACITY);
    }

    /**
     * Creates an empty message.
     *
     * @param capacity The initial capacity, in bytes, at least {@code 1}; it grows when needed.
     */
    SnapshotMessage(int capacity)
    {
        data = new byte[capacity];
    }

    /**
     * Sets the world epoch.
     *
     * @param value The epoch of the server world, not negative.
     */
    void setEpoch(int value)
    {
        epoch = value;
    }

    /**
     * Returns the world epoch.
     *
     * @return The epoch of the server world.
     */
    int getEpoch()
    {
        return epoch;
    }

    /**
     * Sets the acknowledgement of the input frames.
     *
     * @param tick The tick of the newest input frame taken, or {@link PlayerBaseline#NONE} for none.
     */
    void setFrameAck(int tick)
    {
        frameAck = tick;
    }

    /**
     * Returns the acknowledgement of the input frames.
     *
     * @return The tick of the newest input frame taken, or {@link PlayerBaseline#NONE} for none.
     */
    int getFrameAck()
    {
        return frameAck;
    }

    /**
     * Sets the input lead.
     *
     * @param value The smallest margin of the frames taken from the player since its previous snapshot, at most
     *            {@link #MAX_LEAD}, or {@link #NO_LEAD} for none.
     */
    void setLead(int value)
    {
        lead = value;
    }

    /**
     * Returns the input lead.
     *
     * @return The smallest margin of the frames taken from the player since its previous snapshot, or
     *         {@link #NO_LEAD} for none.
     */
    int getLead()
    {
        return lead;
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
     * Returns a byte.
     *
     * @param index The index, in {@code [0, getLength())}.
     * @return The byte.
     */
    byte get(int index)
    {
        return data[index];
    }

    /**
     * Empties the message, keeping its capacity.
     */
    void clear()
    {
        length = 0;
    }

    /**
     * Appends a byte.
     *
     * @param value The byte, its 8 low bits.
     */
    void appendByte(int value)
    {
        ensure(1);
        data[length] = (byte) value;
        length++;
    }

    /**
     * Appends an unsigned varint, as {@link NetWriter#writeVarInt(int)} writes it.
     *
     * @param value The value, its 32 bits unsigned.
     */
    void appendVarInt(int value)
    {
        ensure(MAX_VARINT_BYTES);
        int rest = value;
        while ((rest & ~GROUP_MASK) != 0)
        {
            data[length] = (byte) (rest & GROUP_MASK | GROUP_MORE);
            length++;
            rest >>>= GROUP_BITS;
        }
        data[length] = (byte) rest;
        length++;
    }

    /**
     * Appends an unsigned varint of a {@code long}, as {@link NetWriter#writeVarLong(long)} writes it.
     *
     * @param value The value, its 64 bits unsigned.
     */
    void appendVarLong(long value)
    {
        ensure(MAX_VARLONG_BYTES);
        long rest = value;
        while ((rest & ~GROUP_MASK) != 0L)
        {
            data[length] = (byte) (rest & GROUP_MASK | GROUP_MORE);
            length++;
            rest >>>= GROUP_BITS;
        }
        data[length] = (byte) rest;
        length++;
    }

    /**
     * Appends bytes of an array.
     *
     * @param source The array.
     * @param from The index of the first byte.
     * @param count The number of bytes.
     */
    void append(byte[] source, int from, int count)
    {
        ensure(count);
        System.arraycopy(source, from, data, length, count);
        length += count;
    }

    /**
     * Appends bytes of another message.
     *
     * @param source The message.
     * @param from The index of the first byte.
     * @param count The number of bytes.
     */
    void append(SnapshotMessage source, int from, int count)
    {
        append(source.data, from, count);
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
        length = 0;
        if (remaining > CAPACITY)
        {
            reader.fail();
        }
        else
        {
            ensure(remaining);
            for (int i = 0; i < remaining; i++)
            {
                data[i] = reader.readByte();
            }
            length = remaining;
        }
    }

    /**
     * Takes the bytes and the acknowledgement of the input frames of another message.
     *
     * @param other The message.
     */
    void copyFrom(SnapshotMessage other)
    {
        epoch = other.epoch;
        frameAck = other.frameAck;
        lead = other.lead;
        length = 0;
        append(other.data, 0, other.length);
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
     * Loads the bytes into a reader, or into a new reader when they exceed its capacity (a warm-up cost).
     *
     * @param reader The reader.
     * @return The reader loaded: {@code reader}, or a new one of at least twice its capacity.
     */
    NetReader load(NetReader reader)
    {
        NetReader loaded = reader;
        if (length > reader.getCapacity())
        {
            loaded = new NetReader(Math.max(length, reader.getCapacity() * 2));
        }
        loaded.load(data, 0, length);
        return loaded;
    }

    /**
     * Loads a range of the bytes into a reader, or into a new reader when it exceeds its capacity (a warm-up cost).
     *
     * @param reader The reader.
     * @param from The index of the first byte.
     * @param count The number of bytes, the range inside the length.
     * @return The reader loaded: {@code reader}, or a new one of at least twice its capacity.
     */
    NetReader load(NetReader reader, int from, int count)
    {
        NetReader loaded = reader;
        if (count > reader.getCapacity())
        {
            loaded = new NetReader(Math.max(count, reader.getCapacity() * 2));
        }
        loaded.load(data, from, count);
        return loaded;
    }

    /**
     * Tells whether the kind byte is the delta kind.
     *
     * @return {@code true} for a delta snapshot.
     */
    boolean isDelta()
    {
        return length > 0 && data[0] == DELTA;
    }

    /**
     * Reads the tick of the header without a reader: for a complete snapshot its tick, for a delta its tick once its
     * distance is valid too.
     *
     * @return The tick, in {@code [0, Integer.MAX_VALUE]}, or {@value #INVALID} if the kind is unknown or the header is
     *         malformed.
     */
    long peekTick()
    {
        long tick = INVALID;
        if (length > 1 && (data[0] == COMPLETE || data[0] == DELTA))
        {
            peekVarInt(1);
            final long value = peeked;
            if (peekedEnd > 0 && (data[0] == COMPLETE || peekBaseline(value) != INVALID))
            {
                tick = value;
            }
        }
        return tick;
    }

    /**
     * Reads the baseline tick of a delta snapshot without a reader.
     *
     * @return The tick of its baseline (the tick less the distance), or {@value #INVALID} if not a delta or malformed.
     */
    long peekBaselineTick()
    {
        long baseline = INVALID;
        if (length > 1 && data[0] == DELTA)
        {
            peekVarInt(1);
            if (peekedEnd > 0)
            {
                baseline = peekBaseline(peeked);
            }
        }
        return baseline;
    }

    /**
     * Reads the distance that follows the tick just peeked.
     *
     * @param tick The tick peeked.
     * @return The baseline tick, or {@value #INVALID} if the distance is malformed, below {@code 1} or above the tick.
     */
    private long peekBaseline(long tick)
    {
        long baseline = INVALID;
        peekVarInt(peekedEnd);
        if (peekedEnd > 0 && peeked >= 1L && peeked <= tick)
        {
            baseline = tick - peeked;
        }
        return baseline;
    }

    /**
     * Reads an unsigned varint of at most 5 bytes whose value fits a positive {@code int}, into {@link #peeked} and
     * {@link #peekedEnd}.
     *
     * @param start The index of its first byte.
     */
    private void peekVarInt(int start)
    {
        long value = 0L;
        int index = start;
        boolean more = true;
        while (more && index < length && index - start < MAX_VARINT_BYTES)
        {
            final int group = data[index];
            value |= (long) (group & GROUP_MASK) << (GROUP_BITS * (index - start));
            more = (group & GROUP_MORE) != 0;
            index++;
        }
        peeked = value;
        if (more || value > Integer.MAX_VALUE)
        {
            peekedEnd = -1;
        }
        else
        {
            peekedEnd = index;
        }
    }

    /**
     * Grows the bytes to hold more.
     *
     * @param more The number of bytes to append.
     */
    private void ensure(int more)
    {
        if (length + more > data.length)
        {
            final byte[] grown = new byte[Math.max(length + more, data.length * 2)];
            System.arraycopy(data, 0, grown, 0, length);
            data = grown;
        }
    }
}
