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
package com.b3dgs.lionengine.render;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Test {@link Hqx} and its rules ported from hqx (REQ-FILTER-001, REQ-FILTER-004, ADR-0168, ADR-0169).
 */
final class HqxTest
{
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Opaque alpha. */
    private static final int OPAQUE = 0xFF000000;
    /** Number of neighbours of a pixel, itself included. */
    private static final int NEIGHBOURS = 9;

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
        try (InputStream input = HqxTest.class.getResourceAsStream("hq" + scale + "x-reference.txt"))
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
     * Returns the neighbours of a pixel: a center and eight other colors, each given by its YUV offset.
     *
     * @param distant The index of the neighbour made distant from the center, {@code -1} for none.
     * @return The nine colors.
     */
    private static int[] neighbours(int distant)
    {
        final int[] colors = new int[NEIGHBOURS];
        for (int i = 0; i < NEIGHBOURS; i++)
        {
            colors[i] = i == distant ? 0xFFFFFFFF : 0xFF808080 + i;
        }
        return colors;
    }

    /**
     * Colors are turned into YUV as the reference does, each component truncated toward zero: the gray
     * {@code 0x808080} has a {@code Y} of {@code 127}, not {@code 128}.
     */
    @Test
    void testYuv()
    {
        assertEquals(0x008080, Hqx.toYuv(0xFF000000));
        assertEquals(0xFF8080, Hqx.toYuv(0xFFFFFFFF));
        assertEquals(0x4C55FF, Hqx.toYuv(0xFFFF0000));
        assertEquals(0x952C16, Hqx.toYuv(0xFF00FF00));
        assertEquals(0x1DFF6C, Hqx.toYuv(0xFF0000FF));
        assertEquals(0x7F8080, Hqx.toYuv(0xFF808080));
        assertEquals(0x2D966D, Hqx.toYuv(0x00123456));
    }

    /**
     * Two colors are distant above the thresholds of the reference: 48 for {@code Y}, 7 for {@code U}, 6 for
     * {@code V}, in both directions.
     */
    @Test
    void testThreshold()
    {
        final int base = 0x608080;
        assertFalse(Hqx.isDistant(base, base + (Hqx.THRESHOLD_Y << 16)));
        assertTrue(Hqx.isDistant(base, base + (Hqx.THRESHOLD_Y + 1 << 16)));
        assertFalse(Hqx.isDistant(base + (Hqx.THRESHOLD_Y << 16), base));
        assertTrue(Hqx.isDistant(base, base - (Hqx.THRESHOLD_Y + 1 << 16)));
        assertFalse(Hqx.isDistant(base, base + (Hqx.THRESHOLD_U << 8)));
        assertTrue(Hqx.isDistant(base, base + (Hqx.THRESHOLD_U + 1 << 8)));
        assertTrue(Hqx.isDistant(base, base - (Hqx.THRESHOLD_U + 1 << 8)));
        assertFalse(Hqx.isDistant(base, base + Hqx.THRESHOLD_V));
        assertTrue(Hqx.isDistant(base, base + Hqx.THRESHOLD_V + 1));
        assertTrue(Hqx.isDistant(base, base - Hqx.THRESHOLD_V - 1));
        assertEquals(48, Hqx.THRESHOLD_Y);
        assertEquals(7, Hqx.THRESHOLD_U);
        assertEquals(6, Hqx.THRESHOLD_V);
    }

    /**
     * The pattern has one bit per neighbour other than the center, from the top-left, set when it is distant; a close
     * or equal neighbour sets nothing.
     */
    @Test
    void testPattern()
    {
        final Hqx hqx = new Hqx(2);
        hqx.setNeighbours(neighbours(-1));
        assertEquals(0, hqx.getPattern());
        int bit = 1;
        for (int i = 0; i < NEIGHBOURS; i++)
        {
            if (i != Hqx.CENTER)
            {
                hqx.setNeighbours(neighbours(i));
                assertEquals(bit, hqx.getPattern(), "Neighbour " + i);
                bit <<= 1;
            }
        }
    }

    /**
     * The edge state has one bit per pair of side neighbours that are distant: {@code w2 w6}, {@code w6 w8},
     * {@code w8 w4}, {@code w4 w2}.
     */
    @Test
    void testEdges()
    {
        final Hqx hqx = new Hqx(Hqx.MAX_SCALE);
        hqx.setNeighbours(neighbours(-1));
        assertEquals(0, hqx.getEdges());
        hqx.setNeighbours(neighbours(1));
        assertEquals(0b1001, hqx.getEdges());
        hqx.setNeighbours(neighbours(5));
        assertEquals(0b0011, hqx.getEdges());
        hqx.setNeighbours(neighbours(7));
        assertEquals(0b0110, hqx.getEdges());
        hqx.setNeighbours(neighbours(3));
        assertEquals(0b1100, hqx.getEdges());
        hqx.setNeighbours(neighbours(0));
        assertEquals(0, hqx.getEdges());
    }

    /**
     * On each line of the reference, a 3 by 3 source scaled by {@link Hqx} gives, for its center pixel, the pattern,
     * the edge state and the block the reference C code gives; the lines cover every pattern and, for each, every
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
        final Hqx hqx = new Hqx(scale);
        final int[] source = new int[NEIGHBOURS];
        final int side = 3 * scale;
        final int[] target = new int[side * side];
        final int[] block = new int[scale * scale];
        final BitSet patterns = new BitSet(Hqx.PATTERNS);
        final List<String[]> lines = reference(scale);
        assertEquals(600, lines.size());
        for (final String[] line : lines)
        {
            final int pattern = Integer.parseInt(line[0]);
            patterns.set(pattern);
            for (int i = 0; i < NEIGHBOURS; i++)
            {
                source[i] = color(line[2 + i]);
            }
            hqx.setNeighbours(source);
            assertEquals(pattern, hqx.getPattern());
            assertEquals(Integer.parseInt(line[1]), hqx.getEdges());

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
        final Hqx hqx = new Hqx(scale);
        assertEquals(scale, hqx.getScale());
        for (int pattern = 0; pattern < Hqx.PATTERNS; pattern++)
        {
            for (int edges = 0; edges < Hqx.EDGE_STATES; edges++)
            {
                for (int pixel = 0; pixel < scale * scale; pixel++)
                {
                    final int rule = hqx.getRule(pattern, edges, pixel);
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
            assertEquals(4 * 17 + 8 | (3 * 17 + 4) << 8 | (17 + 4) << 16, hqx.getRule(0, 0, 0));
        }
        else
        {
            assertEquals(4 * 17 + 16 | 4 * 17 << 8 | 4 * 17 << 16, hqx.getRule(255, 15, 8));
        }
    }

    /**
     * A uniform source and a single pixel are only enlarged; the alpha is blended as the colors.
     */
    @Test
    void testUniform()
    {
        final Hqx hqx = new Hqx(Hqx.MAX_SCALE);
        final int[] target = new int[9 * 4];
        hqx.apply(new int[]
        {
            0x80123456, 0x80123456, 0x80123456, 0x80123456
        }, 2, 2, target, 6, 6);
        for (final int pixel : target)
        {
            assertEquals(0x80123456, pixel);
        }
        final int[] single = new int[4];
        new Hqx(2).apply(new int[]
        {
            0x00ABCDEF
        }, 1, 1, single, 2, 2);
        assertArrayEquals(new int[]
        {
            0x00ABCDEF, 0x00ABCDEF, 0x00ABCDEF, 0x00ABCDEF
        }, single);
    }

    /**
     * {@code HQ3X} is drawn by {@code HQ3X} from a scale of 3 on both axes, by {@code HQ2X} from 2; {@code HQ2X} from
     * 2; below 2 and for the other filters no hqx scaler applies.
     */
    @Test
    void testScaleOf()
    {
        assertEquals(3, Hqx.scaleOf(OutputFilter.HQ3X, 3.0, 3.0));
        assertEquals(3, Hqx.scaleOf(OutputFilter.HQ3X, 4.5, 3.0));
        assertEquals(2, Hqx.scaleOf(OutputFilter.HQ3X, 2.99, 4.0));
        assertEquals(2, Hqx.scaleOf(OutputFilter.HQ3X, 2.0, 2.0));
        assertEquals(0, Hqx.scaleOf(OutputFilter.HQ3X, 1.99, 3.0));
        assertEquals(2, Hqx.scaleOf(OutputFilter.HQ2X, 4.0, 4.0));
        assertEquals(2, Hqx.scaleOf(OutputFilter.HQ2X, 2.0, 2.0));
        assertEquals(0, Hqx.scaleOf(OutputFilter.HQ2X, 2.0, 1.5));
        assertEquals(0, Hqx.scaleOf(OutputFilter.NONE, 4.0, 4.0));
        assertEquals(0, Hqx.scaleOf(OutputFilter.BILINEAR, 4.0, 4.0));
    }

    /**
     * Invalid scales, rules and sizes are refused.
     */
    @Test
    void testArguments()
    {
        assertThrows(IllegalArgumentException.class, () -> new Hqx(1));
        assertThrows(IllegalArgumentException.class, () -> new Hqx(4));
        final Hqx hqx = new Hqx(2);
        assertThrows(IllegalArgumentException.class, () -> hqx.getRule(-1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> hqx.getRule(Hqx.PATTERNS, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> hqx.getRule(0, -1, 0));
        assertThrows(IllegalArgumentException.class, () -> hqx.getRule(0, Hqx.EDGE_STATES, 0));
        assertThrows(IllegalArgumentException.class, () -> hqx.getRule(0, 0, -1));
        assertThrows(IllegalArgumentException.class, () -> hqx.getRule(0, 0, 4));
        final int[] source = new int[4];
        final int[] target = new int[16];
        assertThrows(IllegalArgumentException.class, () -> hqx.apply(source, 2, 2, target, 3, 4));
        assertThrows(IllegalArgumentException.class, () -> hqx.apply(source, 2, 2, target, 4, 3));
        assertThrows(IllegalArgumentException.class, () -> hqx.apply(new int[3], 2, 2, target, 4, 4));
        assertThrows(IllegalArgumentException.class, () -> hqx.apply(source, 2, 2, new int[15], 4, 4));
        assertThrows(IllegalArgumentException.class, () -> hqx.apply(source, 0, 2, target, 0, 4));
        assertThrows(IllegalArgumentException.class, () -> hqx.apply(source, 2, 0, target, 4, 0));
    }

    /**
     * Scaling a frame allocates nothing once its YUV buffer exists, measured in steady state by
     * {@link AllocationMeasure}; a larger source then replaces the buffer.
     *
     * @param scale The scale.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        2, 3
    })
    void testAllocatesNothing(int scale)
    {
        final Hqx hqx = new Hqx(scale);
        final int width = 64;
        final int height = 48;
        final int[] source = new int[width * height];
        for (int i = 0; i < source.length; i++)
        {
            source[i] = i % 3 == 0 ? 0xFF112233 : 0xFFAABBCC;
        }
        final int[] target = new int[scale * scale * source.length];
        hqx.apply(source, width, height, target, scale * width, scale * height);

        final long allocated = AllocationMeasure.steadyState(() -> hqx.apply(source,
                                                                             width,
                                                                             height,
                                                                             target,
                                                                             scale * width,
                                                                             scale * height),
                                                             ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        final int[] larger = new int[4 * source.length];
        final int[] largerTarget = new int[scale * scale * larger.length];
        largerTarget[largerTarget.length - 1] = 1;
        hqx.apply(larger, 2 * width, 2 * height, largerTarget, 2 * scale * width, 2 * scale * height);
        assertEquals(0, largerTarget[largerTarget.length - 1]);
    }
}
