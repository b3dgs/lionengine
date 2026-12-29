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
package com.b3dgs.lionengine.audio.codec.mp3;

/**
 * Bits of a frame, read from the highest bit of each byte. It checks no end: the arrays it reads have {@link #SLACK}
 * bytes more than their data, and its users compare {@link #getPosition()} with the end of what they read.
 */
final class BitReader
{
    /** Bytes that must follow the data of an array: more than what is read between two checks of the position. */
    static final int SLACK = 64;

    /** Bits of a byte. */
    private static final int BYTE = 8;
    /** Shift of a bit position to its byte. */
    private static final int BYTE_SHIFT = 3;
    /** Mask of the bit in its byte. */
    private static final int BIT_MASK = 7;
    /** Mask of an unsigned byte. */
    private static final int UNSIGNED = 0xFF;
    /** Bytes of the window read at once. */
    private static final int WINDOW = 4;

    /** The data. */
    private byte[] data;
    /** The position, in bits from the start of the data. */
    private int position;

    /**
     * Creates a reader without data.
     */
    BitReader()
    {
        super();
    }

    /**
     * Sets the data.
     *
     * @param data The data, read and not copied.
     * @param position The position of the first bit read, in bits.
     */
    void reset(byte[] data, int position)
    {
        this.data = data;
        this.position = position;
    }

    /**
     * Returns the position.
     *
     * @return The position of the next bit, in bits from the start of the data.
     */
    int getPosition()
    {
        return position;
    }

    /**
     * Changes the position.
     *
     * @param position The position of the next bit read, in bits from the start of the data.
     */
    void setPosition(int position)
    {
        this.position = position;
    }

    /**
     * Returns the next bits without going past them.
     *
     * @param count The number of bits, from 1 to 25.
     * @return The bits, as an unsigned number.
     */
    int peek(int count)
    {
        final int first = position >> BYTE_SHIFT;
        int window = 0;
        for (int i = 0; i < WINDOW; i++)
        {
            window = window << BYTE | data[first + i] & UNSIGNED;
        }
        return window << (position & BIT_MASK) >>> Integer.SIZE - count;
    }

    /**
     * Goes past bits.
     *
     * @param count The number of bits.
     */
    void skip(int count)
    {
        position += count;
    }

    /**
     * Reads the next bits.
     *
     * @param count The number of bits, from 0 to 25.
     * @return The bits, as an unsigned number, {@code 0} for none.
     */
    int read(int count)
    {
        final int bits = count == 0 ? 0 : peek(count);
        position += count;
        return bits;
    }

    /**
     * Reads one bit.
     *
     * @return {@code true} if it is set.
     */
    boolean readFlag()
    {
        return read(1) != 0;
    }
}
