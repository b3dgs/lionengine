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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.LineTable;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.RenderStage;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.render.WrapMode;

/**
 * Tests of {@link GlLines}: the strips it cuts the lines of a line table into show, at each pixel center, the texel
 * of the exact walk, each pixel once, at the margin the renderer relies on (the center of a texel for a strip of one
 * texel or walked by whole texels, the guard otherwise), also when the texture coordinates are rounded to single
 * precision and interpolated as a GPU does (ADR-0256, ADR-0260, REQ-FLOOR-002, REQ-FLOOR-003, REQ-RASTER-002).
 */
final class GlLinesTest implements GlStrips
{
    /** Logical frame width. */
    private static final int WIDTH = 96;
    /** Logical frame height. */
    private static final int HEIGHT = 40;
    /** One pixel of a position or of a step. */
    private static final int ONE = LineTable.ONE;
    /** No texel shown at a pixel. */
    private static final long NONE = -1L;
    /** Smallest guard of an interpolated strip, in positions: 1/512 of a texel. */
    private static final int GUARD = 8;
    /** Smallest distance of the coordinate a pixel center reads to the edges of its texel, in texels. */
    private static final double MARGIN = (double) GUARD / ONE;
    /** Part of the margin kept for the rounding of the computation of a strip in {@code double}. */
    private static final double MARGIN_KEPT = 0.999;
    /** Starts and steps of the lines of a table, taken in turn. */
    private static final int[][] WALKS =
    {
        {
            0, ONE
        },
        {
            0, ONE / 2
        },
        {
            -3 * ONE - 1, ONE
        },
        {
            5, 1365
        },
        {
            7000 * ONE + ONE / 2, -ONE
        },
        {
            123, 3 * ONE + 77
        },
        {
            ONE / 3, 0
        },
        {
            -9 * ONE, -5 * ONE - 3
        },
        {
            Integer.MAX_VALUE, Integer.MAX_VALUE
        },
        {
            Integer.MIN_VALUE, Integer.MIN_VALUE
        },
        {
            40 * ONE, -ONE / 7
        },
        {
            -1, 1
        }
    };

    /**
     * Creates a table of lines read by the walks of the tests, over rows in and around a source.
     *
     * @param lines The number of lines.
     * @param rows The number of rows of the source.
     * @return The table.
     */
    private static LineTable table(int lines, int rows)
    {
        final LineTable table = new LineTable(lines);
        for (int line = 0; line < lines; line++)
        {
            final int[] walk = WALKS[line % WALKS.length];
            table.set(line, line * 7 % (rows + 2) - 1, walk[0], walk[1]);
        }
        return table;
    }

    /** Texel each pixel of the frame shows by the strips received: column, then row, {@link #NONE} for none. */
    private final long[] shown = new long[WIDTH * HEIGHT * 2];
    /** Texture coordinate each pixel center reads, in texels. */
    private final double[] read = new double[WIDTH * HEIGHT];
    /** Whether each pixel was given by a strip of one texel. */
    private final boolean[] flat = new boolean[WIDTH * HEIGHT];
    /** Number of strips received. */
    private int count;
    /** Width of the texture the strips are rounded for, in texels; {@code 0} to keep them in {@code double}. */
    private int rounded;
    /** Commands of a test. */
    private final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 8);
    /** Entry read. */
    private final RenderCommand command = new RenderCommand();
    /** Stage read. */
    private final RenderStage stage = new RenderStage();
    /** Cutter under test. */
    private final GlLines lines = new GlLines();

    /**
     * Records a strip: the texel each of its pixel centers reads, by the interpolation of its texture coordinate from
     * its left edge to its right edge, in {@code double} or as a GPU does in single precision.
     */
    @Override
    public void strip(int line, int left, int right, double from, double to, int row)
    {
        count++;
        assertTrue(left < right && left >= 0 && right <= WIDTH && line >= 0 && line < HEIGHT, "Strip outside");
        for (int x = left; x < right; x++)
        {
            final double weight = (x + 0.5 - left) / (right - left);
            double coordinate = from + (to - from) * weight;
            if (rounded > 0)
            {
                final float s0 = (float) (from / rounded);
                final float s1 = (float) (to / rounded);
                coordinate = (double) (s0 * (1.0F - (float) weight) + s1 * (float) weight) * rounded;
            }
            final int pixel = line * WIDTH + x;
            assertEquals(NONE, shown[pixel * 2], "Pixel drawn twice");
            shown[pixel * 2] = (long) Math.floor(coordinate);
            shown[pixel * 2 + 1] = row;
            read[pixel] = coordinate;
            flat[pixel] = Double.compare(from, to) == 0;
        }
    }

    /**
     * Forgets the strips received.
     */
    private void reset()
    {
        Arrays.fill(shown, NONE);
        count = 0;
    }

    /**
     * Checks the strips of the entry read against the rule of the strips (perspective-floor.md): at each pixel of the
     * frame the texel of the exact walk, or none, and a coordinate read at least the margin away from the edges of its
     * texel.
     *
     * @param textureWidth The width of its texture.
     * @param textureHeight The height of its texture.
     * @return The number of pixels the entry draws.
     */
    private int assertEntry(int textureWidth, int textureHeight)
    {
        final LineTable table = command.getLineTable();
        final long left = command.getViewportX() + (long) Math.floor(command.getX());
        final long top = command.getViewportY() + (long) Math.floor(command.getY());
        int drawn = 0;
        for (int i = 0; i < WIDTH * HEIGHT; i++)
        {
            final long x = i % WIDTH - left;
            final long y = i / WIDTH - top;
            final boolean clipped = i % WIDTH < command.getViewportX()
                                    || i % WIDTH >= command.getViewportX() + (long) command.getViewportWidth()
                                    || i / WIDTH < command.getViewportY()
                                    || i / WIDTH >= command.getViewportY() + (long) command.getViewportHeight();
            long column = NONE;
            long row = NONE;
            boolean whole = false;
            if (!clipped && x >= 0 && x < command.getLineWidth() && y >= 0 && y < table.getLineCount())
            {
                final long position = Math.floorDiv(table.getStart((int) y) + x * table.getStep((int) y), (long) ONE);
                whole = table.getStep((int) y) % ONE == 0;
                final long sourceWidth = command.getSourceWidth();
                final long wrapped = command.getLineWrap() == WrapMode.REPEAT ? Math.floorMod(position, sourceWidth)
                                                                              : Math.clamp(position, 0L, sourceWidth - 1L);
                column = command.getSourceX() + wrapped;
                row = (long) command.getSourceY() + table.getSourceRow((int) y);
                final boolean inRows = table.getSourceRow((int) y) >= 0
                                       && table.getSourceRow((int) y) < command.getSourceHeight();
                if (!inRows || column < 0 || column >= textureWidth || row < 0 || row >= textureHeight)
                {
                    column = NONE;
                    row = NONE;
                }
            }
            final int pixel = i;
            assertEquals(column, shown[i * 2], () -> "Column at " + pixel % WIDTH + ", " + pixel / WIDTH);
            assertEquals(column == NONE ? NONE : row, shown[i * 2 + 1], () -> "Row at " + pixel);
            if (column != NONE)
            {
                drawn++;
                final double inside = read[i] - Math.floor(read[i]);
                assertTrue(rounded > 0 || inside >= MARGIN * MARGIN_KEPT && inside <= 1.0 - MARGIN * MARGIN_KEPT,
                           () -> "Margin at " + pixel + ": " + inside);
                // A strip of one texel, and a line walked by whole texels, read the centers of their texels.
                final boolean centered = rounded > 0 || !flat[i] && !whole || Math.abs(inside - 0.5) < 1.0E-9;
                assertTrue(centered, () -> "Center of a texel not read at " + pixel + ": " + inside);
            }
        }
        return drawn;
    }

    /**
     * Adds the entries of the tests: repeated and clamped, inside the frame and across its edges, in a viewport, their
     * source rectangle inside its texture, beyond it on both sides, and outside it.
     *
     * @param texture The texture handle given to the entries.
     * @return The number of entries.
     */
    private int entries(int texture)
    {
        commands.clear();
        commands.add(texture, 2, 1, 7, 5).position(5.0F, 3.0F).lines(table(24, 5), 60, WrapMode.REPEAT);
        commands.add(texture, 2, 1, 7, 5).position(5.0F, 3.0F).lines(table(24, 5), 60, WrapMode.CLAMP);
        commands.add(texture, 0, 0, 12, 8).position(-20.5F, -3.25F).lines(table(60, 8), 300, WrapMode.REPEAT);
        commands.add(texture, -3, -2, 20, 12).position(2.0F, 1.0F).lines(table(36, 12), 90, WrapMode.REPEAT);
        commands.add(texture, -3, -2, 20, 12).position(2.0F, 1.0F).lines(table(36, 12), 90, WrapMode.CLAMP);
        commands.add(texture, 30, 0, 4, 4).position(0.0F, 0.0F).lines(table(12, 4), 50, WrapMode.REPEAT);
        commands.add(texture, 11, 7, 1, 1).position(1.0F, 1.0F).lines(table(12, 1), 50, WrapMode.CLAMP);
        commands.setViewport(new Viewport(10, 6, 50, 20));
        commands.add(texture, 2, 1, 7, 5).position(-4.75F, -2.5F).lines(table(40, 5), 80, WrapMode.REPEAT);
        commands.setViewport(new Viewport(-8, 30, 30, 30));
        commands.add(texture, 2, 1, 7, 5).position(0.0F, 0.0F).lines(table(40, 5), Integer.MAX_VALUE, WrapMode.CLAMP);
        commands.resetViewport();
        commands.add(texture, 2, 1, 7, 5).position(-2.0E9F, 3.0F).lines(table(24, 5), Integer.MAX_VALUE, WrapMode.REPEAT);
        return commands.size();
    }

    /**
     * The strips of an entry show the texel of the exact walk at each pixel, each pixel once, and read it at least
     * the smallest guard away from the edges of the texel, at its center when the line is walked by whole texels.
     */
    @Test
    void testEntryStrips()
    {
        final int entries = entries(1);
        int drawn = 0;
        for (int rank = 0; rank < entries; rank++)
        {
            commands.read(rank, command);
            reset();
            lines.entry(command, 12, 8, WIDTH, HEIGHT, this);
            drawn += assertEntry(12, 8);
        }

        assertTrue(drawn > 4000, "Pixels drawn: " + drawn);
    }

    /**
     * Rounded to single precision and interpolated as a GPU does, the strips of an entry still show the texel of the
     * exact walk, in a texture up to 512 texels wide.
     */
    @Test
    void testEntryStripsInSinglePrecision()
    {
        final int[] widths =
        {
            12, 64, 256, 512
        };
        for (final int width : widths)
        {
            commands.clear();
            final LineTable table = new LineTable(HEIGHT);
            for (int line = 0; line < HEIGHT; line++)
            {
                final double scale = 0.3 + line * 0.11;
                table.set(line, line % 8, (int) (line * 7919L * ONE % ((long) width * ONE)), (int) Math.round(ONE / scale));
            }
            commands.add(1, 0, 0, width, 8).lines(table, WIDTH, WrapMode.REPEAT);
            commands.add(1, width / 4, 0, width / 2, 8).lines(table, WIDTH, WrapMode.CLAMP);
            for (int rank = 0; rank < commands.size(); rank++)
            {
                commands.read(rank, command);
                reset();
                rounded = width;
                lines.entry(command, width, 8, WIDTH, HEIGHT, this);

                assertEquals(WIDTH * HEIGHT, assertEntry(width, 8));
                rounded = 0;
            }
        }
    }

    /**
     * The strips of a line scroll show, at each pixel of the lines that change, the pixel of the frame the rule
     * names, each pixel once; the lines that do not change give no strip.
     */
    @Test
    void testScrollStrips()
    {
        final LineTable table = new LineTable(HEIGHT + 2);
        for (int y = 0; y < HEIGHT; y++)
        {
            final int[] walk = WALKS[y % WALKS.length];
            table.set(y, y % 5 == 0 ? HEIGHT - 1 - y : y, y % 3 == 0 ? (y % 9 - 4) * ONE + y : walk[0], y % 3 == 0 ? ONE : walk[1]);
        }
        table.set(7, 7, ONE - 1, ONE);
        table.set(8, 8, 0, ONE);
        final Viewport[] viewports =
        {
            new Viewport(0, 0, WIDTH, HEIGHT), new Viewport(9, 4, 60, 25), new Viewport(-20, -5, 50, 20),
            new Viewport(WIDTH - 10, HEIGHT - 6, 40, 40), new Viewport(WIDTH, 0, 5, 5)
        };
        int strips = 0;
        for (final Viewport viewport : viewports)
        {
            strips += assertScroll(commands, table, viewport);
        }

        assertTrue(strips > 100, "Strips: " + strips);
    }

    /**
     * A line scroll whose table has fewer lines than the frame of the renderer, as commands made for a lower frame
     * hold, changes the lines of its table only: the lines of the frame beyond it give no strip, and a line that
     * shows a line beyond the table shows its last line.
     */
    @Test
    void testScrollShorterTable()
    {
        final int shorter = 25;
        final LineTable table = new LineTable(shorter);
        for (int y = 0; y < shorter; y++)
        {
            table.set(y, y % 4 == 0 ? HEIGHT - 1 - y : y, (y % 7 - 3) * ONE, y % 5 == 0 ? ONE / 2 : ONE);
        }
        for (int y = 0; y < shorter; y++)
        {
            assertTrue(table.getSourceRow(y) < HEIGHT);
        }

        final CommandBuffer lower = new CommandBuffer(WIDTH, shorter, 2);

        final int strips = assertScroll(lower, table, new Viewport(0, 0, WIDTH, HEIGHT))
                           + assertScroll(lower, table, new Viewport(12, 20, 40, 30));

        assertTrue(strips > 30, "Strips: " + strips);
    }

    /**
     * Cuts a line scroll in a viewport and checks its strips against the rule.
     *
     * @param buffer The commands the stage is added to, made for a frame of the width of the frame of the tests.
     * @param table The table of the stage.
     * @param viewport The viewport of the stage.
     * @return The number of strips.
     */
    private int assertScroll(CommandBuffer buffer, LineTable table, Viewport viewport)
    {
        buffer.clear();
        buffer.setViewport(viewport);
        buffer.lineScroll(0, table);
        buffer.readStage(0, stage);
        buffer.resetViewport();
        reset();
        lines.scroll(stage, 0, WIDTH, HEIGHT, this);
        final int strips = count;
        final int left = Math.max(viewport.x(), 0);
        final int top = Math.max(viewport.y(), 0);
        final int right = Math.min(viewport.x() + viewport.width(), WIDTH);
        final int bottom = Math.min(Math.min(viewport.y() + viewport.height(), HEIGHT), table.getLineCount());
        boolean changing = false;
        for (int i = 0; i < WIDTH * HEIGHT; i++)
        {
            final int x = i % WIDTH;
            final int y = i / WIDTH;
            long column = NONE;
            long row = NONE;
            if (x >= left && x < right && y >= top && y < bottom)
            {
                row = Math.clamp(table.getSourceRow(y), top, bottom - 1);
                final long position = Math.floorDiv(table.getStart(y) + (long) x * table.getStep(y), (long) ONE);
                final boolean same = row == y && table.getStep(y) == ONE && Math.floorDiv(table.getStart(y), ONE) == 0;
                column = same ? NONE : Math.clamp(position, left, right - 1);
                row = same ? NONE : row;
                changing = changing || !same;
            }
            final int pixel = i;
            assertEquals(column, shown[i * 2], () -> "Column at " + pixel % WIDTH + ", " + pixel / WIDTH);
            assertEquals(row, shown[i * 2 + 1], () -> "Row at " + pixel % WIDTH + ", " + pixel / WIDTH);
        }
        assertEquals(Boolean.valueOf(changing), Boolean.valueOf(GlLines.isChanging(stage, WIDTH, HEIGHT)));
        return strips;
    }

    /**
     * The edges of a clamped walk, forward and backward, of a still line and of a viewport: a clamped line walked
     * backward enters and leaves its source at the pixels of the rule, a line that does not move outside its source
     * shows its nearest end, a column of the source just beyond its texture gives no strip, and an entry gives no
     * strip left of its viewport.
     */
    @Test
    void testEntryEdges()
    {
        final LineTable table = new LineTable(6);
        table.set(0, 0, 20 * ONE + 7, -ONE);
        table.set(1, 1, 30 * ONE, -3 * ONE - 5);
        table.set(2, 2, -5 * ONE, 0);
        table.set(3, 3, 900 * ONE, 0);
        table.set(4, 0, 0, ONE);
        table.set(5, 1, 3 * ONE, ONE / 4);
        commands.clear();
        commands.add(1, 2, 0, 9, 4).position(1.0F, 1.0F).lines(table, 70, WrapMode.CLAMP);
        commands.add(1, 6, 0, 7, 4).position(3.0F, 9.0F).lines(table, 70, WrapMode.CLAMP);
        commands.setViewport(new Viewport(20, 16, 40, 10));
        commands.add(1, 0, 0, 12, 4).position(-9.0F, 1.0F).lines(table, 70, WrapMode.REPEAT);
        commands.add(1, 0, 0, 12, 4).position(-9.0F, 1.0F).lines(table, 70, WrapMode.CLAMP);
        commands.resetViewport();
        int drawn = 0;
        for (int rank = 0; rank < commands.size(); rank++)
        {
            commands.read(rank, command);
            reset();
            lines.entry(command, 12, 8, WIDTH, HEIGHT, this);
            drawn += assertEntry(12, 8);
        }

        assertTrue(drawn > 800, "Pixels drawn: " + drawn);
    }

    /**
     * A strip of one pixel reads the center of its texel: rounded to single precision and interpolated as a GPU
     * does, a line whose step is the largest a table holds, which passes an end of its source at every pixel, still
     * shows the texel of the exact walk.
     */
    @Test
    void testHugeStepsInSinglePrecision()
    {
        final LineTable table = new LineTable(4);
        table.set(0, 0, Integer.MAX_VALUE, Integer.MAX_VALUE);
        table.set(1, 1, Integer.MIN_VALUE, Integer.MIN_VALUE);
        table.set(2, 2, 3, 7 * ONE - 1);
        table.set(3, 3, 5 * ONE, -(1 << 30));
        commands.clear();
        commands.add(1, 2, 1, 7, 5).position(0.0F, 2.0F).lines(table, WIDTH, WrapMode.REPEAT);
        commands.read(0, command);
        reset();
        rounded = 12;
        lines.entry(command, 12, 8, WIDTH, HEIGHT, this);

        assertEquals(4 * WIDTH, assertEntry(12, 8));
        rounded = 0;
    }

    /**
     * A line scroll whose table shows each line as it is, also from a start under one pixel, changes nothing and
     * gives no strip.
     */
    @Test
    void testScrollUnchanged()
    {
        final LineTable table = new LineTable(HEIGHT);
        table.set(3, 3, ONE - 1, ONE);
        commands.lineScroll(0, table);
        commands.readStage(0, stage);
        reset();

        lines.scroll(stage, 0, WIDTH, HEIGHT, this);

        assertEquals(0, count);
        assertFalse(GlLines.isChanging(stage, WIDTH, HEIGHT));
    }

    /**
     * A strip ends where the positions of its pixels would spread, inside their texels, over more than a texel less
     * twice the guard: a line magnified so that each pixel moves by 43 positions, in a texture 12 texels wide, whose
     * guard is 9 positions, keeps its first 95 pixels in one strip (their positions spread over 4,042 positions of
     * the 4,078 allowed) and gives the next one, at 4,085, a strip of its own; each coordinate is then read at least
     * 9 positions from the edges of its texel.
     */
    @Test
    void testGuard()
    {
        final int guard = GUARD + 1;
        final LineTable table = new LineTable(2);
        table.set(0, 0, 0, 43);
        table.set(1, 1, ONE - 1, -43);
        commands.clear();
        commands.add(1, 0, 0, 12, 8).lines(table, WIDTH, WrapMode.REPEAT);
        commands.read(0, command);
        reset();

        lines.entry(command, 12, 8, WIDTH, HEIGHT, this);

        assertEquals(4, count);
        assertEquals(2 * WIDTH, assertEntry(12, 8));
        for (int pixel = 0; pixel < 2 * WIDTH; pixel++)
        {
            final double inside = read[pixel] - Math.floor(read[pixel]);
            final int at = pixel;
            assertTrue(inside >= guard * MARGIN_KEPT / ONE && inside <= 1.0 - guard * MARGIN_KEPT / ONE,
                       () -> "Guard at " + at + ": " + inside);
        }
        assertTrue(flat[WIDTH - 1]);
        assertFalse(flat[WIDTH - 2]);
    }

    /**
     * A plane is cut into few strips: one per line, one each time its walk passes the end of its image, and one where
     * the positions of the pixels of a strip would spread too near the edges of their texels. The plane of the budget
     * (96 rows over a frame 640 pixels wide, an image 256 texels wide, scales from one half to two) takes far less
     * than one batch of the sprite pass, at any scroll.
     */
    @Test
    void testPlaneStripCount()
    {
        final int rows = 96;
        final int frameWidth = 640;
        final int imageWidth = 256;
        final LineTable table = new LineTable(rows);
        final CommandBuffer frame = new CommandBuffer(frameWidth, 360, 2);
        final GlStrips counter = (line, left, right, from, to, row) -> count++;
        int most = 0;
        for (int scroll = 0; scroll < 40; scroll++)
        {
            int walks = 0;
            for (int line = 0; line < rows; line++)
            {
                final int step = (int) Math.round(ONE / (0.5 + 1.5 * (line + 0.5) / rows));
                final int start = (int) Math.floorMod(scroll * 977L * step, (long) imageWidth * ONE);
                table.set(line, line, start, step);
                walks += 1 + (int) ((start + (long) (frameWidth - 1) * step) / ((long) imageWidth * ONE));
            }
            frame.clear();
            frame.add(1, 0, 0, imageWidth, rows).lines(table, frameWidth, WrapMode.REPEAT);
            frame.read(0, command);
            count = 0;

            lines.entry(command, imageWidth, rows, frameWidth, 360, counter);

            final int strips = count;
            final int least = walks;
            assertTrue(strips >= least, () -> "Strips: " + strips + " for " + least);
            most = Math.max(most, strips);
        }

        assertTrue(most <= 440, "Strips of a plane: " + most);
    }

    /**
     * Cutting entries and stages into strips allocates nothing.
     */
    @Test
    void testAllocatesNothing()
    {
        final int entries = entries(1);
        final LineTable table = table(HEIGHT, HEIGHT);
        commands.lineScroll(0, table);
        commands.readStage(0, stage);
        final GlStrips counter = (line, left, right, from, to, row) -> count++;
        final Runnable round = () ->
        {
            for (int rank = 0; rank < entries; rank++)
            {
                commands.read(rank, command);
                lines.entry(command, 12, 8, WIDTH, HEIGHT, counter);
            }
            lines.scroll(stage, 0, WIDTH, HEIGHT, counter);
        };
        for (int i = 0; i < 200; i++)
        {
            round.run();
        }

        final long allocated = AllocationMeasure.steadyState(round, 1024L);

        assertTrue(allocated < 1024L, () -> "Allocated bytes: " + allocated);
        assertTrue(count > 0);
    }

    /**
     * An entry without line table is refused, and gives no strip.
     */
    @Test
    void testEntryWithoutTable()
    {
        commands.clear();
        commands.add(1, 0, 0, 4, 4);
        commands.read(0, command);

        assertThrows(IllegalArgumentException.class, () -> lines.entry(command, 12, 8, WIDTH, HEIGHT, this));
    }
}
