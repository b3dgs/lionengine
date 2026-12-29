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

import java.util.Arrays;

/**
 * Quantized values of a granule: pairs of large values, quadruples of values of at most 1, then zeros.
 */
final class HuffmanDecoder
{
    /** Largest value of a table without its extra bits, and mask of a value. */
    private static final int LARGEST = 15;
    /** Bits of a value in a leaf. */
    private static final int VALUE_BITS = 4;
    /** Bits of the values in a leaf. */
    private static final int LEAF_BITS = 8;
    /** Mask of the size of a step in an entry that goes on. */
    private static final int STEP_MASK = 7;
    /** Shift of the offset in an entry that goes on. */
    private static final int OFFSET_SHIFT = 3;
    /** Values of a quadruple, and bits of its first step. */
    private static final int QUAD = 4;
    /** Bit of a quadruple of a leaf of the first step. */
    private static final int QUAD_LEAF = 8;
    /** Mask of the size of the second step of a quadruple. */
    private static final int QUAD_STEP_MASK = 3;
    /** Bit of the first value of a quadruple. */
    private static final int QUAD_FIRST = 128;

    /**
     * Decodes the values of a granule.
     *
     * @param bits The main data, at the first value.
     * @param end The position after the granule, in bits.
     * @param granule The side information.
     * @param values The values set, 576.
     * @return {@code false} if the values go past the granule.
     */
    static boolean decode(BitReader bits, int end, Granule granule, int[] values)
    {
        int index = 0;
        for (int region = 0; region < Granule.REGIONS; region++)
        {
            final int stop = Math.min(granule.getLargeValues(), granule.getRegionEnd(region));
            final int table = granule.getTable(region);
            while (index < stop && bits.getPosition() <= end)
            {
                decodePair(bits, table, values, index);
                index += 2;
            }
        }
        final boolean valid = bits.getPosition() <= end;
        while (index < values.length && bits.getPosition() < end)
        {
            decodeQuad(bits, granule.getQuadTable(), values, index);
            index += QUAD;
            if (bits.getPosition() > end)
            {
                index -= QUAD;
                bits.setPosition(end);
            }
        }
        Arrays.fill(values, Math.min(index, values.length), values.length, 0);
        bits.setPosition(end);
        return valid;
    }

    /**
     * Decodes a pair.
     *
     * @param bits The main data.
     * @param table The table number.
     * @param values The values.
     * @param index The index of the first value.
     */
    private static void decodePair(BitReader bits, int table, int[] values, int index)
    {
        final int start = HuffmanCodes.start(table);
        int step = HuffmanCodes.FIRST_BITS;
        int leaf = HuffmanCodes.pair(start + bits.peek(step));
        while (leaf < 0)
        {
            bits.skip(step);
            step = leaf & STEP_MASK;
            leaf = HuffmanCodes.pair(start + bits.peek(step) - (leaf >> OFFSET_SHIFT));
        }
        bits.skip(leaf >> LEAF_BITS);
        final int extra = HuffmanCodes.linbits(table);
        values[index] = readValue(bits, leaf & LARGEST, extra);
        values[index + 1] = readValue(bits, leaf >> VALUE_BITS & LARGEST, extra);
    }

    /**
     * Reads the extra bits and the sign of a value.
     *
     * @param bits The main data.
     * @param value The value of the table.
     * @param extra The extra bits of its largest value.
     * @return The value.
     */
    private static int readValue(BitReader bits, int value, int extra)
    {
        final int size = value == LARGEST ? value + bits.read(extra) : value;
        return size != 0 && bits.readFlag() ? -size : size;
    }

    /**
     * Decodes a quadruple.
     *
     * @param bits The main data.
     * @param table The table.
     * @param values The values.
     * @param index The index of the first value, a multiple of 2.
     */
    private static void decodeQuad(BitReader bits, int table, int[] values, int index)
    {
        int leaf = HuffmanCodes.quad(table, bits.peek(QUAD));
        if ((leaf & QUAD_LEAF) == 0)
        {
            final int step = leaf & QUAD_STEP_MASK;
            final int next = bits.peek(QUAD + step) & (1 << step) - 1;
            leaf = HuffmanCodes.quad(table, (leaf >> OFFSET_SHIFT) + next);
        }
        bits.skip(leaf & STEP_MASK);
        for (int i = 0; i < QUAD; i++)
        {
            final int value = (leaf & QUAD_FIRST >> i) == 0 ? 0 : readValue(bits, 1, 0);
            if (index + i < values.length)
            {
                values[index + i] = value;
            }
        }
    }

    /**
     * Private constructor.
     */
    private HuffmanDecoder()
    {
        throw new UnsupportedOperationException();
    }
}
