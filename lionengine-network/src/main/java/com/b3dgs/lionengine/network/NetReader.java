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

import java.nio.charset.StandardCharsets;

/**
 * Reads the wire values written by {@link NetWriter} from a byte array allocated once at creation (REQ-NET-015,
 * REQ-NET-003, ADR-0039 section 9, ADR-0100, ADR-0466).
 *
 * <p>
 * Content comes from the network, so it is checked as it is read and never trusted. A read past the end of the loaded
 * bytes, a varint longer than its type, with bits beyond its type or not in its shortest form, a boolean byte other
 * than {@code 0} or {@code 1}, a string longer than its maximum or not well-formed UTF-8, a count of bytes negative,
 * not left to read or larger than the room of their array marks the reader <em>failed</em> instead of throwing: from
 * then on every read returns {@code 0}, {@code false} or an empty string, and {@link #hasFailed()} tells the session to
 * drop the packet and count it. A message codec calls {@link #fail()} for a value out of its own range. The next
 * {@code load} clears the failure.
 * </p>
 *
 * <p>
 * Only an invalid argument of the local code throws ({@link IllegalArgumentException}). No read allocates, except
 * {@link #readString(int)}, which creates the string. Runtime thread; not thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class NetReader
{
    /** Shift of the last group of an {@code int} varint. */
    private static final int INT_LAST_SHIFT = 28;
    /** Largest last group of an {@code int} varint: the 4 bits left. */
    private static final int INT_LAST_GROUP = 0x0F;
    /** Shift of the last group of a {@code long} varint. */
    private static final int LONG_LAST_SHIFT = 63;
    /** Largest last group of a {@code long} varint: the bit left. */
    private static final int LONG_LAST_GROUP = 0x01;
    /** First lead byte of a UTF-8 sequence of two bytes; {@code 0xC0} and {@code 0xC1} only start overlong forms. */
    private static final int UTF8_TWO_MIN = 0xC2;
    /** First byte after the lead bytes of UTF-8: {@code 0xF5} and above would exceed {@code U+10FFFF}. */
    private static final int UTF8_LEAD_END = 0xF5;
    /** Smallest continuation byte. */
    private static final int CONTINUATION_MIN = 0x80;
    /** Largest continuation byte. */
    private static final int CONTINUATION_MAX = 0xBF;
    /** Lead byte of the three-byte sequences whose second byte starts at {@code 0xA0} (no overlong form). */
    private static final int LEAD_E0 = 0xE0;
    /** Smallest second byte after {@link #LEAD_E0}. */
    private static final int SECOND_E0_MIN = 0xA0;
    /** Lead byte of the three-byte sequences whose second byte ends at {@code 0x9F} (no surrogate code point). */
    private static final int LEAD_ED = 0xED;
    /** Largest second byte after {@link #LEAD_ED}. */
    private static final int SECOND_ED_MAX = 0x9F;
    /** Lead byte of the four-byte sequences whose second byte starts at {@code 0x90} (no overlong form). */
    private static final int LEAD_F0 = 0xF0;
    /** Smallest second byte after {@link #LEAD_F0}. */
    private static final int SECOND_F0_MIN = 0x90;
    /** Lead byte of the four-byte sequences whose second byte ends at {@code 0x8F} (at most {@code U+10FFFF}). */
    private static final int LEAD_F4 = 0xF4;
    /** Largest second byte after {@link #LEAD_F4}. */
    private static final int SECOND_F4_MAX = 0x8F;
    /** String returned after a failure. */
    private static final String EMPTY = "";
    /** Error message of an invalid capacity. */
    private static final String ERROR_CAPACITY = "Invalid capacity: ";
    /** Error message of an invalid range. */
    private static final String ERROR_RANGE = "Invalid range: ";
    /** Error message of a missing writer. */
    private static final String ERROR_WRITER = "Missing writer";
    /** Error message of an invalid maximum length. */
    private static final String ERROR_MAX_LENGTH = "Invalid maximum length: ";

    /**
     * Returns the bytes of a UTF-8 sequence from its lead byte.
     *
     * @param lead The lead byte, in {@code [0, 255]}.
     * @return The bytes, from {@code 1} to {@code 4}, or {@code 0} if the byte cannot start a sequence.
     */
    private static int sequenceBytes(int lead)
    {
        final int bytes;
        if (lead < NetWriter.UTF8_TWO_BYTES)
        {
            bytes = 1;
        }
        else if (lead < UTF8_TWO_MIN)
        {
            bytes = 0;
        }
        else if (lead < NetWriter.UTF8_LEAD_THREE)
        {
            bytes = 2;
        }
        else if (lead < NetWriter.UTF8_LEAD_FOUR)
        {
            bytes = NetWriter.UTF8_THREE;
        }
        else
        {
            bytes = lead < UTF8_LEAD_END ? NetWriter.UTF8_FOUR : 0;
        }
        return bytes;
    }

    /**
     * Returns the smallest second byte after a lead byte.
     *
     * @param lead The lead byte.
     * @return The smallest second byte.
     */
    private static int secondMin(int lead)
    {
        int min = CONTINUATION_MIN;
        if (lead == LEAD_E0)
        {
            min = SECOND_E0_MIN;
        }
        else if (lead == LEAD_F0)
        {
            min = SECOND_F0_MIN;
        }
        return min;
    }

    /**
     * Returns the largest second byte after a lead byte.
     *
     * @param lead The lead byte.
     * @return The largest second byte.
     */
    private static int secondMax(int lead)
    {
        int max = CONTINUATION_MAX;
        if (lead == LEAD_ED)
        {
            max = SECOND_ED_MAX;
        }
        else if (lead == LEAD_F4)
        {
            max = SECOND_F4_MAX;
        }
        return max;
    }

    /**
     * Tells whether a varint byte is refused: missing, beyond the bits of the type, or a last group of {@code 0} after
     * another group (a longer form than needed).
     *
     * @param value The byte, or {@code -1} if missing.
     * @param shift The shift of its group.
     * @param lastShift The shift of the last group of the type.
     * @param lastGroup The largest last group of the type.
     * @return {@code true} if refused.
     */
    private static boolean isRefused(int value, int shift, int lastShift, int lastGroup)
    {
        final boolean beyond = shift == lastShift && value > lastGroup;
        final boolean longer = value == 0 && shift > 0;
        return value < 0 || beyond || longer;
    }

    /** The bytes, allocated once. */
    private final byte[] buffer;
    /** Bytes loaded. */
    private int size;
    /** Index of the next byte to read. */
    private int position;
    /** {@code true} once a read failed, until the next load. */
    private boolean failed;

    /**
     * Creates a reader, allocating its array; nothing is loaded.
     *
     * @param capacity The capacity, in bytes, at least {@code 1}.
     * @throws IllegalArgumentException If the capacity is less than {@code 1}.
     */
    public NetReader(int capacity)
    {
        if (capacity < 1)
        {
            throw new IllegalArgumentException(ERROR_CAPACITY + capacity);
        }
        buffer = new byte[capacity];
    }

    /**
     * Loads bytes by copy, to be read from the first; clears the failure.
     *
     * @param data The bytes (never {@code null}), not kept.
     * @param offset The index of the first byte in {@code data}.
     * @param length The number of bytes, at most the capacity.
     * @throws IllegalArgumentException If {@code data} is {@code null}, the range is outside {@code data}, or the
     *             length exceeds the capacity.
     */
    public void load(byte[] data, int offset, int length)
    {
        if (data == null || offset < 0 || length < 0)
        {
            throw new IllegalArgumentException(ERROR_RANGE + offset + '+' + length);
        }
        if (offset > data.length - length || length > buffer.length)
        {
            throw new IllegalArgumentException(ERROR_RANGE + offset + '+' + length);
        }
        System.arraycopy(data, offset, buffer, 0, length);
        start(length);
    }

    /**
     * Loads by copy the bytes written by a writer, to be read from the first; clears the failure.
     *
     * @param writer The writer (never {@code null}), unchanged.
     * @throws IllegalArgumentException If {@code writer} is {@code null} or its size exceeds the capacity.
     */
    public void load(NetWriter writer)
    {
        if (writer == null)
        {
            throw new IllegalArgumentException(ERROR_WRITER);
        }
        load(writer.getBuffer(), 0, writer.getSize());
    }

    /**
     * Returns the capacity.
     *
     * @return The capacity, in bytes.
     */
    public int getCapacity()
    {
        return buffer.length;
    }

    /**
     * Returns the bytes loaded.
     *
     * @return The bytes loaded, {@code 0} before the first load.
     */
    public int getSize()
    {
        return size;
    }

    /**
     * Returns the index of the next byte to read.
     *
     * @return The position, in bytes from the first loaded byte.
     */
    public int getPosition()
    {
        return position;
    }

    /**
     * Returns the bytes left to read.
     *
     * @return The remaining bytes.
     */
    public int getRemaining()
    {
        return size - position;
    }

    /**
     * Tells whether a read failed since the last load: the content is malformed and must be dropped.
     *
     * @return {@code true} if failed.
     */
    public boolean hasFailed()
    {
        return failed;
    }

    /**
     * Marks the content malformed, for a value out of the range its codec accepts. Later reads return {@code 0},
     * {@code false} or an empty string until the next load.
     */
    public void fail()
    {
        failed = true;
    }

    /**
     * Reads a byte.
     *
     * @return The value, or {@code 0} if failed.
     */
    public byte readByte()
    {
        byte value = 0;
        if (take(1))
        {
            value = buffer[position];
            position++;
        }
        return value;
    }

    /**
     * Reads a boolean: a byte {@code 1} for {@code true}, {@code 0} for {@code false}; any other byte fails.
     *
     * @return The value, or {@code false} if failed.
     */
    public boolean readBoolean()
    {
        final byte value = readByte();
        if (value != 0 && value != 1)
        {
            failed = true;
        }
        return value == 1 && !failed;
    }

    /**
     * Reads an {@code int} of 4 bytes.
     *
     * @return The value, or {@code 0} if failed.
     */
    public int readInt()
    {
        int value = 0;
        if (take(NetWriter.INT_BYTES))
        {
            for (int i = 0; i < NetWriter.INT_BYTES; i++)
            {
                value = (value << NetWriter.BYTE_BITS) | next();
            }
        }
        return value;
    }

    /**
     * Reads a {@code long} of 8 bytes.
     *
     * @return The value, or {@code 0} if failed.
     */
    public long readLong()
    {
        long value = 0L;
        if (take(NetWriter.LONG_BYTES))
        {
            for (int i = 0; i < NetWriter.LONG_BYTES; i++)
            {
                value = (value << NetWriter.BYTE_BITS) | next();
            }
        }
        return value;
    }

    /**
     * Reads an unsigned varint of at most 5 bytes into an {@code int}.
     *
     * @return The value (negative when its high bit is set), or {@code 0} if failed.
     */
    public int readVarInt()
    {
        return (int) readVarBits(INT_LAST_SHIFT, INT_LAST_GROUP);
    }

    /**
     * Reads a zigzag varint of at most 5 bytes into an {@code int}.
     *
     * @return The value, or {@code 0} if failed.
     */
    public int readSignedVarInt()
    {
        final int value = readVarInt();
        return (value >>> 1) ^ -(value & 1);
    }

    /**
     * Reads an unsigned varint of at most 10 bytes into a {@code long}.
     *
     * @return The value (negative when its high bit is set), or {@code 0} if failed.
     */
    public long readVarLong()
    {
        return readVarBits(LONG_LAST_SHIFT, LONG_LAST_GROUP);
    }

    /**
     * Reads a zigzag varint of at most 10 bytes into a {@code long}.
     *
     * @return The value, or {@code 0} if failed.
     */
    public long readSignedVarLong()
    {
        final long value = readVarLong();
        return (value >>> 1) ^ -(value & 1L);
    }

    /**
     * Reads a {@code float} from its exact IEEE 754 bits.
     *
     * @return The value, or {@code 0} if failed.
     */
    public float readFloat()
    {
        return Float.intBitsToFloat(readInt());
    }

    /**
     * Reads a {@code double} from its exact IEEE 754 bits.
     *
     * @return The value, or {@code 0} if failed.
     */
    public double readDouble()
    {
        return Double.longBitsToDouble(readLong());
    }

    /**
     * Reads a string: its UTF-8 byte count as an unsigned varint, then its UTF-8 bytes. Fails if the bytes are not
     * well-formed UTF-8 (an overlong form, a surrogate code point, a code point above {@code U+10FFFF}, a cut
     * sequence) or if the string is longer than {@code maxLength}; the byte count is checked before the bytes are
     * decoded.
     *
     * @param maxLength The maximum length, in UTF-16 code units ({@link String#length()}), not negative.
     * @return The string, or an empty string if failed.
     * @throws IllegalArgumentException If {@code maxLength} is negative.
     */
    public String readString(int maxLength)
    {
        if (maxLength < 0)
        {
            throw new IllegalArgumentException(ERROR_MAX_LENGTH + maxLength);
        }
        String value = EMPTY;
        final int bytes = readVarInt();
        if (failed || bytes < 0 || bytes > size - position || bytes > (long) maxLength * NetWriter.UTF8_THREE)
        {
            failed = true;
        }
        else
        {
            value = decode(bytes, maxLength);
        }
        return value;
    }

    /**
     * Reads an unsigned 16-bit value of 2 bytes: a sequence number or an acknowledgement.
     *
     * @return The value in {@code [0, 65535]}, or {@code 0} if failed.
     */
    int readUnsignedShort()
    {
        int value = 0;
        if (take(2))
        {
            value = ((buffer[position] & NetWriter.BYTE_MASK) << NetWriter.BYTE_BITS)
                    | (buffer[position + 1] & NetWriter.BYTE_MASK);
            position += 2;
        }
        return value;
    }

    /**
     * Reads bytes written by {@link NetWriter#writeBytes(byte[], int, int)} into an array. Their number may come from
     * the network: one that is negative, over the bytes left or over the room of the array fails the reader, and the
     * array is unchanged.
     *
     * @param target The array (never {@code null}).
     * @param offset The index in {@code target} of the first byte, in {@code [0, target.length]}.
     * @param length The number of bytes.
     * @throws IllegalArgumentException If {@code target} is {@code null} or the offset is out of it.
     */
    public void readBytes(byte[] target, int offset, int length)
    {
        if (target == null || offset < 0 || offset > target.length)
        {
            throw new IllegalArgumentException(ERROR_RANGE + offset);
        }
        if (length > target.length - offset)
        {
            failed = true;
        }
        else if (take(length))
        {
            System.arraycopy(buffer, position, target, offset, length);
            position += length;
        }
    }

    /**
     * Skips bytes. Their number may come from the network: one that is negative or over the bytes left fails the
     * reader.
     *
     * @param bytes The number of bytes.
     */
    public void skip(int bytes)
    {
        if (take(bytes))
        {
            position += bytes;
        }
    }

    /**
     * Reads again from a position of the loaded bytes, the reader not failed: the next listener of a game message.
     *
     * @param index The position, in [0, {@link #getSize()}].
     */
    void rewind(int index)
    {
        position = index;
    }

    /**
     * Returns the array, shared and not copied, for the packet checksum of the module.
     *
     * @return The array, valid from {@code 0} to the size.
     */
    byte[] getBuffer()
    {
        return buffer;
    }

    /**
     * Starts reading loaded bytes.
     *
     * @param length The bytes loaded.
     */
    private void start(int length)
    {
        size = length;
        position = 0;
        failed = false;
    }

    /**
     * Takes bytes if they are left, otherwise fails.
     *
     * @param bytes The bytes to take; a negative count fails.
     * @return {@code true} if they can be read, {@code false} if failed.
     */
    private boolean take(int bytes)
    {
        if (bytes < 0 || bytes > size - position)
        {
            failed = true;
        }
        return !failed;
    }

    /**
     * Reads the next byte, which is loaded.
     *
     * @return The byte, unsigned, in {@code [0, 255]}.
     */
    private int next()
    {
        final int value = buffer[position] & NetWriter.BYTE_MASK;
        position++;
        return value;
    }

    /**
     * Reads an unsigned varint.
     *
     * @param lastShift The shift of the last group of the type.
     * @param lastGroup The largest last group of the type.
     * @return The value, or {@code 0} if failed.
     */
    private long readVarBits(int lastShift, int lastGroup)
    {
        long value = 0L;
        int shift = 0;
        boolean more = !failed;
        while (more)
        {
            final int read = position < size ? next() : -1;
            if (isRefused(read, shift, lastShift, lastGroup))
            {
                failed = true;
                more = false;
            }
            else
            {
                value |= (long) (read & NetWriter.GROUP_MASK) << shift;
                more = (read & NetWriter.GROUP_MORE) != 0;
                shift += NetWriter.GROUP_BITS;
            }
        }
        return failed ? 0L : value;
    }

    /**
     * Decodes the UTF-8 bytes of a string at the position, which are left to read.
     *
     * @param bytes The UTF-8 byte count.
     * @param maxLength The maximum length, in UTF-16 code units.
     * @return The string, or an empty string if failed.
     */
    private String decode(int bytes, int maxLength)
    {
        String value = EMPTY;
        final int length = utf16Length(position, bytes);
        if (length < 0 || length > maxLength)
        {
            failed = true;
        }
        else if (bytes > 0)
        {
            value = new String(buffer, position, bytes, StandardCharsets.UTF_8);
            position += bytes;
        }
        return value;
    }

    /**
     * Returns the UTF-16 length of well-formed UTF-8 bytes.
     *
     * @param start The index of the first byte.
     * @param bytes The byte count, all loaded.
     * @return The length in UTF-16 code units, or {@code -1} if the bytes are not well-formed UTF-8.
     */
    private int utf16Length(int start, int bytes)
    {
        final int end = start + bytes;
        int index = start;
        int length = 0;
        while (index < end && length >= 0)
        {
            final int lead = buffer[index] & NetWriter.BYTE_MASK;
            final int count = sequenceBytes(lead);
            if (count == 0 || count > end - index || !hasContinuations(index, lead, count))
            {
                length = -1;
            }
            else
            {
                length += count == NetWriter.UTF8_FOUR ? 2 : 1;
                index += count;
            }
        }
        return length;
    }

    /**
     * Tells whether the bytes after a lead byte are valid continuation bytes for it.
     *
     * @param index The index of the lead byte.
     * @param lead The lead byte.
     * @param count The bytes of the sequence, all loaded.
     * @return {@code true} if valid.
     */
    private boolean hasContinuations(int index, int lead, int count)
    {
        boolean valid = true;
        for (int i = 1; i < count; i++)
        {
            final int value = buffer[index + i] & NetWriter.BYTE_MASK;
            final int min = i == 1 ? secondMin(lead) : CONTINUATION_MIN;
            final int max = i == 1 ? secondMax(lead) : CONTINUATION_MAX;
            valid &= value >= min && value <= max;
        }
        return valid;
    }
}
