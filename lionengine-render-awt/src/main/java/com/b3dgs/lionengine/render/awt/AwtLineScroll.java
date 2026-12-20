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
package com.b3dgs.lionengine.render.awt;

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.Arrays;

import com.b3dgs.lionengine.render.LineTable;
import com.b3dgs.lionengine.render.RenderStage;

/**
 * Line scroll of the AWT renderer: the lines of the logical frame drawn so far, each replaced inside the viewport of
 * its stage by a line of the frame walked by its row of a line table (ADR-0245, ADR-0256, ADR-0259, REQ-RASTER-002,
 * REQ-FLOOR-003).
 *
 * <p>
 * With {@code [left, right) x [top, bottom)} the viewport of the stage clipped to the frame and {@code s} the frame
 * before the stage, the pixel {@code (x, y)} becomes {@code s(clamp(floor((start + x * step) / LineTable.ONE), left,
 * right - 1), clamp(row, top, bottom - 1))}, with the row, the start and the step of the line {@code y} of the table:
 * the edge pixel of a line is repeated and nothing is read outside the viewport. With a guard band (ADR-0452), the
 * frame is the image drawn on, wider than the logical frame by the guard on each side, and the walk of a line starts
 * at the column of the logical frame: the pixel {@code x} of the image reads {@code floor((start + (x - guard) *
 * step) / LineTable.ONE) + guard}, so that a line shifted by whole pixels is the same as without guard. The lines
 * of the frame beyond the table, when the commands were made for a lower frame, are left out of the viewport.
 * </p>
 *
 * <p>
 * A line walked with a step of {@link LineTable#ONE} is shifted by {@code floor(start / ONE)} pixels, whatever the
 * fraction of its start: the line scroll of the raster effects. When it shows itself it is moved in place: one copy
 * of the part that stays and the fill of the columns uncovered; a line left as it is costs nothing. A line walked with
 * another step is first copied aside. When a line shows another line, the lines of the viewport are copied aside
 * once, then each line that changes is written from the copy. The copies go to an array of the caller, of the size
 * of the frame: nothing is allocated. The normals of the frame are not moved (ADR-0245). Runtime thread only.
 * </p>
 */
final class AwtLineScroll
{
    /** Bits of the fraction of a position: {@link LineTable#ONE} is one pixel. */
    private static final int FRACTION_BITS = Integer.numberOfTrailingZeros(LineTable.ONE);

    /** Columns of the guard band on each side of the logical frame, {@code 0} for none (ADR-0452). */
    private int guard;
    /** Logical frame width in pixels. */
    private final int width;
    /** Logical frame height in pixels. */
    private final int height;
    /** Pixels of the logical frame, taken from its image at the first stage. */
    private int[] frame;
    /** Copy of the lines of the viewport of the stage run, or of one of its lines: an array of the caller. */
    private int[] copy;
    /** Left edge of the viewport of the stage run, clipped to the frame. */
    private int left;
    /** Width of the viewport of the stage run, clipped to the frame. */
    private int span;
    /** Top edge of the viewport of the stage run, clipped to the frame. */
    private int top;
    /** Bottom edge of the viewport of the stage run, clipped to the frame, excluded. */
    private int bottom;

    /**
     * Creates the line scroll of a logical frame.
     *
     * @param width The logical frame width in pixels.
     * @param height The logical frame height in pixels.
     */
    AwtLineScroll(int width, int height)
    {
        this.width = width;
        this.height = height;
    }

    /**
     * Sets the guard band of the frame drawn on (ADR-0452): the column of the image where the column {@code 0} of the
     * logical frame is, where the walks of the lines start.
     *
     * @param columns The columns of the band on each side, {@code 0} for none.
     */
    void setGuard(int columns)
    {
        guard = columns;
    }

    /**
     * Runs a line-scroll stage on the frame drawn so far.
     *
     * @param stage The stage.
     * @param image The image of the logical frame.
     * @param scratch An array of at least one value per pixel of the logical frame, written by the stage: the copy
     *            of the lines it reads.
     */
    void run(RenderStage stage, BufferedImage image, int[] scratch)
    {
        copy = scratch;
        if (frame == null)
        {
            frame = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
        }
        left = Math.max(stage.getViewportX(), 0);
        top = Math.max(stage.getViewportY(), 0);
        final LineTable table = stage.getLineTable();
        final long lines = Math.min(height, table.getLineCount());
        bottom = (int) Math.min((long) stage.getViewportY() + stage.getViewportHeight(), lines);
        span = (int) Math.min((long) stage.getViewportX() + stage.getViewportWidth(), width) - left;
        if (span > 0 && top < bottom)
        {
            if (isMapped(table))
            {
                copyViewport();
                for (int y = top; y < bottom; y++)
                {
                    runFromCopy(table, y);
                }
            }
            else
            {
                for (int y = top; y < bottom; y++)
                {
                    runInPlace(table, y);
                }
            }
        }
    }

    /**
     * Returns the line of the viewport a line of the frame shows.
     *
     * @param table The table.
     * @param y The line of the frame.
     * @return The line it shows, kept inside the viewport.
     */
    private int row(LineTable table, int y)
    {
        return Math.clamp(table.getSourceRow(y), top, bottom - 1);
    }

    /**
     * Tells whether a line of the viewport shows another line.
     *
     * @param table The table.
     * @return {@code true} if the lines must be copied aside before any is written.
     */
    private boolean isMapped(LineTable table)
    {
        boolean mapped = false;
        for (int y = top; y < bottom && !mapped; y++)
        {
            mapped = table.getSourceRow(y) != y && row(table, y) != y;
        }
        return mapped;
    }

    /**
     * Copies the lines of the viewport aside: in one copy when the viewport has the width of the frame.
     */
    private void copyViewport()
    {
        final int size = span * (bottom - top);
        if (span == width)
        {
            System.arraycopy(frame, top * width, copy, 0, size);
        }
        else
        {
            for (int y = top; y < bottom; y++)
            {
                System.arraycopy(frame, y * width + left, copy, (y - top) * span, span);
            }
        }
    }

    /**
     * Writes one line of the viewport from the copy of its lines: any line but one that shows itself unchanged.
     *
     * @param table The table.
     * @param y The line of the frame.
     */
    private void runFromCopy(LineTable table, int y)
    {
        final int start = table.getStart(y);
        final int step = table.getStep(y);
        final int from = (row(table, y) - top) * span;
        final int offset = -(start >> FRACTION_BITS);
        if (step != LineTable.ONE)
        {
            walk(copy, from, y, start, step);
        }
        else if (offset != 0 || from != (y - top) * span)
        {
            shift(copy, from, y, offset);
        }
    }

    /**
     * Writes one line of the viewport that shows itself: moved in place when its step is one pixel, left as it is
     * without shift, walked from a copy of the line otherwise.
     *
     * @param table The table.
     * @param y The line of the frame.
     */
    private void runInPlace(LineTable table, int y)
    {
        final int start = table.getStart(y);
        final int step = table.getStep(y);
        final int offset = -(start >> FRACTION_BITS);
        if (step != LineTable.ONE)
        {
            System.arraycopy(frame, y * width + left, copy, 0, span);
            walk(copy, 0, y, start, step);
        }
        else if (offset > 0)
        {
            moveRight(y * width + left, Math.min(offset, span));
        }
        else if (offset < 0)
        {
            moveLeft(y * width + left, Math.min(-offset, span));
        }
    }

    /**
     * Moves a line of the frame to the right, in place: one copy of the part that stays, then its first pixel
     * repeated over the columns uncovered. The first pixel itself stays where it is.
     *
     * @param start The index of the pixel of the left edge of the viewport in the line.
     * @param offset The shift in pixels, from {@code 1} to the width of the viewport.
     */
    private void moveRight(int start, int offset)
    {
        final int[] pixels = frame;
        final int first = pixels[start];
        System.arraycopy(pixels, start, pixels, start + offset, span - offset);
        for (int i = start + 1; i < start + offset; i++)
        {
            pixels[i] = first;
        }
    }

    /**
     * Moves a line of the frame to the left, in place: one copy of the part that stays, then its last pixel repeated
     * over the columns uncovered. The last pixel itself stays where it is.
     *
     * @param start The index of the pixel of the left edge of the viewport in the line.
     * @param offset The shift in pixels, from {@code 1} to the width of the viewport.
     */
    private void moveLeft(int start, int offset)
    {
        final int[] pixels = frame;
        final int end = start + span - 1;
        final int last = pixels[end];
        System.arraycopy(pixels, start + offset, pixels, start, span - offset);
        for (int i = end - offset + 1; i < end; i++)
        {
            pixels[i] = last;
        }
    }

    /**
     * Writes a line as a source line shifted by whole pixels: one copy of the part that stays, the columns uncovered
     * filled with the edge pixel of the source line.
     *
     * @param source The copy of the lines of the viewport.
     * @param from The index of the pixel of the left edge of the viewport in the source line.
     * @param y The line of the frame written.
     * @param offset The shift in pixels, positive to the right.
     */
    private void shift(int[] source, int from, int y, int offset)
    {
        final int target = y * width + left;
        final int first = source[from];
        final int last = source[from + span - 1];
        if (offset >= span)
        {
            Arrays.fill(frame, target, target + span, first);
        }
        else if (offset <= -span)
        {
            Arrays.fill(frame, target, target + span, last);
        }
        else if (offset >= 0)
        {
            System.arraycopy(source, from, frame, target + offset, span - offset);
            Arrays.fill(frame, target, target + offset, first);
        }
        else
        {
            System.arraycopy(source, from - offset, frame, target, span + offset);
            Arrays.fill(frame, target + span + offset, target + span, last);
        }
    }

    /**
     * Writes a line walked along a source line: each pixel the source pixel at its position, kept inside the viewport.
     *
     * @param source The pixels of the source line, copied aside.
     * @param from The index of the pixel of the left edge of the viewport in the source line.
     * @param y The line of the frame written.
     * @param start The position of the column {@code 0} of the frame.
     * @param step The step from a pixel to the next.
     */
    private void walk(int[] source, int from, int y, int start, int step)
    {
        final int target = y * width + left;
        long walked = start + (long) (left - guard) * step;
        for (int i = 0; i < span; i++)
        {
            final int column = Math.clamp((walked >> FRACTION_BITS) + guard, left, left + span - 1);
            frame[target + i] = source[from + column - left];
            walked += step;
        }
    }
}
