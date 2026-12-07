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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Test {@link LineProgram}: the segments written by lines, their clipping to the frame, their override order, the
 * camera line, the refusals that write nothing and the absence of allocation (ADR-0245, REQ-RASTER-003).
 */
final class LineProgramTest
{
    /** Number of lines of the sample program. */
    private static final int LINES = 10;
    /** Row written to detect a change. */
    private static final int MARK = 9;
    /** Frames per allocation measurement. */
    private static final int ITERATIONS = 10_000;
    /** Bytes tolerated for the measurement itself: far below one allocation per call. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Reads the rows of a program.
     *
     * @param program The program.
     * @return The row of each line.
     */
    private static int[] rowsOf(LineProgram program)
    {
        final int[] rows = new int[program.getLineCount()];
        for (int line = 0; line < rows.length; line++)
        {
            rows[line] = program.getRow(line);
        }
        return rows;
    }

    /**
     * Checks the rows of a program.
     *
     * @param program The program.
     * @param expected The expected row of each line.
     */
    private static void assertRows(LineProgram program, int... expected)
    {
        assertArrayEquals(expected, rowsOf(program));
    }

    /**
     * A new program has no row on any line and no camera line.
     */
    @Test
    void testNew()
    {
        final LineProgram program = new LineProgram(LINES);

        assertEquals(LINES, program.getLineCount());
        assertEquals(0, program.getCameraY());
        assertRows(program, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        assertEquals(LineProgram.NO_ROW, program.getRow(0));
    }

    /**
     * A program without line is refused.
     *
     * @param lines The number of lines.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        0, -1
    })
    void testConstructorRefused(int lines)
    {
        assertThrows(IllegalArgumentException.class, () -> new LineProgram(lines));
    }

    /**
     * Bands take successive rows and leave the other lines as they are.
     */
    @Test
    void testBands()
    {
        final LineProgram program = new LineProgram(LINES);

        program.bands(2, 3, 5, 2);

        assertRows(program, 0, 0, 5, 5, 5, 6, 6, 6, 0, 0);
    }

    /**
     * Bands starting above the frame keep their rows.
     */
    @Test
    void testBandsAbove()
    {
        final LineProgram program = new LineProgram(LINES);

        program.bands(-4, 3, 1, 4);

        assertRows(program, 2, 2, 3, 3, 3, 4, 4, 4, 0, 0);
    }

    /**
     * Bands ending below the frame are clipped.
     */
    @Test
    void testBandsBelow()
    {
        final LineProgram program = new LineProgram(LINES);

        program.bands(7, 2, 1, 5);

        assertRows(program, 0, 0, 0, 0, 0, 0, 0, 1, 1, 2);
    }

    /**
     * Bands refused write nothing.
     *
     * @param bandHeight The height of a band.
     * @param firstRow The first row.
     * @param rowCount The number of bands.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0,1,2", "3,1,0", "3,-1,2", "3,2147483647,2"
    })
    void testBandsRefused(int bandHeight, int firstRow, int rowCount)
    {
        final LineProgram program = new LineProgram(LINES);
        program.fill(0, LINES, MARK);

        assertThrows(IllegalArgumentException.class, () -> program.bands(0, bandHeight, firstRow, rowCount));

        assertRows(program, MARK, MARK, MARK, MARK, MARK, MARK, MARK, MARK, MARK, MARK);
    }

    /**
     * A split writes its row from a line down to the last line.
     */
    @Test
    void testSplit()
    {
        final LineProgram program = new LineProgram(LINES);

        program.split(4, 7);

        assertRows(program, 0, 0, 0, 0, 7, 7, 7, 7, 7, 7);
    }

    /**
     * A split starting above the frame writes every line; a split at or below the end writes nothing.
     */
    @Test
    void testSplitOutside()
    {
        final LineProgram above = new LineProgram(LINES);
        final LineProgram at = new LineProgram(LINES);
        final LineProgram below = new LineProgram(LINES);

        above.split(-3, 2);
        at.split(LINES, 2);
        below.split(50, 2);

        assertRows(above, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2);
        assertRows(at, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        assertRows(below, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    /**
     * A negative row is refused by every segment that takes one, and nothing is written.
     */
    @Test
    void testNegativeRow()
    {
        final LineProgram program = new LineProgram(LINES);

        assertThrows(IllegalArgumentException.class, () -> program.split(0, -1));
        assertThrows(IllegalArgumentException.class, () -> program.fill(0, LINES, -1));
        assertThrows(IllegalArgumentException.class, () -> program.set(0, -1));
        assertRows(program, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    /**
     * No row clears only the lines of its range.
     */
    @Test
    void testNone()
    {
        final LineProgram program = new LineProgram(LINES);
        program.split(0, 4);

        program.none(3, 6);

        assertRows(program, 4, 4, 4, 0, 0, 0, 4, 4, 4, 4);
    }

    /**
     * A fill is clipped at both ends and writes nothing for an empty or reversed range.
     */
    @Test
    void testFill()
    {
        final LineProgram program = new LineProgram(LINES);

        program.fill(5, 5, 1);
        program.fill(6, 2, 1);
        assertRows(program, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);

        program.fill(-5, 2, 1);
        program.fill(8, 50, 2);
        assertRows(program, 1, 1, 0, 0, 0, 0, 0, 0, 2, 2);

        program.fill(100, 200, 3);
        program.fill(-200, -100, 3);
        assertRows(program, 1, 1, 0, 0, 0, 0, 0, 0, 2, 2);
    }

    /**
     * A set writes one line and ignores a line outside the frame.
     */
    @Test
    void testSet()
    {
        final LineProgram program = new LineProgram(LINES);

        program.set(3, 4);
        program.set(-1, 5);
        program.set(LINES, 5);

        assertRows(program, 0, 0, 0, 4, 0, 0, 0, 0, 0, 0);
    }

    /**
     * A later segment overrides an earlier one on its lines.
     */
    @Test
    void testOverride()
    {
        final LineProgram program = new LineProgram(LINES);

        program.bands(0, 2, 1, 5);
        program.split(6, 7);
        program.none(5, 7);

        assertRows(program, 1, 1, 2, 2, 3, 0, 0, 7, 7, 7);
    }

    /**
     * With a camera line the lines given are world lines, placed at their line minus the camera line, for every
     * segment; the rows read are frame lines.
     */
    @Test
    void testCamera()
    {
        final LineProgram plain = new LineProgram(LINES);
        final LineProgram program = new LineProgram(LINES);
        program.setCameraY(100);

        plain.bands(2, 3, 5, 2);
        program.bands(102, 3, 5, 2);
        assertEquals(100, program.getCameraY());
        assertArrayEquals(rowsOf(plain), rowsOf(program));

        plain.split(7, 8);
        program.split(107, 8);
        plain.none(1, 3);
        program.none(101, 103);
        plain.fill(8, 9, 3);
        program.fill(108, 109, 3);
        plain.set(0, 4);
        program.set(100, 4);
        plain.set(9, 6);
        program.set(109, 6);

        assertArrayEquals(rowsOf(plain), rowsOf(program));
        assertRows(program, 4, 0, 0, 5, 5, 6, 6, 8, 3, 6);
    }

    /**
     * Clearing removes every row and sets the camera line back to zero.
     */
    @Test
    void testClear()
    {
        final LineProgram program = new LineProgram(LINES);
        program.setCameraY(5);
        program.split(5, 3);

        program.clear();

        assertEquals(0, program.getCameraY());
        assertRows(program, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    /**
     * A camera line far below with a line far above does not overflow: nothing is written.
     */
    @Test
    void testCameraOverflow()
    {
        final LineProgram program = new LineProgram(LINES);
        program.setCameraY(Integer.MIN_VALUE);

        program.bands(Integer.MAX_VALUE, 3, 1, 2);
        program.split(Integer.MAX_VALUE, 1);
        program.fill(Integer.MAX_VALUE - 1, Integer.MAX_VALUE, 1);
        program.none(Integer.MAX_VALUE - 1, Integer.MAX_VALUE);
        program.set(Integer.MAX_VALUE, 1);

        assertRows(program, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    /**
     * A line outside the frame is refused when its row is read.
     */
    @Test
    void testRowOutside()
    {
        final LineProgram program = new LineProgram(LINES);

        assertThrows(IndexOutOfBoundsException.class, () -> program.getRow(-1));
        assertThrows(IndexOutOfBoundsException.class, () -> program.getRow(LINES));
    }

    /**
     * Writing the program of a frame allocates nothing.
     */
    @Test
    void testAllocation()
    {
        final LineProgram program = new LineProgram(LINES);
        final int[] sum = new int[1];

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < ITERATIONS; i++)
            {
                program.clear();
                program.setCameraY(i);
                program.bands(i + 1, 2, 1, 3);
                program.split(i + 5, 4);
                program.none(i + 6, i + 7);
                program.fill(i, i + 2, 2);
                program.set(i + 3, 5);
                sum[0] += program.getRow(3);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, "Allocated " + allocated + " bytes");
    }

    /**
     * A camera line far below the lines given places them above the frame without overflow: a split from there writes
     * every line.
     */
    @Test
    void testCameraFarBelow()
    {
        final LineProgram program = new LineProgram(LINES);
        program.setCameraY(Integer.MAX_VALUE);

        program.split(Integer.MIN_VALUE, 3);
        program.fill(Integer.MIN_VALUE, Integer.MIN_VALUE + 1, 5);

        assertRows(program, 3, 3, 3, 3, 3, 3, 3, 3, 3, 3);
    }
}
