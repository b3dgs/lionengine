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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.LineTable;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.RenderStage;
import com.b3dgs.lionengine.render.WrapMode;

/**
 * Tests of the precision {@link GlLines} leaves to a GPU: with texture coordinates rounded to single precision and
 * interpolated in single precision by each of the ways a rasterizer may take, every pixel of a plane and of a line
 * scroll still reads the texel of the exact walk, in frames up to 3,840 pixels wide and textures up to 4,096 texels
 * wide (ADR-0260, REQ-FLOOR-002, REQ-RASTER-002).
 *
 * <p>
 * The three ways: the two edges weighted by the place of the pixel center, the left edge plus a part of the
 * difference, and a plane equation, the value extrapolated to the left edge of the frame plus a gradient times the
 * column, which loses the most: its terms grow with the texels a line walks from the left edge of the frame. With a
 * coordinate read half a position from the edge of a texel, as the strips first were, the plane equation picked a
 * neighbouring texel in every texture; a software rasterizer showed it at 640 pixels. Two more ways take the plane
 * equation with four units in the last place of its largest term lost, down and up: more than the loss measured on
 * that rasterizer (3.1 times {@code 2^-24} of the largest term), and what the part of the guard that grows with the
 * walk is for.
 * </p>
 */
final class GlLinesPrecisionTest implements GlStrips
{
    /** One pixel of a position or of a step. */
    private static final int ONE = LineTable.ONE;
    /** Lines of a case. */
    private static final int LINES = 12;
    /** Widest frame of the cases. */
    private static final int WIDEST = 3840;
    /** No texel shown at a pixel. */
    private static final long NONE = -1L;
    /**
     * Ways of interpolating: weights of both edges, the left edge plus a part, a plane equation, and the plane
     * equation less and plus {@link #LOST} units in the last place of its largest term.
     */
    private static final int WAYS = 5;
    /** First way that loses units in the last place: down, the next one up. */
    private static final int LOSSY = 3;
    /** Units in the last place of the largest term a lossy way loses. */
    private static final float LOST = 4.0F;
    /** Frame widths of the cases. */
    private static final int[] FRAMES =
    {
        640, 1280, 1920, WIDEST
    };
    /** Texture widths of the cases. */
    private static final int[] TEXTURES =
    {
        16, 64, 256, 512, 2048, 4096
    };

    /** Texel each pixel of the lines shows by the strips received, {@link #NONE} for none. */
    private final long[] shown = new long[WIDEST * LINES];
    /** Cutter under test. */
    private final GlLines lines = new GlLines();
    /** Entry read. */
    private final RenderCommand command = new RenderCommand();
    /** Stage read. */
    private final RenderStage stage = new RenderStage();
    /** Width of the frame of the case. */
    private int frameWidth;
    /** Width of the texture of the case. */
    private int textureWidth;
    /** Way of interpolating of the case. */
    private int way;
    /** State of the sequence the cases take their walks from. */
    private long sequence = 20261208L;

    /**
     * Creates the test.
     */
    GlLinesPrecisionTest()
    {
        super();
    }

    /**
     * Records the texel each pixel center of a strip reads, its coordinates rounded to single precision for the
     * texture of the case and interpolated in single precision by the way of the case, as a GPU does.
     */
    @Override
    public void strip(int line, int left, int right, double from, double to, int row)
    {
        final float s0 = (float) (from / textureWidth);
        final float s1 = (float) (to / textureWidth);
        final float gradient = (s1 - s0) / (float) (right - left);
        final float origin = s0 - gradient * (float) left;
        for (int x = left; x < right; x++)
        {
            final float weight = ((float) x + 0.5F - (float) left) / (float) (right - left);
            final float coordinate;
            if (way == 0)
            {
                coordinate = s0 * (1.0F - weight) + s1 * weight;
            }
            else if (way == 1)
            {
                coordinate = s0 + weight * (s1 - s0);
            }
            else
            {
                final float walked = gradient * ((float) x + 0.5F);
                final float lost = way < LOSSY ? 0.0F : LOST * Math.ulp(Math.max(Math.abs(origin), Math.abs(walked)));
                coordinate = origin + walked + (way == LOSSY ? -lost : lost);
            }
            assertEquals(NONE, shown[line * WIDEST + x], "Pixel drawn twice");
            shown[line * WIDEST + x] = (long) Math.floor(coordinate * (float) textureWidth);
        }
    }

    /**
     * Returns the next value of a fixed sequence that looks shuffled.
     *
     * @param bound The bound.
     * @return A value from {@code 0} to the bound, excluded.
     */
    private int next(int bound)
    {
        sequence = sequence * 6364136223846793005L + 1442695040888963407L;
        return (int) ((sequence >>> 33) % bound);
    }

    /**
     * Writes the table of a plane: each line at its own scale, from about an eighth to more than seven, forward or
     * backward, from any start.
     *
     * @param table The table.
     * @param sourceWidth The width of the source of the plane.
     */
    private void plane(LineTable table, int sourceWidth)
    {
        for (int line = 0; line < LINES; line++)
        {
            final double scale = 0.135 * Math.pow(55.0, next(1000) / 1000.0);
            final int step = (int) Math.round(ONE / scale) * (next(4) == 0 ? -1 : 1);
            table.set(line, 0, next(sourceWidth) * ONE + next(ONE), step);
        }
    }

    /**
     * Counts the pixels of a plane that do not show the texel of the exact walk.
     *
     * @param table The table of the plane.
     * @param sourceX The left edge of its source in its texture.
     * @param sourceWidth The width of its source.
     * @param wrap The wrap of its walk.
     * @return The number of wrong pixels.
     */
    private int wrong(LineTable table, int sourceX, int sourceWidth, WrapMode wrap)
    {
        int wrong = 0;
        for (int line = 0; line < LINES; line++)
        {
            for (int x = 0; x < frameWidth; x++)
            {
                final long column = Math.floorDiv(table.getStart(line) + (long) x * table.getStep(line), (long) ONE);
                final long wrapped = wrap == WrapMode.REPEAT ? Math.floorMod(column, (long) sourceWidth)
                                                             : Math.clamp(column, 0L, sourceWidth - 1L);
                wrong += shown[line * WIDEST + x] == sourceX + wrapped ? 0 : 1;
            }
        }
        return wrong;
    }

    /**
     * Rounded and interpolated in single precision by each way, the strips of a plane show the texel of the exact
     * walk at every pixel: over the whole of its texture, and from a source at the right end of it, as an image
     * packed in a page, repeated and clamped.
     */
    @Test
    void testPlanes()
    {
        final LineTable table = new LineTable(LINES);
        long pixels = 0;
        for (final int frame : FRAMES)
        {
            frameWidth = frame;
            final CommandBuffer commands = new CommandBuffer(frame, LINES, 4);
            for (final int texture : TEXTURES)
            {
                textureWidth = texture;
                final int packed = Math.min(texture, 256);
                for (way = 0; way < WAYS; way++)
                {
                    plane(table, packed);
                    commands.clear();
                    commands.add(1, 0, 0, texture, 1).lines(table, frame, WrapMode.REPEAT);
                    commands.add(1, texture - packed, 0, packed, 1).lines(table, frame, WrapMode.REPEAT);
                    commands.add(1, texture - packed, 0, packed, 1).lines(table, frame, WrapMode.CLAMP);
                    for (int rank = 0; rank < commands.size(); rank++)
                    {
                        commands.read(rank, command);
                        Arrays.fill(shown, NONE);
                        lines.entry(command, texture, 1, frame, LINES, this);
                        final int wrong = wrong(table,
                                                command.getSourceX(),
                                                command.getSourceWidth(),
                                                command.getLineWrap());
                        final String name = "frame " + frame + ", texture " + texture + ", way " + way + ", entry " + rank;

                        assertEquals(0, wrong, () -> "Wrong texels: " + name);
                        pixels += (long) frame * LINES;
                    }
                }
            }
        }

        assertTrue(pixels > 4_000_000L, "Pixels: " + pixels);
    }

    /**
     * Rounded and interpolated in single precision by each way, the strips of a line scroll show the pixel of the
     * frame the rule names in frames up to 3,840 pixels wide: lines shifted by whole pixels, also from a start just
     * under a whole pixel, lines read by two pixels and backward, and lines walked with a part of a pixel.
     */
    @Test
    void testLineScrolls()
    {
        final int[] steps =
        {
            ONE, ONE, ONE, 2 * ONE, -ONE, ONE / 2, ONE + 1, 3 * ONE - 1, ONE, ONE, ONE / 3, ONE
        };
        long pixels = 0;
        for (final int frame : FRAMES)
        {
            frameWidth = frame;
            textureWidth = frame;
            final CommandBuffer commands = new CommandBuffer(frame, LINES, 4);
            final LineTable table = new LineTable(LINES);
            for (way = 0; way < WAYS; way++)
            {
                for (int line = 0; line < LINES; line++)
                {
                    final int fraction = line % 3 == 0 ? ONE - 1 : next(ONE);
                    table.set(line, line, (next(17) - 8) * ONE + fraction, steps[line]);
                }
                table.set(LINES - 1, 0, -frame * ONE / 2 + ONE - 1, ONE);
                commands.clear();
                commands.lineScroll(0, table);
                commands.readStage(0, stage);
                Arrays.fill(shown, NONE);
                lines.scroll(stage, 0, frame, LINES, this);
                for (int line = 0; line < LINES; line++)
                {
                    final boolean same = line < LINES - 1 && table.getStep(line) == ONE
                                         && Math.floorDiv(table.getStart(line), ONE) == 0;
                    for (int x = 0; x < frame; x++)
                    {
                        final long column = Math.floorDiv(table.getStart(line) + (long) x * table.getStep(line), (long) ONE);
                        final long expected = same ? NONE : Math.clamp(column, 0L, frame - 1L);
                        final int pixel = line * WIDEST + x;
                        final String name = "frame " + frame + ", way " + way + ", line " + line + ", column " + x;

                        assertEquals(expected, shown[pixel], () -> "Wrong pixel: " + name);
                        pixels++;
                    }
                }
            }
        }

        assertTrue(pixels > 200_000L, "Pixels: " + pixels);
    }
}
