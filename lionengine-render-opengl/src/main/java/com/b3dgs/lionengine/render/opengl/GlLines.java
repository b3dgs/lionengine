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
package com.b3dgs.lionengine.render.opengl;

import com.b3dgs.lionengine.render.LineTable;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.RenderStage;
import com.b3dgs.lionengine.render.WrapMode;

/**
 * Lines of a line table cut into strips a GPU draws exactly (ADR-0256, ADR-0260, REQ-FLOOR-002, REQ-FLOOR-003,
 * REQ-RASTER-002): the entries given a line table and the line-scroll stages, for the OpenGL renderer.
 *
 * <p>
 * The pixel {@code x} of a line shows the column {@code floor((start + x * step) / LineTable.ONE)} of its source row,
 * taken modulo the width of its source or kept inside it. A strip is a run of pixels of one line of the frame along
 * which that column grows by the step, or stays the same: a rectangle of one pixel row whose texture coordinate is
 * interpolated from its left edge to its right edge. A line is cut where its walk passes an end of its source, where
 * it enters or leaves the clamped parts, and where its texels leave the texture; the parts that show no texel give no
 * strip. The texture coordinate of a strip is computed here from the same whole numbers as the CPU renderer.
 * </p>
 *
 * <p>
 * A GPU interpolates a texture coordinate and finds its texel with a limited precision, so no pixel center may read
 * a coordinate close to the edge of its texel (ADR-0260). Each strip is shifted by its own part of a texel, the one
 * that centers the positions of its pixels in their texels: a strip of one texel, and a strip whose step is a whole
 * number of texels (every line of a line scroll shifted by whole pixels), so reads the centers of its texels, half a
 * texel from their edges. A strip whose step has a part of a texel ends where the positions of its pixels would
 * spread over more than a texel less twice a guard, so that each of its pixel centers reads at least the guard away
 * from the edges of its texel. The guard is {@value #GUARD_ADDRESS} positions (1/512 of a texel, the rounding of a
 * texel address kept on 8 bits under the texel), plus one position per {@value #GUARD_TEXELS} texels of the largest
 * value the interpolation handles: the width of the texture, or the texels the walk covers from the left edge of the
 * frame to the right end of the line, sixteen times what a computation in single precision loses of it. A plane so
 * takes about one strip more per 300 pixels in a frame and a texture a few hundred pixels wide, more in wider ones.
 * </p>
 *
 * <p>
 * An entry lies as in the CPU renderer: its left and top edges are those of its viewport plus its position rounded
 * down, and its lines and columns outside its viewport clipped to the frame give no strip. The lines of the frame
 * beyond the table of a line scroll, when the commands were made for a lower frame, give none either. Nothing is
 * allocated. Thread: the runtime thread.
 * </p>
 */
final class GlLines
{
    /** One pixel of a position. */
    private static final long ONE = LineTable.ONE;
    /** Half of a value: the center of a texel, and of a spread. */
    private static final double HALF = 0.5;
    /** Mask of the part of a texel of a position. */
    private static final long FRACTION = ONE - 1;
    /** Guard for the texel address of a GPU, in positions: 1/512 of a texel. */
    private static final long GUARD_ADDRESS = 8;
    /** Texels of the largest interpolated value per position of guard. */
    private static final long GUARD_TEXELS = 256;

    /**
     * Returns a quotient rounded up.
     *
     * @param value The value.
     * @param divisor The divisor (positive).
     * @return The smallest whole number not under the quotient.
     */
    private static long ceilDiv(long value, long divisor)
    {
        return -Math.floorDiv(-value, divisor);
    }

    /**
     * Tells whether a line-scroll stage changes a line of its viewport clipped to the frame.
     *
     * @param stage The stage.
     * @param frameWidth The logical frame width in pixels.
     * @param frameHeight The logical frame height in pixels.
     * @return {@code true} if a line shows another line, or itself shifted or walked with another step.
     */
    static boolean isChanging(RenderStage stage, int frameWidth, int frameHeight)
    {
        final LineTable table = stage.getLineTable();
        final int top = Math.max(stage.getViewportY(), 0);
        final long lines = Math.min(frameHeight, table.getLineCount());
        final int bottom = (int) Math.min((long) stage.getViewportY() + stage.getViewportHeight(), lines);
        final long right = Math.min((long) stage.getViewportX() + stage.getViewportWidth(), frameWidth);
        boolean changing = false;
        for (int y = top; y < bottom && !changing && Math.max(stage.getViewportX(), 0) < right; y++)
        {
            changing = isChanged(table, y, Math.clamp(table.getSourceRow(y), top, bottom - 1));
        }
        return changing;
    }

    /**
     * Tells whether a line of a line scroll changes.
     *
     * @param table The table.
     * @param y The line of the frame.
     * @param row The line it shows, kept inside the viewport.
     * @return {@code true} if it shows another line, or itself shifted or walked with another step.
     */
    private static boolean isChanged(LineTable table, int y, int row)
    {
        return row != y || table.getStep(y) != ONE || Math.floorDiv(table.getStart(y), ONE) != 0;
    }

    /** Receiver of the strips of the lines being cut. */
    private GlStrips strips;
    /** Line of the frame being cut. */
    private int line;
    /** Row of the texture the line shows. */
    private int row;
    /** Column of the frame of the pixel {@code 0} of the walk. */
    private long origin;
    /** Position of the walk at the pixel {@code 0}. */
    private long start;
    /** Step of the walk from a pixel to the next. */
    private long step;
    /** First position of the source of the line. */
    private long low;
    /** Position after the last one of the source of the line. */
    private long high;
    /** Column of the texture of the position {@code 0}. */
    private long shift;
    /** Width of the texture in texels. */
    private long textureWidth;

    /**
     * Creates the cutter.
     */
    GlLines()
    {
        super();
    }

    /**
     * Cuts an entry given a line table into strips.
     *
     * @param command The entry.
     * @param width The width of its texture in texels.
     * @param height The height of its texture in texels.
     * @param frameWidth The logical frame width in pixels.
     * @param frameHeight The logical frame height in pixels.
     * @param receiver The receiver of the strips.
     */
    void entry(RenderCommand command, int width, int height, int frameWidth, int frameHeight, GlStrips receiver)
    {
        strips = receiver;
        final LineTable table = command.getLineTable();
        final int viewportX = command.getViewportX();
        final int viewportY = command.getViewportY();
        origin = (long) viewportX + (int) Math.floor(command.getX());
        final long top = (long) viewportY + (int) Math.floor(command.getY());
        final long first = Math.max(origin, Math.max(viewportX, 0));
        final long end = Math.min(origin + command.getLineWidth(),
                                  Math.min((long) viewportX + command.getViewportWidth(), frameWidth));
        final long clipTop = Math.max(viewportY, 0);
        final long clipBottom = Math.min((long) viewportY + command.getViewportHeight(), frameHeight);
        final int from = Math.clamp(clipTop - top, 0, table.getLineCount());
        final int to = Math.clamp(clipBottom - top, 0, table.getLineCount());
        low = 0;
        high = command.getSourceWidth() * ONE;
        shift = command.getSourceX();
        textureWidth = width;
        final boolean repeated = command.getLineWrap() == WrapMode.REPEAT;
        for (int i = from; i < to && first < end; i++)
        {
            final long textureRow = (long) command.getSourceY() + table.getSourceRow(i);
            final boolean inside = table.getSourceRow(i) >= 0 && table.getSourceRow(i) < command.getSourceHeight();
            if (inside && textureRow >= 0 && textureRow < height)
            {
                line = (int) (top + i);
                row = (int) textureRow;
                start = table.getStart(i);
                step = table.getStep(i);
                cut(first - origin, end - origin, repeated);
            }
        }
        strips = null;
    }

    /**
     * Cuts the lines of a line-scroll stage that change into strips of the frame drawn so far.
     *
     * <p>
     * With a guard band (ADR-0452), the frame is the target drawn on, wider than the logical frame by the guard on each
     * side, and the walk of a line starts at the column {@code guard} of the target, the column {@code 0} of the
     * logical frame: a line shifted by whole pixels is cut as without guard.
     * </p>
     *
     * @param stage The stage.
     * @param guard The columns of the guard band on each side of the logical frame, {@code 0} for none.
     * @param frameWidth The width of the target drawn on in pixels.
     * @param frameHeight The height of the target drawn on in pixels.
     * @param receiver The receiver of the strips: their texture is the frame before the stage.
     */
    void scroll(RenderStage stage, int guard, int frameWidth, int frameHeight, GlStrips receiver)
    {
        strips = receiver;
        final LineTable table = stage.getLineTable();
        final int left = Math.max(stage.getViewportX(), 0);
        final int top = Math.max(stage.getViewportY(), 0);
        final int right = (int) Math.min((long) stage.getViewportX() + stage.getViewportWidth(), frameWidth);
        final long lines = Math.min(frameHeight, table.getLineCount());
        final int bottom = (int) Math.min((long) stage.getViewportY() + stage.getViewportHeight(), lines);
        origin = guard;
        low = (long) (left - guard) * ONE;
        high = (long) (right - guard) * ONE;
        shift = guard;
        textureWidth = frameWidth;
        for (int y = top; y < bottom && left < right; y++)
        {
            line = y;
            row = Math.clamp(table.getSourceRow(y), top, bottom - 1);
            start = table.getStart(y);
            step = table.getStep(y);
            if (isChanged(table, y, row))
            {
                cut((long) left - guard, (long) right - guard, false);
            }
        }
        strips = null;
    }

    /**
     * Cuts the pixels of the line read into strips.
     *
     * @param first The first pixel of the walk drawn.
     * @param end The pixel after the last one drawn.
     * @param repeated {@code true} to take the positions modulo the source, {@code false} to keep them inside it.
     */
    private void cut(long first, long end, boolean repeated)
    {
        if (step == 0)
        {
            still(first, end, repeated);
        }
        else if (repeated)
        {
            repeat(first, end);
        }
        else
        {
            clamp(first, end);
        }
    }

    /**
     * Cuts a line whose walk does not move: one strip of one texel.
     *
     * @param first The first pixel drawn.
     * @param end The pixel after the last one drawn.
     * @param repeated {@code true} to take the position modulo the source, {@code false} to keep it inside it.
     */
    private void still(long first, long end, boolean repeated)
    {
        final long size = high - low;
        final long position = repeated ? low + Math.floorMod(start - low, size) : Math.clamp(start, low, high - 1);
        flat(first, end, Math.floorDiv(position, ONE));
    }

    /**
     * Cuts a repeated line where its walk passes an end of its source.
     *
     * @param first The first pixel drawn.
     * @param end The pixel after the last one drawn.
     */
    private void repeat(long first, long end)
    {
        final long size = high - low;
        long pixel = first;
        while (pixel < end)
        {
            final long position = low + Math.floorMod(start + pixel * step - low, size);
            final long count = step > 0 ? ceilDiv(high - position, step) : Math.floorDiv(position - low, -step) + 1;
            final long next = Math.min(pixel + count, end);
            walk(pixel, next, position);
            pixel = next;
        }
    }

    /**
     * Cuts a clamped line into the part before its source, the part inside it and the part after it.
     *
     * @param first The first pixel drawn.
     * @param end The pixel after the last one drawn.
     */
    private void clamp(long first, long end)
    {
        final long enter;
        final long leave;
        if (step > 0)
        {
            enter = Math.clamp(ceilDiv(low - start, step), first, end);
            leave = Math.clamp(ceilDiv(high - start, step), enter, end);
            flat(first, enter, Math.floorDiv(low, ONE));
            flat(leave, end, Math.floorDiv(high, ONE) - 1);
        }
        else
        {
            enter = Math.clamp(Math.floorDiv(start - high, -step) + 1, first, end);
            leave = Math.clamp(Math.floorDiv(start - low, -step) + 1, enter, end);
            flat(first, enter, Math.floorDiv(high, ONE) - 1);
            flat(leave, end, Math.floorDiv(low, ONE));
        }
        if (enter < leave)
        {
            walk(enter, leave, start + enter * step);
        }
    }

    /**
     * Gives the strip of pixels that show one column of the source, if that column is in the texture.
     *
     * @param first The first pixel.
     * @param end The pixel after the last one.
     * @param column The column of the source.
     */
    private void flat(long first, long end, long column)
    {
        final long texel = column + shift;
        if (first < end && texel >= 0 && texel < textureWidth)
        {
            strips.strip(line, (int) (origin + first), (int) (origin + end), texel + HALF, texel + HALF, row);
        }
    }

    /**
     * Gives the strips of pixels whose positions follow each other inside the source, cut to those whose texel is in
     * the texture.
     *
     * @param first The first pixel.
     * @param end The pixel after the last one.
     * @param position The position of the first pixel, inside the source.
     */
    private void walk(long first, long end, long position)
    {
        final long visibleLow = -shift * ONE;
        final long visibleHigh = (textureWidth - shift) * ONE;
        final long skipped;
        final long kept;
        if (step > 0)
        {
            skipped = Math.max(ceilDiv(visibleLow - position, step), 0);
            kept = Math.min(ceilDiv(visibleHigh - position, step), end - first);
        }
        else
        {
            skipped = Math.max(Math.floorDiv(position - visibleHigh, -step) + 1, 0);
            kept = Math.min(Math.floorDiv(position - visibleLow, -step) + 1, end - first);
        }
        if (skipped < kept)
        {
            centered(first + skipped, first + kept, position + skipped * step);
        }
    }

    /**
     * Gives the strips of the pixels of a walk, each strip as long as the positions of its pixels spread, inside
     * their texels, over no more than a texel less twice the guard. A walk by whole texels is one strip.
     *
     * @param first The first pixel.
     * @param end The pixel after the last one.
     * @param position The position of the first pixel.
     */
    private void centered(long first, long end, long position)
    {
        final long spread = (step & FRACTION) == 0 ? ONE : ONE - 2 * guard(origin + end);
        long run = first;
        long entered = position;
        long least = position & FRACTION;
        long most = least;
        long current = position;
        for (long pixel = first + 1; pixel < end && spread < ONE; pixel++)
        {
            current += step;
            final long part = current & FRACTION;
            if (Math.max(most, part) - Math.min(least, part) > spread)
            {
                run(run, pixel, entered, least + most);
                run = pixel;
                entered = current;
                least = part;
                most = part;
            }
            else
            {
                least = Math.min(least, part);
                most = Math.max(most, part);
            }
        }
        run(run, end, entered, least + most);
    }

    /**
     * Returns the guard of the strips of the line read, which ends at a column of the frame.
     *
     * @param right The column of the frame after the last pixel of the walk.
     * @return The smallest distance of a coordinate read to the edges of its texel, in positions, at most half a
     *         texel.
     */
    private long guard(long right)
    {
        final long texels = Math.max(textureWidth, Math.abs(step) * right / ONE);
        return Math.min(GUARD_ADDRESS + ceilDiv(texels, GUARD_TEXELS), ONE / 2);
    }

    /**
     * Gives a run of pixels of a walk as one strip, shifted so that the positions of its pixels are centered in their
     * texels. One pixel reads the center of its texel: its step, which may be far larger than its source, is then not
     * interpolated over.
     *
     * @param first The first pixel.
     * @param end The pixel after the last one.
     * @param position The position of the first pixel.
     * @param parts The smallest and the largest part of a texel of the positions of the run, added.
     */
    private void run(long first, long end, long position, long parts)
    {
        if (end - first == 1)
        {
            flat(first, end, Math.floorDiv(position, ONE));
        }
        else
        {
            final double from = (position + (ONE - parts) * HALF - step * HALF) / ONE + shift;
            final double to = from + (end - first) * step / (double) ONE;
            strips.strip(line, (int) (origin + first), (int) (origin + end), from, to, row);
        }
    }
}
