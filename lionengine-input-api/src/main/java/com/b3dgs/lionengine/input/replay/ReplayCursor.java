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
package com.b3dgs.lionengine.input.replay;

import java.nio.charset.StandardCharsets;

/**
 * Reads the values {@link ReplayWriter} wrote. Every read past the end, and every count out of its range, is an
 * {@link IllegalArgumentException}: a file cut or altered is refused.
 */
final class ReplayCursor
{
    /** Bits of a byte. */
    private static final int BYTE_BITS = 8;
    /** Mask of a byte. */
    private static final int BYTE_MASK = 0xFF;
    /** Bits of a count held by a byte. */
    private static final int COUNT_BITS = 7;
    /** Flag of a byte followed by another one of the same count. */
    private static final int MORE = 0x80;
    /** Shift of the last byte a count may have. */
    private static final int LAST_SHIFT = 28;

    /** The bytes. */
    private final byte[] bytes;
    /** The index after the last byte to read. */
    private final int end;
    /** The index of the next byte. */
    private int position;

    /**
     * Creates a cursor at the start of bytes.
     *
     * @param bytes The bytes, not copied.
     * @param end The number of bytes to read.
     */
    ReplayCursor(byte[] bytes, int end)
    {
        this.bytes = bytes;
        this.end = end;
    }

    /**
     * Tells whether every byte is read.
     *
     * @return {@code true} at the end.
     */
    boolean isAtEnd()
    {
        return position == end;
    }

    /**
     * Reads a byte.
     *
     * @return The value, in {@code [0, 255]}.
     * @throws IllegalArgumentException If at the end.
     */
    int readByte()
    {
        final int index = skip(1);
        return bytes[index] & BYTE_MASK;
    }

    /**
     * Reads 8 bytes.
     *
     * @return The value.
     * @throws IllegalArgumentException If there are fewer bytes left.
     */
    long readLong()
    {
        long value = 0L;
        for (int i = 0; i < Long.BYTES; i++)
        {
            value = value << BYTE_BITS | readByte();
        }
        return value;
    }

    /**
     * Reads 4 bytes.
     *
     * @return The value.
     * @throws IllegalArgumentException If there are fewer bytes left.
     */
    int readInt()
    {
        int value = 0;
        for (int i = 0; i < Integer.BYTES; i++)
        {
            value = value << BYTE_BITS | readByte();
        }
        return value;
    }

    /**
     * Reads a count.
     *
     * @param max The largest value.
     * @return The count, in {@code [0, max]}.
     * @throws IllegalArgumentException If cut, too long or above the largest value.
     */
    int readCount(int max)
    {
        long value = 0L;
        int shift = 0;
        int read = MORE;
        while ((read & MORE) != 0)
        {
            check(shift <= LAST_SHIFT);
            read = readByte();
            value |= (long) (read & ~MORE) << shift;
            shift += COUNT_BITS;
        }
        check(value <= max);
        return (int) value;
    }

    /**
     * Reads a text.
     *
     * @return The text.
     * @throws IllegalArgumentException If cut.
     */
    String readText()
    {
        final int length = readCount(end);
        return new String(bytes, skip(length), length, StandardCharsets.UTF_8);
    }

    /**
     * Reads bytes.
     *
     * @param length The number of bytes.
     * @return The bytes, in a new array.
     * @throws IllegalArgumentException If there are fewer bytes left.
     */
    byte[] readBytes(int length)
    {
        final byte[] read = new byte[length];
        System.arraycopy(bytes, skip(length), read, 0, length);
        return read;
    }

    /**
     * Reads every byte left.
     *
     * @return The bytes, in a new array.
     */
    byte[] readRest()
    {
        return readBytes(end - position);
    }

    /**
     * Refuses a value that no recorder writes.
     *
     * @param valid {@code true} if the value is valid.
     * @throws IllegalArgumentException If not valid.
     */
    void check(boolean valid)
    {
        if (!valid)
        {
            throw new IllegalArgumentException("Invalid replay at byte " + position);
        }
    }

    /**
     * Goes over bytes.
     *
     * @param length The number of bytes, not negative.
     * @return The index of the first one.
     * @throws IllegalArgumentException If there are fewer bytes left.
     */
    private int skip(int length)
    {
        check(length <= end - position);
        final int index = position;
        position += length;
        return index;
    }
}
