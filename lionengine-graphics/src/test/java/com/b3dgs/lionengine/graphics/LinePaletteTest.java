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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.testsupport.RecordedLinePalette;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test {@link LinePalette}: the source colors of a new table, the lines rewritten by a program only when their row
 * changed, the programs refused before anything is written and the absence of allocation (ADR-0245, REQ-RASTER-003).
 */
final class LinePaletteTest
{
    /** Number of lines of the sample table. */
    private static final int LINES = 6;
    /** Number of colors of the sample palette. */
    private static final int COLORS = 3;
    /** Opaque alpha, shifted. */
    private static final int OPAQUE = 0xFF000000;
    /** Frames per allocation measurement. */
    private static final int ITERATIONS = 10_000;
    /** Bytes tolerated for the measurement itself: far below one allocation per call. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /** The render backend, whose texture store holds the line palette. */
    private RecordingBackend backend;
    /** Palette of the tests: three colors, two replacement rows. */
    private RasterPalette palette;
    /** Table under test. */
    private LinePalette table;
    /** Program resolved by the table. */
    private LineProgram program;

    /**
     * Creates the palette, the table and the program of each test.
     */
    @BeforeEach
    void prepare()
    {
        final int[] argb =
        {
            0xC0C0C0, 0x609040, 0x00000A, 0x102030, 0x405060, 0x708090, 0xA0B0C0, 0xD0E0F0, 0x112233
        };
        for (int i = 0; i < argb.length; i++)
        {
            argb[i] |= OPAQUE;
        }
        final PixelBuffer pixels = new PixelBuffer(COLORS, COLORS);
        pixels.setPixels(argb);
        palette = RasterPalette.of(pixels);
        backend = new RecordingBackend();
        table = new LinePalette(backend, palette, LINES);
        program = new LineProgram(LINES);
    }

    /**
     * Checks that the colors of every line are those of its row.
     *
     * @param rows The expected row of each line.
     */
    private void assertRows(int... rows)
    {
        for (int line = 0; line < LINES; line++)
        {
            assertEquals(rows[line], table.getRow(line));
            for (int c = 0; c < COLORS; c++)
            {
                assertEquals(palette.getColor(rows[line], c), table.getColor(line, c));
            }
        }
    }

    /**
     * A new table holds the source colors on every line.
     */
    @Test
    void testNew()
    {
        assertSame(palette, table.getPalette());
        assertEquals(LINES, table.getLineCount());
        assertEquals(COLORS, table.getColorCount());
        for (int line = 0; line < LINES; line++)
        {
            assertEquals(0, table.getRow(line));
            for (int c = 0; c < COLORS; c++)
            {
                assertEquals(palette.getSource(c), table.getColor(line, c));
            }
        }
    }

    /**
     * No palette and no line are refused.
     */
    @Test
    void testConstructorRefused()
    {
        assertThrows(IllegalArgumentException.class, () -> new LinePalette(null, palette, LINES));
        assertThrows(IllegalArgumentException.class, () -> new LinePalette(backend, null, LINES));
        assertThrows(IllegalArgumentException.class, () -> new LinePalette(backend, palette, 0));
    }

    /**
     * A program whose rows differ is written and reported; the same program again changes nothing.
     */
    @Test
    void testResolve()
    {
        program.bands(1, 2, 1, 2);

        assertTrue(table.resolve(program));
        assertRows(0, 1, 1, 2, 2, 0);
        assertFalse(table.resolve(program));
        assertRows(0, 1, 1, 2, 2, 0);
    }

    /**
     * A program changed on one line rewrites only that line.
     */
    @Test
    void testResolveOneLine()
    {
        program.fill(0, LINES, 1);
        table.resolve(program);
        program.set(4, 2);

        assertTrue(table.resolve(program));
        assertRows(1, 1, 1, 1, 2, 1);
        assertFalse(table.resolve(program));
    }

    /**
     * A program going back to no row restores the source colors.
     */
    @Test
    void testResolveNone()
    {
        program.split(2, 2);
        table.resolve(program);
        program.clear();

        assertTrue(table.resolve(program));
        assertRows(0, 0, 0, 0, 0, 0);
        assertFalse(table.resolve(program));
        for (int c = 0; c < COLORS; c++)
        {
            assertEquals(palette.getSource(c), table.getColor(LINES - 1, c));
        }
    }

    /**
     * A program of no lines is refused.
     */
    @Test
    void testResolveNull()
    {
        assertThrows(IllegalArgumentException.class, () -> table.resolve(null));
    }

    /**
     * A program of another number of lines is refused and nothing is changed.
     */
    @Test
    void testResolveOtherLineCount()
    {
        final LineProgram other = new LineProgram(LINES + 1);
        other.fill(0, LINES + 1, 1);

        assertThrows(IllegalArgumentException.class, () -> table.resolve(other));

        assertRows(0, 0, 0, 0, 0, 0);
    }

    /**
     * A program with a row above the rows of the palette on its last line is refused before any line is written, the
     * lines keeping their former rows and colors.
     */
    @Test
    void testResolveRowAbove()
    {
        program.fill(0, LINES, 2);
        table.resolve(program);
        program.fill(0, LINES - 1, 1);
        program.set(LINES - 1, 3);

        assertThrows(IllegalArgumentException.class, () -> table.resolve(program));

        assertRows(2, 2, 2, 2, 2, 2);
    }

    /**
     * A line or a color outside its range is refused.
     *
     * @param line The line.
     * @param color The color.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "-1,0", "6,0", "0,-1", "0,3"
    })
    void testColorOutside(int line, int color)
    {
        assertThrows(IndexOutOfBoundsException.class, () -> table.getColor(line, color));
    }

    /**
     * A line outside the table is refused when its row is read.
     */
    @Test
    void testRowOutside()
    {
        assertThrows(IndexOutOfBoundsException.class, () -> table.getRow(-1));
        assertThrows(IndexOutOfBoundsException.class, () -> table.getRow(LINES));
    }

    /**
     * Resolving programs that alternate allocates nothing.
     */
    @Test
    void testAllocation()
    {
        final LineProgram other = new LineProgram(LINES);
        program.bands(0, 2, 1, 2);
        other.split(3, 2);
        final int[] changes = new int[1];

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < ITERATIONS; i++)
            {
                if (table.resolve(i % 2 == 0 ? program : other))
                {
                    changes[0]++;
                }
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, "Allocated " + allocated + " bytes");
        assertTrue(changes[0] > 0);
    }

    /**
     * A table that would hold more values than an array can is refused before anything is allocated.
     */
    @Test
    void testTooManyLines()
    {
        final PixelBuffer pixels = new PixelBuffer(RasterPalette.MAX_COLORS, 2);
        for (int color = 0; color < RasterPalette.MAX_COLORS; color++)
        {
            pixels.setPixel(color, 0, 0xFF000000 | color);
            pixels.setPixel(color, 1, 0xFF000000 | color << 8);
        }
        final RasterPalette wide = RasterPalette.of(pixels);
        final int lines = Integer.MAX_VALUE / RasterPalette.MAX_COLORS + 1;

        assertThrows(IllegalArgumentException.class, () -> new LinePalette(backend, wide, lines));
    }

    /**
     * A store that holds no raster resource: only the abstract methods of the texture store, the defaults refusing.
     */
    private static final class PlainStore implements TextureStore
    {
        /**
         * Creates the store.
         */
        PlainStore()
        {
            super();
        }

        @Override
        public int create(int width, int height, int[] argb)
        {
            return 1;
        }

        @Override
        public void prepare(int texture)
        {
            // Nothing to prepare.
        }

        @Override
        public void release(int texture)
        {
            // Nothing to release.
        }
    }

    /**
     * Returns the number of updates of the store for the table.
     *
     * @return The updates since its creation.
     */
    private int updates()
    {
        return backend.getLinePalette(table.getHandle()).updates();
    }

    /**
     * The constructor creates the line palette of the store, over the source colors of every line.
     */
    @Test
    void testStoreCreated()
    {
        final RecordedLinePalette recorded = backend.getLinePalette(table.getHandle());
        final int[] stored = backend.getLineColors(table.getHandle());

        assertEquals(COLORS, recorded.colors());
        assertEquals(LINES, recorded.lines());
        assertEquals(0, recorded.updates());
        assertEquals(COLORS * LINES, stored.length);
        for (int line = 0; line < LINES; line++)
        {
            for (int c = 0; c < COLORS; c++)
            {
                assertEquals(palette.getSource(c) & 0xFFFFFF, stored[line * COLORS + c] & 0xFFFFFF);
            }
        }
    }

    /**
     * A resolve that changes a line updates the store once, and the colors of the store are the new ones; a resolve
     * that changes nothing updates nothing.
     */
    @Test
    void testStoreUpdated()
    {
        program.bands(1, 2, 1, 2);

        assertTrue(table.resolve(program));
        assertEquals(1, updates());
        assertFalse(table.resolve(program));
        assertEquals(1, updates());
        final int[] stored = backend.getLineColors(table.getHandle());
        for (int line = 0; line < LINES; line++)
        {
            for (int c = 0; c < COLORS; c++)
            {
                assertEquals(table.getColor(line, c), stored[line * COLORS + c]);
            }
        }
        assertEquals(palette.getColor(2, 1), stored[3 * COLORS + 1]);
        program.set(5, 1);
        assertTrue(table.resolve(program));
        assertEquals(2, updates());
        assertEquals(palette.getColor(1, 2), backend.getLineColors(table.getHandle())[5 * COLORS + 2]);
    }

    /**
     * A refused program updates nothing.
     */
    @Test
    void testStoreNotUpdatedByRefusal()
    {
        final LineProgram other = new LineProgram(LINES + 1);
        other.fill(0, LINES + 1, 1);
        program.fill(0, LINES, 1);
        program.set(LINES - 1, 3);

        assertThrows(IllegalArgumentException.class, () -> table.resolve(other));
        assertThrows(IllegalArgumentException.class, () -> table.resolve(program));
        assertThrows(IllegalArgumentException.class, () -> table.resolve(null));

        assertEquals(0, updates());
    }

    /**
     * Closing releases the resource of the store, idempotently; the handle and the resolution are then refused and
     * the plain getters still answer.
     */
    @Test
    void testClose()
    {
        final int handle = table.getHandle();

        assertFalse(table.isClosed());
        table.close();
        table.close();

        assertTrue(table.isClosed());
        assertNull(backend.getLinePalette(handle));
        assertNull(backend.getLineColors(handle));
        assertThrows(IllegalStateException.class, table::getHandle);
        assertThrows(IllegalStateException.class, () -> table.resolve(program));
        assertSame(palette, table.getPalette());
        assertEquals(LINES, table.getLineCount());
        assertEquals(COLORS, table.getColorCount());
        assertEquals(0, table.getRow(0));
        assertEquals(palette.getSource(0), table.getColor(0, 0));
    }

    /**
     * A store without raster resources refuses the table.
     */
    @Test
    void testStoreWithoutRaster()
    {
        final TextureStore plain = new PlainStore();

        assertThrows(UnsupportedOperationException.class, () -> new LinePalette(plain, palette, LINES));
    }
}
