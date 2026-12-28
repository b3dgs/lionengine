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
package com.b3dgs.lionengine.render.hqx;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.render.Hqx;

/**
 * Test {@link HqxTable}, the rules ported from hqx (REQ-FILTER-001, REQ-FILTER-004, ADR-0168, ADR-0169, ADR-0567).
 */
final class HqxTableTest
{
    /** Opaque alpha. */
    private static final int OPAQUE = 0xFF000000;
    /** Number of neighbours of a pixel, itself included. */
    private static final int NEIGHBOURS = 9;
    /** Width of the frame of the hqx tests. */
    private static final int HQ_WIDTH = 4;
    /** Height of the frame of the hqx tests. */
    private static final int HQ_HEIGHT = 3;
    /** Frame of the hqx tests: white, black and a red diagonal, without alpha as in the logical frame. */
    private static final int[] HQ_FRAME =
    {
        0x000000, 0xFFFFFF, 0xFFFFFF, 0xC04020,
        0xFFFFFF, 0xFFFFFF, 0xC04020, 0x000000,
        0xFFFFFF, 0xC04020, 0x000000, 0x000000
    };
    /** Image of {@link #HQ_FRAME} by {@code hq2x_32} of hqx (the reference C code). */
    private static final int[] HQ2X =
    {
        0x000000, 0x000000, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xEFCFC7, 0xC04020, 0xC04020,
        0x000000, 0x1F1F1F, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xCF6F57, 0xC04020, 0xC04020,
        0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xDF9F8F, 0xC04020, 0x903018, 0x301008,
        0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xDF9F8F, 0xC04020, 0x602010, 0x000000, 0x000000,
        0xFFFFFF, 0xFFFFFF, 0xEFCFC7, 0xC04020, 0x903018, 0x000000, 0x000000, 0x000000,
        0xFFFFFF, 0xFFFFFF, 0xCF6F57, 0xC04020, 0x301008, 0x000000, 0x000000, 0x000000
    };
    /** Image of {@link #HQ_FRAME} by {@code hq3x_32} of hqx (the reference C code). */
    private static final int[] HQ3X =
    {
        0x000000, 0x000000, 0x000000, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF,
        0xFFFFFF, 0xFFFFFF, 0xEFCFC7, 0xC04020, 0xC04020, 0xC04020,
        0x000000, 0x000000, 0x000000, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF,
        0xFFFFFF, 0xFFFFFF, 0xCF6F57, 0xC04020, 0xC04020, 0xC04020,
        0x000000, 0x000000, 0x7F7F7F, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF,
        0xFFFFFF, 0xEFCFC7, 0xC04020, 0xC04020, 0xC04020, 0xC04020,
        0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF,
        0xF7E7E3, 0xC7573B, 0xC04020, 0xC04020, 0x903018, 0x301008,
        0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xF7E7E3,
        0xC7573B, 0xC04020, 0xA8381C, 0x301008, 0x000000, 0x000000,
        0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xF7E7E3, 0xC7573B,
        0xC04020, 0xA8381C, 0x180804, 0x000000, 0x000000, 0x000000,
        0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xCF6F57, 0xC04020,
        0xC04020, 0x301008, 0x000000, 0x000000, 0x000000, 0x000000,
        0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xEFCFC7, 0xC04020, 0xC04020,
        0x903018, 0x000000, 0x000000, 0x000000, 0x000000, 0x000000,
        0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xCF6F57, 0xC04020, 0xC04020,
        0x301008, 0x000000, 0x000000, 0x000000, 0x000000, 0x000000
    };

    /**
     * Reads the reference of a scale: the lines of {@code hq<scale>x-reference.txt}, without the comments.
     *
     * @param scale The scale.
     * @return The lines, split into their columns.
     * @throws IOException If the resource cannot be read.
     */
    private static List<String[]> reference(int scale) throws IOException
    {
        final List<String[]> lines = new ArrayList<>();
        try (InputStream input = HqxTableTest.class.getResourceAsStream("hq" + scale + "x-reference.txt"))
        {
            assertNotNull(input);
            final BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8));
            for (String line = reader.readLine(); line != null; line = reader.readLine())
            {
                if (!line.startsWith("#"))
                {
                    lines.add(line.split(" "));
                }
            }
        }
        return lines;
    }

    /**
     * Parses an opaque color.
     *
     * @param rgb The color, six hexadecimal digits.
     * @return The color with an opaque alpha.
     */
    private static int color(String rgb)
    {
        return OPAQUE | Integer.parseInt(rgb, 16);
    }

    /**
     * On each line of the reference, a 3 by 3 source scaled by {@link Hqx} with these rules gives, for its center
     * pixel, the block the reference C code gives; the lines cover every pattern and, for each, every
     * state of the edges its case tests. Each target pixel of a line differs from what any other rule of that pixel
     * gives, so a changed rule fails here.
     *
     * @param scale The scale.
     * @throws IOException If the reference cannot be read.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        2, 3
    })
    void testReference(int scale) throws IOException
    {
        final Hqx hqx = new Hqx(scale, new HqxTable());
        final int[] source = new int[NEIGHBOURS];
        final int side = 3 * scale;
        final int[] target = new int[side * side];
        final int[] block = new int[scale * scale];
        final BitSet patterns = new BitSet(Hqx.PATTERNS);
        final List<String[]> lines = reference(scale);
        assertEquals(600, lines.size());
        for (final String[] line : lines)
        {
            patterns.set(Integer.parseInt(line[0]));
            for (int i = 0; i < NEIGHBOURS; i++)
            {
                source[i] = color(line[2 + i]);
            }
            hqx.apply(source, 3, 3, target, side, side);
            final int[] expected = new int[block.length];
            for (int i = 0; i < block.length; i++)
            {
                expected[i] = color(line[2 + NEIGHBOURS + i]);
                block[i] = target[(scale + i / scale) * side + scale + i % scale];
            }
            assertArrayEquals(expected, block, () -> String.join(" ", line));
        }
        assertEquals(Hqx.PATTERNS, patterns.cardinality());
    }

    /**
     * Every rule has three slots of a neighbour from 0 to 8 and a weight, the weights summing to 16; the first rule of
     * {@code HQ2X} is {@code PIXEL00_20} of {@code src/hq2x.c}, {@code Interp2(w5, w4, w2)}, and the last of
     * {@code HQ3X} {@code PIXEL22_C}, a copy of {@code w5}.
     *
     * @param scale The scale.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        2, 3
    })
    void testRules(int scale)
    {
        final HqxTable table = new HqxTable();
        for (int pattern = 0; pattern < Hqx.PATTERNS; pattern++)
        {
            for (int edges = 0; edges < Hqx.EDGE_STATES; edges++)
            {
                for (int pixel = 0; pixel < scale * scale; pixel++)
                {
                    final int rule = table.getRule(scale, pattern, edges, pixel);
                    int sum = 0;
                    for (int slot = 0; slot < 3; slot++)
                    {
                        final int value = rule >> slot * 8 & 0xFF;
                        assertTrue(value / Hqx.SLOT_BASE < NEIGHBOURS);
                        sum += value % Hqx.SLOT_BASE;
                    }
                    assertEquals(0, rule >>> 24);
                    assertEquals(16, sum);
                }
            }
        }
        if (scale == 2)
        {
            assertEquals(4 * 17 + 8 | (3 * 17 + 4) << 8 | (17 + 4) << 16, table.getRule(scale, 0, 0, 0));
        }
        else
        {
            assertEquals(4 * 17 + 16 | 4 * 17 << 8 | 4 * 17 << 16, table.getRule(scale, 255, 15, 8));
        }
    }

    /**
     * A whole frame, borders included, gives the images of {@code hq2x_32} and {@code hq3x_32}, pixel for pixel.
     */
    @Test
    void testFrame()
    {
        final HqxTable table = new HqxTable();
        final int[] twice = new int[HQ2X.length];
        new Hqx(2, table).apply(HQ_FRAME, HQ_WIDTH, HQ_HEIGHT, twice, 2 * HQ_WIDTH, 2 * HQ_HEIGHT);
        assertArrayEquals(HQ2X, twice);
        final int[] thrice = new int[HQ3X.length];
        new Hqx(3, table).apply(HQ_FRAME, HQ_WIDTH, HQ_HEIGHT, thrice, 3 * HQ_WIDTH, 3 * HQ_HEIGHT);
        assertArrayEquals(HQ3X, thrice);
    }

    /**
     * A scale, a pattern, an edge state or a pixel out of its range is refused.
     */
    @Test
    void testArguments()
    {
        final HqxTable table = new HqxTable();
        assertThrows(IllegalArgumentException.class, () -> table.getRule(1, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> table.getRule(4, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> table.getRule(2, -1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> table.getRule(2, Hqx.PATTERNS, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> table.getRule(2, 0, -1, 0));
        assertThrows(IllegalArgumentException.class, () -> table.getRule(2, 0, Hqx.EDGE_STATES, 0));
        assertThrows(IllegalArgumentException.class, () -> table.getRule(2, 0, 0, -1));
        assertThrows(IllegalArgumentException.class, () -> table.getRule(2, 0, 0, 4));
    }
}
