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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.LineTable;
import com.b3dgs.lionengine.render.RenderStage;
import com.b3dgs.lionengine.render.StageKind;

/**
 * Test {@link LineScroll}: the offsets and the source rows written by ranges of lines, the sine wave, the strips
 * travelling by steps, the mirror, the camera line, the refusals that write nothing and the absence of allocation
 * (ADR-0245, REQ-RASTER-003).
 */
final class LineScrollTest
{
    /** Number of lines of the sample table. */
    private static final int LINES = 8;
    /** Offset written to detect a change. */
    private static final int MARK = 9;
    /** Frames per allocation measurement. */
    private static final int ITERATIONS = 10_000;
    /** Bytes tolerated for the measurement itself: far below one allocation per call. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Wave of an amplitude of 4 pixels over 8 lines, on 8 lines. */
    private static final int[] WAVE =
    {
        0, 3, 4, 3, 0, -3, -4, -3
    };
    /** Lines of the table of the strips. */
    private static final int STRIP_LINES = 16;
    /** Height of a strip. */
    private static final int STRIP_HEIGHT = 2;
    /** Strips of a group. */
    private static final int STRIPS = 4;
    /** Amplitude of the strips. */
    private static final int STRIP_AMPLITUDE = 2;

    /**
     * Reads the offsets of a table.
     *
     * @param scroll The table.
     * @return The offset of each line.
     */
    private static int[] offsetsOf(LineScroll scroll)
    {
        final int[] offsets = new int[scroll.getLineCount()];
        for (int line = 0; line < offsets.length; line++)
        {
            offsets[line] = scroll.getOffset(line);
        }
        return offsets;
    }

    /**
     * Reads the source rows of a table.
     *
     * @param scroll The table.
     * @return The row of each line.
     */
    private static int[] rowsOf(LineScroll scroll)
    {
        final int[] rows = new int[scroll.getLineCount()];
        for (int line = 0; line < rows.length; line++)
        {
            rows[line] = scroll.getRow(line);
        }
        return rows;
    }

    /**
     * Checks the offsets of a table.
     *
     * @param scroll The table.
     * @param expected The expected offset of each line.
     */
    private static void assertOffsets(LineScroll scroll, int... expected)
    {
        assertArrayEquals(expected, offsetsOf(scroll));
    }

    /**
     * Checks the source rows of a table.
     *
     * @param scroll The table.
     * @param expected The expected row of each line.
     */
    private static void assertRows(LineScroll scroll, int... expected)
    {
        assertArrayEquals(expected, rowsOf(scroll));
    }

    /**
     * Computes the offsets of the strips from the formula of the Javadoc.
     *
     * @param step The step.
     * @return The offset of each line.
     */
    private static int[] expectedSteps(int step)
    {
        final int[] offsets = new int[STRIP_LINES];
        for (int line = 0; line < STRIP_LINES; line++)
        {
            final int strip = line / STRIP_HEIGHT % STRIPS;
            final int pass = Math.floorDiv(step - strip, STRIPS);
            final int q = Math.floorMod(pass, 2 * STRIP_AMPLITUDE);
            offsets[line] = q <= STRIP_AMPLITUDE ? q : 2 * STRIP_AMPLITUDE - q;
        }
        return offsets;
    }

    /**
     * Creates a table whose every offset is {@link #MARK}.
     *
     * @return The table.
     */
    private static LineScroll marked()
    {
        final LineScroll scroll = new LineScroll(LINES);
        scroll.fill(0, LINES, MARK);
        return scroll;
    }

    /**
     * A new table has no offset, each line showing itself, and no camera line.
     */
    @Test
    void testNew()
    {
        final LineScroll scroll = new LineScroll(LINES);

        assertEquals(LINES, scroll.getLineCount());
        assertEquals(0, scroll.getCameraY());
        assertFalse(scroll.isMapped());
        assertOffsets(scroll, 0, 0, 0, 0, 0, 0, 0, 0);
        assertRows(scroll, 0, 1, 2, 3, 4, 5, 6, 7);
    }

    /**
     * A table without line is refused.
     */
    @Test
    void testConstructorRefused()
    {
        assertThrows(IllegalArgumentException.class, () -> new LineScroll(0));
    }

    /**
     * A set writes one offset and ignores a line outside the frame; a fill is clipped at both ends and writes
     * nothing for an empty range.
     */
    @Test
    void testSetFill()
    {
        final LineScroll scroll = new LineScroll(LINES);

        scroll.set(3, 5);
        scroll.set(-1, 6);
        scroll.set(LINES, 6);
        assertOffsets(scroll, 0, 0, 0, 5, 0, 0, 0, 0);

        scroll.fill(4, 4, 1);
        scroll.fill(6, 2, 1);
        assertOffsets(scroll, 0, 0, 0, 5, 0, 0, 0, 0);

        scroll.fill(-3, 2, 2);
        scroll.fill(6, 50, -2);
        assertOffsets(scroll, 2, 2, 0, 5, 0, 0, -2, -2);

        scroll.fill(100, 200, 7);
        scroll.fill(-200, -100, 7);
        assertOffsets(scroll, 2, 2, 0, 5, 0, 0, -2, -2);
    }

    /**
     * A wave of 4 pixels over 8 lines, one line per step, is a rounded sine.
     */
    @Test
    void testWave()
    {
        final LineScroll scroll = new LineScroll(LINES);

        scroll.wave(0, LINES, 4.0, 8.0, 0.0, 1);

        assertOffsets(scroll, WAVE);
    }

    /**
     * Lines in a row share an offset when a step has several lines.
     */
    @Test
    void testWaveLinesPerStep()
    {
        final LineScroll scroll = new LineScroll(LINES);

        scroll.wave(0, LINES, 4.0, 8.0, 0.0, 2);

        assertOffsets(scroll, 0, 0, 4, 4, 0, 0, -4, -4);
    }

    /**
     * A phase of one wavelength changes nothing; another phase moves the wave.
     */
    @Test
    void testWavePhase()
    {
        final LineScroll whole = new LineScroll(LINES);
        final LineScroll quarter = new LineScroll(LINES);

        whole.wave(0, LINES, 4.0, 8.0, 8.0, 1);
        quarter.wave(0, LINES, 4.0, 8.0, 2.0, 1);

        assertOffsets(whole, WAVE);
        assertOffsets(quarter, 4, 3, 0, -3, -4, -3, 0, 3);
    }

    /**
     * An offset is rounded to the nearest pixel, a half up.
     */
    @Test
    void testWaveRounding()
    {
        final LineScroll scroll = new LineScroll(LINES);

        scroll.wave(0, 4, 0.5, 4.0, 0.0, 1);

        assertOffsets(scroll, 0, 1, 0, 0, 0, 0, 0, 0);
    }

    /**
     * A wave starts at its first line and leaves the other lines as they are.
     */
    @Test
    void testWaveRange()
    {
        final LineScroll scroll = marked();

        scroll.wave(2, 6, 4.0, 8.0, 0.0, 1);

        assertOffsets(scroll, MARK, MARK, 0, 3, 4, 3, MARK, MARK);
    }

    /**
     * A wave starting above the frame keeps its phase.
     */
    @Test
    void testWaveAbove()
    {
        final LineScroll scroll = marked();

        scroll.wave(-2, 6, 4.0, 8.0, 0.0, 1);

        assertOffsets(scroll, WAVE[2], WAVE[3], WAVE[4], WAVE[5], WAVE[6], WAVE[7], MARK, MARK);
    }

    /**
     * A wave that is not finite or has no positive wavelength or step is refused and writes nothing.
     *
     * @param amplitude The amplitude.
     * @param wavelength The wavelength.
     * @param phase The phase.
     * @param linesPerStep The lines per step.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "NaN,8.0,0.0,1", "Infinity,8.0,0.0,1", "4.0,8.0,NaN,1", "4.0,8.0,Infinity,1", "4.0,0.0,0.0,1",
        "4.0,-8.0,0.0,1", "4.0,NaN,0.0,1", "4.0,Infinity,0.0,1", "4.0,8.0,0.0,0"
    })
    void testWaveRefused(double amplitude, double wavelength, double phase, int linesPerStep)
    {
        final LineScroll scroll = marked();

        assertThrows(IllegalArgumentException.class,
                     () -> scroll.wave(0, LINES, amplitude, wavelength, phase, linesPerStep));

        assertOffsets(scroll, MARK, MARK, MARK, MARK, MARK, MARK, MARK, MARK);
    }

    /**
     * The strips match the formula for every step, negative ones included.
     */
    @Test
    void testSteps()
    {
        final LineScroll scroll = new LineScroll(STRIP_LINES);

        for (int step = -8; step <= 20; step++)
        {
            scroll.steps(0, STRIP_LINES, STRIP_HEIGHT, STRIPS, STRIP_AMPLITUDE, step);

            assertArrayEquals(expectedSteps(step), offsetsOf(scroll), "Step " + step);
        }
    }

    /**
     * At the fourth step the first strip of each group is at one pixel and the others at none.
     */
    @Test
    void testStepsByHand()
    {
        final LineScroll scroll = new LineScroll(STRIP_LINES);

        scroll.steps(0, STRIP_LINES, STRIP_HEIGHT, STRIPS, STRIP_AMPLITUDE, STRIPS);

        assertOffsets(scroll, 1, 1, 0, 0, 0, 0, 0, 0, 1, 1, 0, 0, 0, 0, 0, 0);
    }

    /**
     * Between two successive steps one strip of each group moves, by one pixel.
     */
    @Test
    void testStepsTravel()
    {
        final LineScroll scroll = new LineScroll(STRIP_LINES);
        for (int step = 0; step < 20; step++)
        {
            scroll.steps(0, STRIP_LINES, STRIP_HEIGHT, STRIPS, STRIP_AMPLITUDE, step);
            final int[] before = offsetsOf(scroll);
            scroll.steps(0, STRIP_LINES, STRIP_HEIGHT, STRIPS, STRIP_AMPLITUDE, step + 1);
            final int[] after = offsetsOf(scroll);

            int changed = 0;
            for (int strip = 0; strip < STRIP_LINES / STRIP_HEIGHT; strip++)
            {
                final int line = strip * STRIP_HEIGHT;
                if (before[line] != after[line])
                {
                    changed++;
                    assertEquals(1, Math.abs(before[line] - after[line]), "Step " + step);
                }
            }
            assertEquals(2, changed, "Step " + step);
        }
    }

    /**
     * Strips of no amplitude do not move.
     */
    @Test
    void testStepsNoAmplitude()
    {
        final LineScroll scroll = marked();

        scroll.steps(0, LINES, 2, 4, 0, 7);

        assertOffsets(scroll, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    /**
     * Strips with a size or an amplitude that is not allowed are refused and write nothing.
     *
     * @param stripHeight The height of a strip.
     * @param strips The number of strips.
     * @param amplitude The amplitude.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0,4,2", "2,0,2", "2,4,-1"
    })
    void testStepsRefused(int stripHeight, int strips, int amplitude)
    {
        final LineScroll scroll = marked();

        assertThrows(IllegalArgumentException.class, () -> scroll.steps(0, LINES, stripHeight, strips, amplitude, 0));

        assertOffsets(scroll, MARK, MARK, MARK, MARK, MARK, MARK, MARK, MARK);
    }

    /**
     * A range of lines shows lines read from another place; the table is then mapped.
     */
    @Test
    void testRows()
    {
        final LineScroll scroll = new LineScroll(LINES);

        scroll.rows(2, 6, 0, 1);

        assertRows(scroll, 0, 1, 0, 1, 2, 3, 6, 7);
        assertTrue(scroll.isMapped());
    }

    /**
     * Rows that show each line itself leave the table not mapped.
     */
    @Test
    void testRowsIdentity()
    {
        final LineScroll scroll = new LineScroll(LINES);

        scroll.rows(0, LINES, 0, 1);
        scroll.setRow(3, 3);

        assertRows(scroll, 0, 1, 2, 3, 4, 5, 6, 7);
        assertFalse(scroll.isMapped());
    }

    /**
     * A step of two squashes, of zero repeats a line and of minus one turns upside down.
     */
    @Test
    void testRowsStep()
    {
        final LineScroll squash = new LineScroll(LINES);
        final LineScroll repeat = new LineScroll(LINES);
        final LineScroll reverse = new LineScroll(LINES);

        squash.rows(0, 4, 0, 2);
        repeat.rows(0, 4, 3, 0);
        reverse.rows(0, 4, 3, -1);

        assertRows(squash, 0, 2, 4, 6, 4, 5, 6, 7);
        assertRows(repeat, 3, 3, 3, 3, 4, 5, 6, 7);
        assertRows(reverse, 3, 2, 1, 0, 4, 5, 6, 7);
    }

    /**
     * A mirror shows the lines above its axis, the line under the axis showing the line above it.
     */
    @Test
    void testMirror()
    {
        final LineScroll scroll = new LineScroll(LINES);

        scroll.mirror(4, LINES, 4);

        assertRows(scroll, 0, 1, 2, 3, 3, 2, 1, 0);
        assertTrue(scroll.isMapped());
    }

    /**
     * A source row is written for one line, a line outside the frame being ignored, and may be outside the frame.
     */
    @Test
    void testSetRow()
    {
        final LineScroll scroll = new LineScroll(LINES);

        scroll.setRow(-1, 3);
        scroll.setRow(LINES, 3);
        assertFalse(scroll.isMapped());

        scroll.setRow(2, 5);
        assertRows(scroll, 0, 1, 5, 3, 4, 5, 6, 7);
        assertTrue(scroll.isMapped());

        scroll.rows(0, LINES, 100, 1);
        assertRows(scroll, 100, 101, 102, 103, 104, 105, 106, 107);
    }

    /**
     * Clearing restores the identity, no offset, no camera line and a table not mapped.
     */
    @Test
    void testClear()
    {
        final LineScroll scroll = new LineScroll(LINES);
        scroll.setCameraY(3);
        scroll.fill(3, LINES + 3, 4);
        scroll.mirror(3, LINES + 3, 7);

        scroll.clear();

        assertEquals(0, scroll.getCameraY());
        assertFalse(scroll.isMapped());
        assertOffsets(scroll, 0, 0, 0, 0, 0, 0, 0, 0);
        assertRows(scroll, 0, 1, 2, 3, 4, 5, 6, 7);
    }

    /**
     * With a camera line the lines given, source lines included, are world lines.
     */
    @Test
    void testCamera()
    {
        final LineScroll scroll = new LineScroll(LINES);
        scroll.setCameraY(50);

        scroll.fill(52, 54, 3);
        scroll.set(57, 6);
        scroll.set(7, 8);
        assertEquals(50, scroll.getCameraY());
        assertOffsets(scroll, 0, 0, 3, 3, 0, 0, 0, 6);

        scroll.mirror(54, 58, 54);
        assertRows(scroll, 0, 1, 2, 3, 3, 2, 1, 0);

        scroll.setRow(52, 50);
        assertEquals(0, scroll.getRow(2));
    }

    /**
     * A wave and strips written with a camera line are placed from their world line.
     */
    @Test
    void testCameraWave()
    {
        final LineScroll plain = new LineScroll(LINES);
        final LineScroll scroll = new LineScroll(LINES);
        scroll.setCameraY(50);

        plain.wave(2, LINES, 4.0, 8.0, 0.0, 1);
        scroll.wave(52, 58, 4.0, 8.0, 0.0, 1);

        assertArrayEquals(offsetsOf(plain), offsetsOf(scroll));
    }

    /**
     * A line outside the frame is refused when an offset or a row is read.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        -1, LINES
    })
    void testOutside(int line)
    {
        final LineScroll scroll = new LineScroll(LINES);

        assertThrows(IndexOutOfBoundsException.class, () -> scroll.getOffset(line));
        assertThrows(IndexOutOfBoundsException.class, () -> scroll.getRow(line));
    }

    /**
     * Writing the tables of a frame allocates nothing.
     */
    @Test
    void testAllocation()
    {
        final LineScroll scroll = new LineScroll(STRIP_LINES);
        final int[] sum = new int[1];

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < ITERATIONS; i++)
            {
                scroll.clear();
                scroll.wave(0, 8, 4.0, 8.0, i, 2);
                scroll.steps(8, STRIP_LINES, STRIP_HEIGHT, STRIPS, STRIP_AMPLITUDE, i);
                scroll.fill(2, 4, 1);
                scroll.mirror(10, STRIP_LINES, 10);
                sum[0] += scroll.getOffset(3) + scroll.getRow(12);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, "Allocated " + allocated + " bytes");
    }

    /**
     * Strips written with a camera line are placed from their world line, with the same strip of each line.
     */
    @Test
    void testCameraSteps()
    {
        final LineScroll plain = new LineScroll(STRIP_LINES);
        final LineScroll scroll = new LineScroll(STRIP_LINES);
        scroll.setCameraY(50);

        plain.steps(0, STRIP_LINES, STRIP_HEIGHT, STRIPS, STRIP_AMPLITUDE, 5);
        scroll.steps(50, 50 + STRIP_LINES, STRIP_HEIGHT, STRIPS, STRIP_AMPLITUDE, 5);

        assertArrayEquals(offsetsOf(plain), offsetsOf(scroll));
    }

    /**
     * Strips starting above the frame keep their place: the first line of the frame is in the strip it would be in if
     * the lines above it were drawn.
     */
    @Test
    void testStepsAbove()
    {
        final LineScroll whole = new LineScroll(STRIP_LINES);
        final LineScroll shifted = new LineScroll(STRIP_LINES);

        whole.steps(0, STRIP_LINES, STRIP_HEIGHT, STRIPS, STRIP_AMPLITUDE, 4);
        shifted.steps(-6, STRIP_LINES, STRIP_HEIGHT, STRIPS, STRIP_AMPLITUDE, 4);

        final int[] expected = offsetsOf(whole);
        final int[] actual = offsetsOf(shifted);
        for (int line = 0; line < STRIP_LINES - 6; line++)
        {
            assertEquals(expected[line + 6], actual[line], "Line " + line);
        }
    }

    /**
     * Source rows written with a camera line are world lines: the lines and the lines they show are both placed.
     */
    @Test
    void testCameraRows()
    {
        final LineScroll scroll = new LineScroll(LINES);
        scroll.setCameraY(50);

        scroll.rows(52, 56, 50, 1);

        assertRows(scroll, 0, 1, 0, 1, 2, 3, 6, 7);
        assertTrue(scroll.isMapped());
    }

    /**
     * Source rows computed beyond the range of an {@code int} stay at the end of that range.
     */
    @Test
    void testRowsSaturate()
    {
        final LineScroll low = new LineScroll(LINES);
        low.rows(-4, LINES, Integer.MIN_VALUE, -5);
        final LineScroll high = new LineScroll(LINES);
        high.rows(-4, LINES, Integer.MAX_VALUE, Integer.MAX_VALUE);

        assertEquals(Integer.MIN_VALUE, low.getRow(0));
        assertEquals(Integer.MAX_VALUE, high.getRow(0));
        assertEquals(Integer.MAX_VALUE, high.getRow(LINES - 1));
    }

    /**
     * A wavelength so small that the position of a line over it is not a finite number gives no offset.
     */
    @Test
    void testWaveTooShort()
    {
        final LineScroll scroll = marked();

        scroll.wave(0, LINES, 4.0, Double.MIN_VALUE, 1.0, 1);

        assertOffsets(scroll, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    /**
     * Writing raw offsets and source rows allocates nothing.
     */
    @Test
    void testAllocationRaw()
    {
        final LineScroll scroll = new LineScroll(STRIP_LINES);
        final int[] sum = new int[1];

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < ITERATIONS; i++)
            {
                scroll.clear();
                scroll.setCameraY(i);
                scroll.set(i + 1, 2);
                scroll.rows(i + 2, i + 8, i, 2);
                scroll.setRow(i + 9, i + 3);
                sum[0] += scroll.getOffset(1) + scroll.getRow(9);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, "Allocated " + allocated + " bytes");
    }

    /**
     * Rendering adds one line-scroll stage after the layer given, whose table shows on each line its source row
     * shifted by its offset: a start of minus the offset in whole pixels and a step of one pixel; an offset too large
     * for a start is kept at the end of its range, and missing commands are refused.
     */
    @Test
    void testRender()
    {
        final LineScroll scroll = new LineScroll(LINES);
        final CommandBuffer commands = new CommandBuffer(64, LINES, 1);
        final RenderStage stage = new RenderStage();
        scroll.set(1, 3);
        scroll.set(2, -5);
        scroll.set(3, Integer.MAX_VALUE);
        scroll.set(4, Integer.MIN_VALUE);
        scroll.mirror(5, LINES, 5);

        scroll.render(commands, 2);

        assertEquals(1, commands.getStageCount());
        commands.readStage(0, stage);
        assertEquals(StageKind.LINE_SCROLL, stage.getKind());
        assertEquals(2, stage.getLayer());
        final LineTable table = stage.getLineTable();
        assertEquals(LINES, table.getLineCount());
        assertEquals(0, table.getStart(0));
        assertEquals(-3 * LineTable.ONE, table.getStart(1));
        assertEquals(5 * LineTable.ONE, table.getStart(2));
        assertEquals(Integer.MIN_VALUE, table.getStart(3));
        assertEquals(Integer.MAX_VALUE, table.getStart(4));
        for (int line = 0; line < LINES; line++)
        {
            assertEquals(scroll.getRow(line), table.getSourceRow(line), "Row of line " + line);
            assertEquals(LineTable.ONE, table.getStep(line), "Step of line " + line);
        }
        assertEquals(4, table.getSourceRow(5));
        assertThrows(IllegalArgumentException.class, () -> scroll.render(null, 0));
    }

    /**
     * Writing the tables and rendering them at each frame allocate nothing.
     */
    @Test
    void testRenderAllocation()
    {
        final LineScroll scroll = new LineScroll(LINES);
        final CommandBuffer commands = new CommandBuffer(64, LINES, 1);

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 1000; i++)
            {
                commands.clear();
                scroll.clear();
                scroll.fill(0, LINES, i % 7);
                scroll.render(commands, 0);
            }
        }, 1024L);

        assertTrue(allocated < 1024L, () -> "Allocated bytes: " + allocated);
    }
}
