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
import java.util.Arrays;

/**
 * Writes the values of a replay into an array that grows: big-endian numbers, variable-length counts and UTF-8 texts.
 */
final class ReplayWriter
{
    /** Bits of a byte. */
    private static final int BYTE_BITS = 8;
    /** Bits of a count held by a byte. */
    private static final int COUNT_BITS = 7;
    /** Flag of a byte followed by another one of the same count. */
    private static final int MORE = 0x80;
    /** Bytes of the array at the creation. */
    private static final int CAPACITY = 4096;

    /** The bytes. */
    private byte[] bytes = new byte[CAPACITY];
    /** The number of bytes written. */
    private int size;

    /**
     * Creates an empty writer.
     */
    ReplayWriter()
    {
        super();
    }

    /**
     * Returns the number of bytes written.
     *
     * @return The size.
     */
    int getSize()
    {
        return size;
    }

    /**
     * Forgets the bytes from an index.
     *
     * @param length The number of bytes to keep, at most the size.
     */
    void truncate(int length)
    {
        size = length;
    }

    /**
     * Writes a byte.
     *
     * @param value The value, its 8 lowest bits.
     */
    void writeByte(int value)
    {
        reserve(1);
        bytes[size] = (byte) value;
        size++;
    }

    /**
     * Writes 8 bytes.
     *
     * @param value The value.
     */
    void writeLong(long value)
    {
        for (int shift = Long.SIZE - BYTE_BITS; shift >= 0; shift -= BYTE_BITS)
        {
            writeByte((int) (value >>> shift));
        }
    }

    /**
     * Writes 4 bytes.
     *
     * @param value The value.
     */
    void writeInt(int value)
    {
        for (int shift = Integer.SIZE - BYTE_BITS; shift >= 0; shift -= BYTE_BITS)
        {
            writeByte(value >>> shift);
        }
    }

    /**
     * Writes a count, on 1 to 5 bytes.
     *
     * @param value The count, not negative.
     */
    void writeCount(int value)
    {
        int left = value;
        while (left >= MORE)
        {
            writeByte(left | MORE);
            left >>>= COUNT_BITS;
        }
        writeByte(left);
    }

    /**
     * Writes a text: the number of its UTF-8 bytes, then these bytes.
     *
     * @param text The text.
     */
    void writeText(String text)
    {
        final byte[] encoded = text.getBytes(StandardCharsets.UTF_8);
        writeCount(encoded.length);
        writeBytes(encoded, 0, encoded.length);
    }

    /**
     * Writes bytes.
     *
     * @param source The array.
     * @param offset The index of the first byte.
     * @param length The number of bytes.
     */
    void writeBytes(byte[] source, int offset, int length)
    {
        reserve(length);
        System.arraycopy(source, offset, bytes, size, length);
        size += length;
    }

    /**
     * Writes the bytes of another writer.
     *
     * @param other The other writer.
     */
    void writeAll(ReplayWriter other)
    {
        writeBytes(other.bytes, 0, other.size);
    }

    /**
     * Returns the bytes written.
     *
     * @return The bytes, in a new array of their number.
     */
    byte[] toArray()
    {
        return Arrays.copyOf(bytes, size);
    }

    /**
     * Makes room for bytes: the array doubles when it is full.
     *
     * @param count The number of bytes.
     */
    private void reserve(int count)
    {
        if (count > bytes.length - size)
        {
            bytes = Arrays.copyOf(bytes, Math.max(bytes.length * 2, size + count));
        }
    }
}
