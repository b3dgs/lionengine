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
package com.b3dgs.lionengine.graphics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Test {@link RasterPalette}: the colors and rows read from an image, the slots of the pixels, the source key, the
 * equality by value and the refusals naming the row and the column of the mistake (ADR-0245, REQ-RASTER-003).
 */
final class RasterPaletteTest
{
    /** First source color. */
    private static final int GRAY = 0xC0C0C0;
    /** Second source color. */
    private static final int GREEN = 0x609040;
    /** Third source color, below {@code 0x100000}. */
    private static final int DARK = 0x00000A;
    /** First replacement row. */
    private static final int[] ROW_1 =
    {
        0x102030, 0x405060, 0x708090
    };
    /** Second replacement row. */
    private static final int[] ROW_2 =
    {
        0xA0B0C0, 0xD0E0F0, 0x112233
    };
    /** Opaque alpha, shifted. */
    private static final int OPAQUE = 0xFF000000;
    /** Number of colors of the sample palette. */
    private static final int COLORS = 3;
    /** Number of colors of the widest palette. */
    private static final int WIDEST = 255;
    /** Calls per allocation measurement. */
    private static final int ITERATIONS = 100_000;
    /** Bytes tolerated for the measurement itself: far below one allocation per call. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Creates a buffer from opaque colors.
     *
     * @param width The width.
     * @param rgb The colors {@code 0xRRGGBB}, row by row.
     * @return The buffer, every pixel opaque.
     */
    private static PixelBuffer opaque(int width, int[]... rgb)
    {
        final int[] argb = new int[width * rgb.length];
        for (int row = 0; row < rgb.length; row++)
        {
            for (int x = 0; x < width; x++)
            {
                argb[row * width + x] = OPAQUE | rgb[row][x];
            }
        }
        final PixelBuffer buffer = new PixelBuffer(width, rgb.length);
        buffer.setPixels(argb);
        return buffer;
    }

    /**
     * Creates the sample pixels: three source colors and two replacement rows.
     *
     * @param replacement The first color of the second replacement row.
     * @return The pixels.
     */
    private static PixelBuffer sample(int replacement)
    {
        return opaque(COLORS, new int[]
        {
            GRAY, GREEN, DARK
        }, ROW_1, new int[]
        {
            replacement, ROW_2[1], ROW_2[2]
        });
    }

    /**
     * Creates the pixels of a palette of one color per column, the color of column {@code c} being
     * {@code c * 0x010101}, black first, with a replacement row.
     *
     * @param width The number of colors.
     * @return The pixels.
     */
    private static PixelBuffer gray(int width)
    {
        final int[] source = new int[width];
        final int[] replacement = new int[width];
        for (int c = 0; c < width; c++)
        {
            source[c] = c * 0x010101;
            replacement[c] = 0xFFFFFF - source[c];
        }
        return opaque(width, source, replacement);
    }

    /**
     * Reads the message of the refusal of pixels.
     *
     * @param pixels The pixels.
     * @return The message of the exception.
     */
    private static String refusal(PixelBuffer pixels)
    {
        return assertThrows(IllegalArgumentException.class, () -> RasterPalette.of(pixels)).getMessage();
    }

    /**
     * The counts, the source colors and the rows are those of the image, as {@code 0xRRGGBB}.
     */
    @Test
    void testOf()
    {
        final RasterPalette palette = RasterPalette.of(sample(ROW_2[0]));

        assertEquals(COLORS, palette.getColorCount());
        assertEquals(2, palette.getRowCount());
        assertEquals(GRAY, palette.getSource(0));
        assertEquals(GREEN, palette.getSource(1));
        assertEquals(DARK, palette.getSource(2));
        for (int c = 0; c < COLORS; c++)
        {
            assertEquals(palette.getSource(c), palette.getColor(0, c));
            assertEquals(ROW_1[c], palette.getColor(1, c));
            assertEquals(ROW_2[c], palette.getColor(2, c));
        }
    }

    /**
     * A row or a color outside its range is refused.
     *
     * @param row The row.
     * @param color The color.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "-1,0", "3,0", "0,-1", "0,3"
    })
    void testColorOutside(int row, int color)
    {
        final RasterPalette palette = RasterPalette.of(sample(ROW_2[0]));

        assertThrows(IndexOutOfBoundsException.class, () -> palette.getColor(row, color));
    }

    /**
     * A source color outside its range is refused.
     */
    @Test
    void testSourceOutside()
    {
        final RasterPalette palette = RasterPalette.of(sample(ROW_2[0]));

        assertThrows(IndexOutOfBoundsException.class, () -> palette.getSource(-1));
        assertThrows(IndexOutOfBoundsException.class, () -> palette.getSource(COLORS));
    }

    /**
     * The slot of an opaque source color is its index plus one, whatever the alpha unless it is zero; a color that
     * is not a source color has no slot.
     */
    @Test
    void testSlots()
    {
        final RasterPalette palette = RasterPalette.of(sample(ROW_2[0]));

        assertEquals(1, palette.getSlot(OPAQUE | GRAY));
        assertEquals(2, palette.getSlot(OPAQUE | GREEN));
        assertEquals(3, palette.getSlot(OPAQUE | DARK));
        assertEquals(2, palette.getSlot(0x80000000 | GREEN));
        assertEquals(2, palette.getSlot(0x01000000 | GREEN));
        assertEquals(0, palette.getSlot(GRAY));
        assertEquals(0, palette.getSlot(GREEN));
        assertEquals(0, palette.getSlot(OPAQUE | ROW_1[0]));
        assertEquals(0, palette.getSlot(OPAQUE));
        assertEquals(0, palette.getSlot(0));
    }

    /**
     * The index of an image holds the slot of each pixel, row by row.
     */
    @Test
    void testIndex()
    {
        final RasterPalette palette = RasterPalette.of(sample(ROW_2[0]));
        final PixelBuffer image = new PixelBuffer(3, 2);
        final int[] argb =
        {
            OPAQUE | GRAY, OPAQUE | GRAY, 0x80000000 | GREEN, 0, GRAY, OPAQUE | 0x123456
        };
        image.setPixels(argb);

        final byte[] slots = palette.index(image);

        assertEquals(6, slots.length);
        for (int i = 0; i < argb.length; i++)
        {
            assertEquals(palette.getSlot(argb[i]), slots[i]);
        }
        assertEquals(1, slots[0]);
        assertEquals(1, slots[1]);
        assertEquals(2, slots[2]);
        assertEquals(0, slots[3]);
        assertEquals(0, slots[4]);
        assertEquals(0, slots[5]);
    }

    /**
     * The index of nothing is refused.
     */
    @Test
    void testIndexNull()
    {
        final RasterPalette palette = RasterPalette.of(sample(ROW_2[0]));

        assertThrows(IllegalArgumentException.class, () -> palette.index(null));
    }

    /**
     * A palette of 255 colors, black included, gives each source color its slot from 1 to 255, read as an unsigned
     * byte, and gives no slot to the transparent black.
     */
    @Test
    void testWidest()
    {
        final RasterPalette palette = RasterPalette.of(gray(WIDEST));
        final PixelBuffer image = new PixelBuffer(WIDEST, 1);
        final int[] argb = new int[WIDEST];
        for (int c = 0; c < WIDEST; c++)
        {
            argb[c] = OPAQUE | c * 0x010101;
        }
        image.setPixels(argb);

        final byte[] slots = palette.index(image);

        assertEquals(WIDEST, palette.getColorCount());
        assertEquals(0xFF000000, argb[0]);
        for (int c = 0; c < WIDEST; c++)
        {
            assertEquals(c + 1, slots[c] & 0xFF);
            assertEquals(c + 1, palette.getSlot(argb[c]));
        }
        assertEquals(0, palette.getSlot(0x00000000));
        assertEquals(0, palette.getSlot(OPAQUE | WIDEST * 0x010101));
    }

    /**
     * The source key lists the source colors in order, six hexadecimal digits each, upper case.
     */
    @Test
    void testSourceKey()
    {
        final PixelBuffer pixels = opaque(2, new int[]
        {
            GRAY, GREEN
        }, new int[]
        {
            0x000001, 0x000002
        });

        assertEquals("raster(C0C0C0,609040)", RasterPalette.of(pixels).getSourceKey());
        assertEquals("raster(C0C0C0,609040,00000A)", RasterPalette.of(sample(ROW_2[0])).getSourceKey());
    }

    /**
     * Two palettes with the same source colors and other replacement rows have the same key and the same slots.
     */
    @Test
    void testSameSourcesSameSlots()
    {
        final RasterPalette first = RasterPalette.of(sample(ROW_2[0]));
        final RasterPalette second = RasterPalette.of(sample(0x445566));
        final PixelBuffer image = new PixelBuffer(2, 2);
        image.setPixels(new int[]
        {
            OPAQUE | GRAY, OPAQUE | DARK, 0x40000000 | GREEN, OPAQUE | 0x010203
        });

        assertEquals(first.getSourceKey(), second.getSourceKey());
        assertEquals(Arrays.toString(first.index(image)), Arrays.toString(second.index(image)));
        assertNotEquals(first.getColor(2, 0), second.getColor(2, 0));
    }

    /**
     * Palettes are equal by value: their pixels.
     */
    @Test
    void testEquals()
    {
        final RasterPalette palette = RasterPalette.of(sample(ROW_2[0]));
        final RasterPalette same = RasterPalette.of(sample(ROW_2[0]));
        final RasterPalette other = RasterPalette.of(sample(0x445566));

        assertEquals(palette, palette);
        assertEquals(palette, same);
        assertEquals(palette.hashCode(), same.hashCode());
        assertNotEquals(palette, other);
        assertNotEquals("raster", palette);
        assertNotEquals(palette, new Object());
    }

    /**
     * The text is the source key and the number of rows.
     */
    @Test
    void testToString()
    {
        final RasterPalette palette = RasterPalette.of(sample(ROW_2[0]));

        assertEquals("raster(C0C0C0,609040,00000A) x 2 rows", palette.toString());
    }

    /**
     * No pixels are refused.
     */
    @Test
    void testNull()
    {
        assertThrows(IllegalArgumentException.class, () -> RasterPalette.of(null));
    }

    /**
     * An image wider than 255 pixels is refused, at its last column.
     */
    @Test
    void testTooWide()
    {
        final PixelBuffer pixels = new PixelBuffer(WIDEST + 1, 2);

        assertTrue(refusal(pixels).endsWith("row 1, column 256"));
    }

    /**
     * An image of one row is refused, at the second row.
     */
    @Test
    void testOneRow()
    {
        final PixelBuffer pixels = opaque(COLORS, new int[]
        {
            GRAY, GREEN, DARK
        });

        assertTrue(refusal(pixels).endsWith("row 2, column 1"));
    }

    /**
     * A pixel that is not opaque is refused with its row and column from 1.
     */
    @Test
    void testNotOpaque()
    {
        final PixelBuffer pixels = sample(ROW_2[0]);
        pixels.setPixel(1, 2, 0xFE000000 | ROW_2[1]);

        assertEquals("Color not opaque: row 3, column 2", refusal(pixels));
    }

    /**
     * A source color given twice is refused with the column of the first one and the place of the second.
     */
    @Test
    void testSourceTwice()
    {
        final PixelBuffer pixels = sample(ROW_2[0]);
        pixels.setPixel(2, 0, OPAQUE | GRAY);

        assertEquals("Source color already given in column 1: row 1, column 3", refusal(pixels));
    }

    /**
     * The column reported for a source color given twice is a column number, whatever the column.
     */
    @Test
    void testSourceTwiceFar()
    {
        final PixelBuffer pixels = gray(WIDEST);
        pixels.setPixel(249, 0, pixels.getPixel(199, 0));

        assertEquals("Source color already given in column 200: row 1, column 250", refusal(pixels));
    }

    /**
     * Reading a slot allocates nothing.
     */
    @Test
    void testSlotAllocation()
    {
        final RasterPalette palette = RasterPalette.of(sample(ROW_2[0]));
        final int[] pixels =
        {
            OPAQUE | GRAY, OPAQUE | GREEN, OPAQUE | DARK, 0x80000000 | GREEN, 0, OPAQUE | 0x123456
        };
        final int[] sum = new int[1];

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            int total = 0;
            for (int i = 0; i < ITERATIONS; i++)
            {
                total += palette.getSlot(pixels[i % pixels.length]);
            }
            sum[0] = total;
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, "Allocated " + allocated + " bytes");
        assertNotEquals(0, sum[0]);
        assertNotEquals(0, palette.getSlot(OPAQUE | GRAY));
    }
}
