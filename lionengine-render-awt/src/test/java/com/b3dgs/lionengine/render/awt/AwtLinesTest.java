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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.LineTable;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.render.WrapMode;

/**
 * Tests of {@link AwtLines} and {@link AwtLineScroll} beyond the line contract: the same colors from the loops of an
 * entry given a line table in a frame with and without normals, for walks cut in long parts and walks kept by a
 * comparison per pixel, forward and backward; the normals it covers in its direct loop and from half its opacity; the
 * count of the entries drawn; and no allocation in steady state, alone and beside entries without line table (ADR-0256,
 * ADR-0259, REQ-FLOOR-002, REQ-FLOOR-003, REQ-RASTER-002, REQ-PERF-001).
 */
final class AwtLinesTest
{
    /** Logical frame width. */
    private static final int WIDTH = 64;
    /** Logical frame height. */
    private static final int HEIGHT = 48;
    /** Side of the image, in texels. */
    private static final int SIZE = 8;
    /** Width of the wide image, whose walks stay many pixels inside it, in texels. */
    private static final int WIDE = 64;
    /** One pixel of a position or of a step of a line table. */
    private static final int ONE = LineTable.ONE;
    /** Mask of the color channels of a pixel. */
    private static final int RGB = 0xFFFFFF;
    /** Color of the frame under the entries. */
    private static final int BACKGROUND = 0xFF406080;
    /** Frames per measured round. */
    private static final int FRAMES = 20;
    /** Frames drawn before the measure, so that the JIT has compiled the drawing. */
    private static final int WARM_UP = 3000;
    /** Bytes tolerated for the measure itself. */
    private static final long ALLOCATION_TOLERANCE = 4096L;

    /**
     * Creates the pixels of the image: a gradient, one texel in five transparent and one in five translucent.
     *
     * @return The pixels.
     */
    private static int[] image()
    {
        final int[] argb = new int[SIZE * SIZE];
        for (int i = 0; i < argb.length; i++)
        {
            final int alpha = i % 5 > 1 ? 0xFF : i % 5 * 0x80;
            argb[i] = alpha << 24 | (i * 3 + 20) << 16 | (255 - i * 2) << 8 | (i * 7 & 0xFF);
        }
        return argb;
    }

    /**
     * Creates the pixels of the wide image: {@link #WIDE} by {@link #SIZE} texels, each of its own color, one in
     * seven transparent, none translucent.
     *
     * @return The pixels.
     */
    private static int[] wide()
    {
        final int[] argb = new int[WIDE * SIZE];
        for (int i = 0; i < argb.length; i++)
        {
            argb[i] = (i % 7 == 2 ? 0 : 0xFF000000) | (i % WIDE * 3 + 10) << 16 | (i / WIDE * 30 + 5) << 8 | (i & 0xFF);
        }
        return argb;
    }

    /**
     * Creates a table of lines read each from its own start with its own step: magnified, reduced, backward, from
     * before the image and by parts of a texel.
     *
     * @param lines The number of lines.
     * @return The table.
     */
    private static LineTable walks(int lines)
    {
        final LineTable table = new LineTable(lines);
        for (int line = 0; line < lines; line++)
        {
            table.set(line, line % SIZE, (line * 977 - 4000) * 13, ONE / 3 + (line % 7 - 2) * ONE / 2);
        }
        return table;
    }

    /** Textures. */
    private final AwtTextures textures = new AwtTextures();
    /** Frame. */
    private final AwtFrame frame = new AwtFrame(WIDTH, HEIGHT, new AwtFilters(WIDTH, HEIGHT), new AwtShapes());
    /** Commands. */
    private final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 16);

    /**
     * Draws the commands.
     *
     * @return The colors of the frame, {@code 0xRRGGBB}.
     */
    private int[] draw()
    {
        frame.draw(commands, textures);
        final int[] pixels = frame.getImage().getRGB(0, 0, WIDTH, HEIGHT, null, 0, WIDTH);
        for (int i = 0; i < pixels.length; i++)
        {
            pixels[i] &= RGB;
        }
        return pixels;
    }

    /**
     * Adds a color under the entries: a texture of one texel given a line table, so that Java2D draws nothing.
     */
    private void background()
    {
        final int texture = textures.create(1, 1, new int[]
        {
            BACKGROUND
        });
        commands.add(texture, 0, 0, 1, 1).lines(new LineTable(HEIGHT), WIDTH, WrapMode.REPEAT);
    }

    /**
     * An entry repeated without tint shows the same colors in a frame without normals and in a frame with normals,
     * where it also covers them: a narrow image, whose walk is kept inside it by a comparison per pixel, and a wide
     * one, whose walk is cut in long parts, forward and backward, with opaque, transparent and translucent texels.
     */
    @Test
    void testSameColorsWithNormals()
    {
        final int narrow = textures.create(SIZE, SIZE, image());
        final int broad = textures.create(WIDE, SIZE, wide());
        final LineTable slow = new LineTable(16);
        for (int line = 0; line < 16; line++)
        {
            slow.set(line, line % SIZE, line * 977 * 13, (line % 2 == 0 ? 1 : -1) * (ONE / 3 + line * 211));
        }
        final int[][] frames = new int[2][];
        for (int drawing = 0; drawing < frames.length; drawing++)
        {
            commands.clear();
            background();
            commands.add(narrow, 0, 0, 1, 1).position(WIDTH - 1.0F, HEIGHT - 1.0F);
            if (drawing == 1)
            {
                commands.normalMap(narrow);
            }
            commands.add(narrow, 0, 0, SIZE, SIZE).position(-3.0F, 2.0F).lines(walks(20), WIDTH + 9, WrapMode.REPEAT);
            commands.add(broad, 0, 0, WIDE, SIZE).position(-5.0F, 24.0F).lines(slow, WIDTH + 9, WrapMode.REPEAT);
            commands.lighting(0, 0xFFFFFF);
            frames[drawing] = draw();
        }

        assertArrayEquals(frames[0], frames[1]);
        assertNotEquals(BACKGROUND & RGB, frames[0][10 * WIDTH + 10]);
        assertNotEquals(BACKGROUND & RGB, frames[0][30 * WIDTH + 10]);
    }

    /**
     * In its direct loop over long parts, an entry given a line table writes no normal where its texels are opaque
     * and keeps the normal under its transparent texels, as the same image drawn as a rectangle: under a light, the
     * two frames are the same.
     */
    @Test
    void testWideCoverWritesNoNormal()
    {
        final int grey = textures.create(1, 1, new int[]
        {
            0xFFC0C0C0
        });
        final int right = textures.create(1, 1, new int[]
        {
            0xFFFF8080
        });
        final int broad = textures.create(WIDE, SIZE, wide());
        final int[][] frames = new int[3][];
        for (int drawing = 0; drawing < frames.length; drawing++)
        {
            commands.clear();
            commands.add(grey, 0, 0, 1, 1).scale(WIDTH, HEIGHT).normalMap(right);
            commands.add(broad, 0, 0, WIDE, SIZE).position(0.0F, 10.0F);
            if (drawing == 1)
            {
                commands.lines(new LineTable(SIZE), WIDE, WrapMode.REPEAT);
            }
            else if (drawing == 2)
            {
                commands.alpha(0.0F);
            }
            commands.lighting(0, 0x202020);
            commands.light(10.5F, 14.5F, 60.0F, 0xFFFFFF, 1.0F);
            frames[drawing] = draw();
        }

        assertArrayEquals(frames[0], frames[1]);
        assertNotEquals(frames[2][12 * WIDTH + 40], frames[1][12 * WIDTH + 40]);
        assertEquals(frames[2][10 * WIDTH + 2], frames[1][10 * WIDTH + 2]);
    }

    /**
     * An entry given a line table covers the normal under a pixel from half its opacity: a texel alpha times the
     * opacity of the entry of {@code 127.5} or more, as an entry drawn as a rectangle.
     */
    @Test
    void testNormalsFromHalf()
    {
        final int grey = textures.create(1, 1, new int[]
        {
            0xFFC0C0C0
        });
        final int right = textures.create(1, 1, new int[]
        {
            0xFFFF8080
        });
        final int cover = textures.create(4, 1, new int[]
        {
            0x7FFFFFFF, 0x80FFFFFF, 0xFFFFFFFF, 0xFEFFFFFF
        });
        final float[] alphas =
        {
            1.0F, 0.5F
        };
        final boolean[][] covered =
        {
            {
                false, true, true, true
            },
            {
                false, false, true, false
            }
        };
        for (int i = 0; i < alphas.length; i++)
        {
            commands.clear();
            commands.add(grey, 0, 0, 1, 1).scale(WIDTH, HEIGHT).normalMap(right);
            commands.add(cover, 0, 0, 4, 1)
                    .position(20.0F, 10.0F)
                    .alpha(alphas[i])
                    .lines(new LineTable(1), 4, WrapMode.CLAMP);
            commands.lighting(0, 0x000000);
            commands.light(10.5F, 10.5F, 40.0F, 0xFFFFFF, 1.0F);
            final int[] pixels = draw();
            for (int texel = 0; texel < covered[i].length; texel++)
            {
                final int column = texel;
                final int pixel = pixels[10 * WIDTH + 20 + texel];
                assertEquals(Boolean.valueOf(covered[i][texel]), Boolean.valueOf(pixel != 0), () -> "Texel " + column);
            }
        }
    }

    /**
     * An entry given a line table whose texture is alive counts among the entries drawn; one whose texture was
     * released does not.
     */
    @Test
    void testDrawnCount()
    {
        final int texture = textures.create(SIZE, SIZE, image());
        final int released = textures.create(SIZE, SIZE, image());
        background();
        commands.add(texture, 0, 0, SIZE, SIZE).lines(walks(4), 20, WrapMode.CLAMP);
        commands.add(released, 0, 0, SIZE, SIZE).lines(walks(4), 20, WrapMode.CLAMP);
        textures.release(released);

        draw();

        assertEquals(2, frame.getDrawn());
    }

    /**
     * Commands made for a frame lower than the one of the renderer: a line scroll whose table has the lines of those
     * commands moves them, and leaves the lines of the frame under them as drawn.
     */
    @Test
    void testLineScrollOfLowerCommands()
    {
        final int texture = textures.create(SIZE, SIZE, image());
        final CommandBuffer lower = new CommandBuffer(WIDTH, HEIGHT / 2, 4);
        final LineTable table = new LineTable(HEIGHT / 2);
        final int[][] frames = new int[2][];
        for (int drawing = 0; drawing < frames.length; drawing++)
        {
            lower.clear();
            lower.setViewport(new Viewport(0, 0, WIDTH, HEIGHT));
            lower.add(texture, 0, 0, SIZE, SIZE).lines(walks(HEIGHT), WIDTH, WrapMode.REPEAT);
            if (drawing == 1)
            {
                table.set(2, 2, -5 * ONE, ONE);
                table.set(3, 7, 0, ONE);
                lower.lineScroll(0, table);
            }
            frame.draw(lower, textures);
            frames[drawing] = frame.getImage().getRGB(0, 0, WIDTH, HEIGHT, null, 0, WIDTH);
        }

        for (int i = 0; i < WIDTH * HEIGHT; i++)
        {
            final int x = i % WIDTH;
            final int y = i / WIDTH;
            final int row = y == 3 ? 7 : y;
            final int column = y == 2 ? Math.max(x - 5, 0) : x;
            assertEquals(frames[0][row * WIDTH + column], frames[1][i], "Pixel " + x + ", " + y);
        }
    }

    /**
     * Frames of entries given a line table and of line-scroll stages allocate nothing in steady state, while their
     * tables are rewritten: the fast loop, the general loop with a tint, an opacity, each blend mode and a clamped
     * walk, a source rectangle beyond its texture, and stages that move lines in place, walk them with a step and
     * show other lines, over the frame and over a viewport.
     */
    @Test
    void testAllocatesNothing()
    {
        final int texture = textures.create(SIZE, SIZE, image());
        final LineTable plane = walks(30);
        final LineTable scroll = new LineTable(HEIGHT);
        final LineTable rows = new LineTable(HEIGHT);
        background();
        commands.add(texture, 0, 0, SIZE, SIZE).position(-2.0F, 1.0F).lines(plane, WIDTH, WrapMode.REPEAT);
        commands.add(texture, -2, -1, SIZE + 4, SIZE).position(5.0F, 12.0F).lines(plane, 40, WrapMode.REPEAT);
        final BlendMode[] modes = BlendMode.values();
        for (int i = 0; i < modes.length; i++)
        {
            commands.add(texture, 0, 0, SIZE, SIZE)
                    .position(4.0F + i * 6, 6.0F)
                    .tint(0xC0FF8040)
                    .alpha(0.75F)
                    .blend(modes[i])
                    .layer(1)
                    .lines(plane, 30, i == 0 ? WrapMode.CLAMP : WrapMode.REPEAT);
        }
        commands.lineScroll(0, scroll);
        commands.lineScroll(1, rows);
        commands.setViewport(new Viewport(8, 6, 40, 30));
        commands.lineScroll(1, scroll);
        commands.lineScroll(1, rows);
        commands.resetViewport();
        final Runnable frames = () ->
        {
            for (int i = 0; i < FRAMES; i++)
            {
                for (int y = 0; y < HEIGHT; y++)
                {
                    plane.set(y % 30, (y + i) % SIZE, (i * 131 + y) * 257, ONE / 2 + y * 97);
                    scroll.set(y, y, ((y + i) % 9 - 4) * ONE, y % 3 == 0 ? ONE + i : ONE);
                    rows.set(y, (y * 7 + i) % HEIGHT, (y % 5 - 2) * ONE, y % 4 == 0 ? ONE - 9 : ONE);
                }
                frame.draw(commands, textures);
            }
        };
        for (int i = 0; i < WARM_UP / FRAMES; i++)
        {
            frames.run();
        }

        final long allocated = AllocationMeasure.steadyState(frames, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }

    /**
     * A frame that mixes entries without line table with entries given a line table and line-scroll stages allocates
     * nothing in steady state either: the lines leave the drawing of the other entries as it was.
     */
    @Test
    void testMixedFrameAllocatesNothing()
    {
        final int texture = textures.create(SIZE, SIZE, image());
        final int broad = textures.create(WIDE, SIZE, wide());
        final LineTable plane = walks(12);
        final LineTable scroll = new LineTable(HEIGHT);
        for (int i = 0; i < 40; i++)
        {
            commands.add(texture, 0, 0, SIZE, SIZE).position(i % 7 * SIZE, i % 5 * SIZE);
            if (i % 9 == 0)
            {
                commands.lines(plane, 30, WrapMode.REPEAT);
            }
        }
        commands.add(broad, 0, 0, WIDE, SIZE).position(0.0F, 30.0F).layer(1).lines(plane, WIDTH, WrapMode.REPEAT);
        commands.lineScroll(0, scroll);
        final Runnable frames = () ->
        {
            for (int i = 0; i < FRAMES; i++)
            {
                scroll.set(i, HEIGHT - 1 - i, (i % 5 - 2) * ONE, i % 3 == 0 ? ONE / 2 : ONE);
                frame.draw(commands, textures);
            }
        };
        for (int i = 0; i < WARM_UP / FRAMES; i++)
        {
            frames.run();
        }

        final long allocated = AllocationMeasure.steadyState(frames, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }
}
