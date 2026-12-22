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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

/**
 * Contract suite of the line table and its two sources: the pixels of an entry drawn through a line table, the plane
 * of the perspective floor, and those of a line-scroll stage (ADR-0245, ADR-0256, ADR-0259, REQ-FLOOR-002,
 * REQ-FLOOR-003, REQ-RASTER-002).
 *
 * <p>
 * Published in the {@code render-api} test JAR, beside {@link RenderBackendContract} and {@link RasterBackendContract}:
 * every backend binds it by extending this class and creating a backend ready to present frames of {@link #WIDTH} by
 * {@link #HEIGHT} pixels on a surface of the same size. Each case presents its frame on every binding. The pixels are
 * checked through the capture of the logical frame when the backend draws them ({@link #isDrawn()}): against values
 * computed in the case from the rule it states, and the whole frame against {@link LineReference}, exactly for an
 * opaque texel of an untinted entry at full opacity and for a line scroll, and within {@link #getTolerance()} units per
 * channel for a translucent texel, a tint, an alpha or a blend mode.
 * </p>
 *
 * <p>
 * The image of the suite has {@value #IMAGE_WIDTH} by {@value #IMAGE_HEIGHT} texels, each of its own color, a few of
 * them transparent, so that a frame tells which texel each pixel shows. It is a rectangle inside a larger texture
 * whose other texels have one foreign color: a pixel that shows a texel outside the source rectangle fails its case.
 * The scene of the line scroll gives each pixel of the frame its own color in the same way.
 * </p>
 *
 * @since 11.0.0
 */
public abstract class LineBackendContract
{
    /** Logical frame width of the suite. */
    protected static final int WIDTH = 64;
    /** Logical frame height of the suite. */
    protected static final int HEIGHT = 48;
    /** Width of the image of the suite, in texels. */
    private static final int IMAGE_WIDTH = 7;
    /** Height of the image of the suite, in texels. */
    private static final int IMAGE_HEIGHT = 5;
    /** Texels of the image of the suite. */
    private static final int TEXELS = IMAGE_WIDTH * IMAGE_HEIGHT;
    /** Width of the texture that holds the image, in texels. */
    private static final int TEXTURE_WIDTH = 12;
    /** Height of the texture that holds the image, in texels. */
    private static final int TEXTURE_HEIGHT = 8;
    /** Left edge of the image in its texture. */
    private static final int IMAGE_X = 2;
    /** Top edge of the image in its texture. */
    private static final int IMAGE_Y = 1;
    /** Color of the texels of the texture outside the image. */
    private static final int FOREIGN = 0xFFFF00FF;
    /** Mask of the color channels of a pixel. */
    private static final int RGB = 0xFFFFFF;
    /** Alpha of an opaque pixel. */
    private static final int OPAQUE = 0xFF000000;
    /** Color of the frame under the entries. */
    private static final int BACKGROUND = 0xFF406080;
    /** Color step from a texel of the image to the next one: no channel overflows over its texels. */
    private static final int TEXEL_STEP = 0x030507;
    /** One texel in this many is transparent. */
    private static final int TRANSPARENT_EVERY = 9;
    /** Rank of the transparent texel among those. */
    private static final int TRANSPARENT_AT = 4;
    /** One pixel of a position or of a step of a line table. */
    private static final int ONE = LineTable.ONE;
    /** Red of the scene of the line scroll per column. */
    private static final int SCENE_RED = 4;
    /** Green of the scene of the line scroll per row. */
    private static final int SCENE_GREEN = 5;
    /** Blue of the scene of the line scroll. */
    private static final int SCENE_BLUE = 0x55;
    /** Color of a mark drawn with the scene, moved by a line scroll of its layer. */
    private static final int MARK = 0xFFFFFFFF;
    /** Color of a mark drawn over a line scroll, unmoved. */
    private static final int OVERLAY = 0xFF00FF00;
    /** Grey of the entries of the lighting cases. */
    private static final int GREY = 0xFFC0C0C0;
    /** Texel of a normal map pointing to the right. */
    private static final int NORMAL_RIGHT = 0xFFFF8080;
    /** Texel of a normal map pointing to the left. */
    private static final int NORMAL_LEFT = 0xFF008080;
    /** Ambient light of the lighting cases. */
    private static final int AMBIENT = 0x404040;
    /** Offsets of the lines of the line-scroll cases, in pixels, taken in turn. */
    private static final int[] OFFSETS =
    {
        0, 1, -1, 5, -5, 63, 64, 65, -63, -64, -200, 200, 17, -30, 0, 2
    };
    /** Modes of the formula case, one per row of cells. */
    private static final BlendMode[] MODES =
    {
        BlendMode.NORMAL, BlendMode.ADDITIVE, BlendMode.MULTIPLY
    };
    /** Tint of each column of cells of the formula case; the last column is clamped. */
    private static final int[] TINTS =
    {
        CommandBuffer.NO_TINT, 0xFF80C040, 0x80FFFFFF, 0xC0FFA060, CommandBuffer.NO_TINT, CommandBuffer.NO_TINT
    };
    /** Alpha of each column of cells of the formula case: the fifth column is faded without tint. */
    private static final float[] ALPHAS =
    {
        1.0F, 1.0F, 1.0F, 0.5F, 0.5F, 1.0F
    };
    /** Texels of the texture of the formula case: opaque, then more and more transparent. */
    private static final int[] FORMULA_TEXELS =
    {
        0xFF112233, 0xC0E0A060, 0x80405060, 0x40FFFFFF
    };
    /** Side of a cell of the formula case, in pixels. */
    private static final int CELL = 10;
    /** Width of the wide image, whose walks stay many pixels inside it, in texels. */
    private static final int WIDE_WIDTH = 96;
    /** Height of the wide image, in texels. */
    private static final int WIDE_HEIGHT = 4;
    /** Columns of the guard band of the cases of the guard (ADR-0452). */
    private static final int GUARD = 4;
    /** Red step from a column of the wide scene of the guard to the next: no channel overflows over its columns. */
    private static final int GUARD_RED = 3;

    /** Backend of the case. */
    private RenderBackend backend;
    /** Texture store of the backend. */
    private TextureStore store;
    /** Reference drawing of the frames of the case. */
    private LineReference reference;
    /** Commands of the case. */
    private CommandBuffer commands;
    /** Texture that holds the image of the suite. */
    private int sheet;

    /**
     * Creates a backend ready to present frames of {@link #WIDTH} by {@link #HEIGHT} pixels on a surface of the same
     * size, without output filter.
     *
     * @return The backend.
     */
    protected abstract RenderBackend createBackend();

    /**
     * Tells whether the frames the backend captures are the pixels its render commands drew. A binding that records
     * its commands, or runs over a fake graphics library, returns {@code false}: the suite presents its frames, and
     * the checks of the pixels are then reported as skipped.
     *
     * @return {@code true} by default.
     */
    protected boolean isDrawn()
    {
        return true;
    }

    /**
     * Returns the largest difference per channel of a pixel drawn from a translucent texel, with a tint, an alpha or a
     * blend mode other than {@link BlendMode#NORMAL} (ADR-0196).
     *
     * @return {@code 0} by default, for a CPU backend; a GPU backend returns {@code 2}.
     */
    protected int getTolerance()
    {
        return 0;
    }

    /**
     * Tells whether a texel of the image of the suite is transparent.
     *
     * @param texel The index of the texel.
     * @return {@code true} if it is.
     */
    private static boolean isTransparent(int texel)
    {
        return texel % TRANSPARENT_EVERY == TRANSPARENT_AT;
    }

    /**
     * Returns the color of a texel of the image of the suite.
     *
     * @param texel The index of the texel.
     * @return Its color, {@code 0xRRGGBB}.
     */
    private static int color(int texel)
    {
        return (texel + 1) * TEXEL_STEP;
    }

    /**
     * Creates the pixels of the texture that holds the image of the suite.
     *
     * @return The pixels: the image at {@link #IMAGE_X}, {@link #IMAGE_Y}, the foreign color around it.
     */
    private static int[] sheet()
    {
        final int[] argb = new int[TEXTURE_WIDTH * TEXTURE_HEIGHT];
        Arrays.fill(argb, FOREIGN);
        for (int texel = 0; texel < TEXELS; texel++)
        {
            final int index = (IMAGE_Y + texel / IMAGE_WIDTH) * TEXTURE_WIDTH + IMAGE_X + texel % IMAGE_WIDTH;
            argb[index] = isTransparent(texel) ? color(texel) : OPAQUE | color(texel);
        }
        return argb;
    }

    /**
     * Returns the color of a pixel of the scene of the line scroll.
     *
     * @param x The column of the pixel.
     * @param y The row of the pixel.
     * @return Its color, {@code 0xRRGGBB}.
     */
    private static int scene(int x, int y)
    {
        return x * SCENE_RED << 16 | y * SCENE_GREEN << 8 | SCENE_BLUE;
    }

    /**
     * Returns the color of a pixel of the wide scene of the guard (ADR-0452).
     *
     * @param column The column of the logical frame, in {@code [-GUARD, WIDTH + GUARD)}.
     * @param y The row.
     * @return Its color, without alpha.
     */
    private static int guardScene(int column, int y)
    {
        return (column + GUARD) * GUARD_RED << 16 | y * SCENE_GREEN << 8 | SCENE_BLUE;
    }

    /**
     * Returns the text of a color, for a message.
     *
     * @param color The color.
     * @return Its hexadecimal text.
     */
    private static String hex(int color)
    {
        return Integer.toHexString(color & RGB);
    }

    /**
     * Returns the text of a pixel, for a message.
     *
     * @param x The column of the pixel.
     * @param y The row of the pixel.
     * @return Its text.
     */
    private static String place(int x, int y)
    {
        return "Pixel " + x + ", " + y;
    }

    /**
     * Returns a table whose lines show the rows of the image in turn, each as it is.
     *
     * @param lines The number of lines.
     * @return The table.
     */
    private static LineTable rows(int lines)
    {
        final LineTable table = new LineTable(lines);
        for (int line = 0; line < lines; line++)
        {
            table.set(line, line % IMAGE_HEIGHT, 0, ONE);
        }
        return table;
    }

    /**
     * Returns the table of the walk cases: ten lines over the rows of the image in turn, read from a start and with
     * a step that magnify, reduce, start before the image, walk backward, advance by a third of a texel, reach the
     * largest and the smallest values a table holds, do not move, and advance by the width of the image and by twice
     * that width backward.
     *
     * @return The table.
     */
    private static LineTable walks()
    {
        final LineTable table = rows(10);
        table.set(7, 2, 3 * ONE + ONE / 2, 0);
        table.set(8, 3, 2 * ONE, IMAGE_WIDTH * ONE);
        table.set(9, 4, 5 * ONE, -2 * IMAGE_WIDTH * ONE);
        table.set(0, 0, 0, ONE / 2);
        table.set(1, 1, 0, 2 * ONE);
        table.set(2, 2, -3 * ONE - 1, ONE);
        table.set(3, 3, 7000 * ONE + ONE / 2, -ONE);
        table.set(4, 4, 5, 1365);
        table.set(5, 0, Integer.MAX_VALUE, Integer.MAX_VALUE);
        table.set(6, 1, Integer.MIN_VALUE, Integer.MIN_VALUE);
        return table;
    }

    /**
     * Returns the offset of a line of the line-scroll cases.
     *
     * @param y The line.
     * @return Its offset in pixels, positive to the right.
     */
    private static int offset(int y)
    {
        return OFFSETS[y % OFFSETS.length];
    }

    /**
     * Returns the table of a line scroll by the offsets of the suite.
     *
     * @return The table, of one line per line of the frame, each showing itself shifted.
     */
    private static LineTable offsets()
    {
        final LineTable table = new LineTable(HEIGHT);
        for (int y = 0; y < HEIGHT; y++)
        {
            table.set(y, y, -offset(y) * ONE, ONE);
        }
        return table;
    }

    /**
     * Returns the table of a plane by the model of the perspective floor (ADR-0256, decision 16): the row {@code i}
     * of the image at the scale {@code scaleTop + (scaleBottom - scaleTop) * (i + 0.5) / H}, read at its first pixel
     * from {@code ((0.5 - cx) / scale + phase) mod W} texels with the step {@code round(ONE / scale)}, the phase being
     * {@code frac(scroll / (W * scaleBottom)) * W}.
     *
     * @param scaleTop The scale of the far edge.
     * @param scaleBottom The scale of the near edge.
     * @param scroll The scroll in pixels.
     * @param ceiling {@code true} for the plane upside down: its wide rows at the top.
     * @return The table, of one line per row of the image.
     */
    private static LineTable model(double scaleTop, double scaleBottom, double scroll, boolean ceiling)
    {
        final LineTable table = new LineTable(IMAGE_HEIGHT);
        final double loops = scroll / (IMAGE_WIDTH * scaleBottom);
        final double phase = (loops - Math.floor(loops)) * IMAGE_WIDTH;
        for (int line = 0; line < IMAGE_HEIGHT; line++)
        {
            final int row = ceiling ? IMAGE_HEIGHT - 1 - line : line;
            final double scale = scaleTop + (scaleBottom - scaleTop) * (row + 0.5) / IMAGE_HEIGHT;
            final double first = (0.5 - WIDTH / 2.0) / scale + phase;
            final double wrapped = first - Math.floor(first / IMAGE_WIDTH) * IMAGE_WIDTH;
            table.set(line, row, (int) Math.floor(wrapped * ONE), (int) Math.round(ONE / scale));
        }
        return table;
    }

    /**
     * Creates a texture in the store of the backend and declares it to the reference.
     *
     * @param width Its width in texels.
     * @param argb Its pixels.
     * @return Its handle.
     */
    private int texture(int width, int[] argb)
    {
        final int handle = store.create(width, argb.length / width, argb);
        reference.texture(handle, width, argb);
        return handle;
    }

    /**
     * Creates a texture of one texel.
     *
     * @param argb Its color.
     * @return Its handle.
     */
    private int texel(int argb)
    {
        return texture(1, new int[]
        {
            argb
        });
    }

    /**
     * Starts a case: the backend, its store, the reference, the texture of the image and the commands of a frame.
     */
    private void start()
    {
        backend = createBackend();
        store = backend.getTextureStore();
        reference = new LineReference(WIDTH, HEIGHT);
        sheet = texture(TEXTURE_WIDTH, sheet());
        commands = new CommandBuffer(WIDTH, HEIGHT, 4);
    }

    /**
     * Adds the color under the entries: the whole frame, at layer {@code 0}.
     */
    private void background()
    {
        commands.add(texel(BACKGROUND), 0, 0, 1, 1).scale(WIDTH, HEIGHT);
    }

    /**
     * Adds a rectangle of one color, at layer {@code 0}.
     *
     * @param argb Its color.
     * @param x Its left edge.
     * @param y Its top edge.
     * @param width Its width.
     * @param height Its height.
     * @return The commands, to set the other fields of the entry.
     */
    private CommandBuffer rectangle(int argb, int x, int y, int width, int height)
    {
        return commands.add(texel(argb), 0, 0, 1, 1)
                       .position((float) x, (float) y)
                       .scale((float) width, (float) height);
    }

    /**
     * Adds the scene of the line scroll: each pixel of the frame of its own color, at layer {@code 0}.
     */
    private void scene()
    {
        final int[] argb = new int[WIDTH * HEIGHT];
        for (int i = 0; i < argb.length; i++)
        {
            argb[i] = OPAQUE | scene(i % WIDTH, i / WIDTH);
        }
        commands.add(texture(WIDTH, argb), 0, 0, WIDTH, HEIGHT);
    }

    /**
     * Adds the image of the suite as an entry given a line table, at layer {@code 1}.
     *
     * @param table The table.
     * @param width The width drawn in pixels.
     * @param wrap The wrap mode.
     * @return The commands, to set the other fields of the entry.
     */
    private CommandBuffer plane(LineTable table, int width, WrapMode wrap)
    {
        return commands.add(sheet, IMAGE_X, IMAGE_Y, IMAGE_WIDTH, IMAGE_HEIGHT).layer(1).lines(table, width, wrap);
    }

    /**
     * Presents the commands and captures the logical frame drawn, skipping the rest of the case when the binding does
     * not draw the pixels it captures.
     *
     * @return The frame, {@link #WIDTH} times {@link #HEIGHT} values.
     */
    private int[] draw()
    {
        backend.present(commands);
        Assumptions.assumeTrue(isDrawn(), "The backend does not capture the pixels it draws");
        final int[] frame = new int[WIDTH * HEIGHT];
        backend.capture(FrameSource.LOGICAL, frame);
        return frame;
    }

    /**
     * Checks two frames pixel by pixel.
     *
     * @param expected The expected frame.
     * @param actual The frame drawn.
     * @param tolerance The largest difference per channel.
     */
    private static void assertFrame(int[] expected, int[] actual, int tolerance)
    {
        for (int i = 0; i < expected.length; i++)
        {
            final int x = i % WIDTH;
            final int y = i / WIDTH;
            final int wanted = expected[i];
            final int drawn = actual[i];
            for (int shift = 0; shift <= 16; shift += 8)
            {
                final int difference = Math.abs((wanted >> shift & 0xFF) - (drawn >> shift & 0xFF));
                assertTrue(difference <= tolerance, () -> place(x, y) + ": " + hex(drawn) + ", not " + hex(wanted));
            }
        }
    }

    /**
     * Presents the commands and checks the frame drawn against the reference.
     *
     * @param tolerance The largest difference per channel.
     * @return The frame drawn.
     */
    private int[] check(int tolerance)
    {
        final int[] expected = reference.draw(commands);
        final int[] frame = draw();
        assertFrame(expected, frame, tolerance);
        return frame;
    }

    /**
     * Checks that a pixel shows a texel of the image of the suite, or the background where that texel is transparent.
     *
     * @param frame The frame.
     * @param x The column of the pixel.
     * @param y The row of the pixel.
     * @param column The column of the texel.
     * @param row The row of the texel.
     */
    private static void assertShows(int[] frame, int x, int y, int column, int row)
    {
        final int texel = row * IMAGE_WIDTH + column;
        final int expected = isTransparent(texel) ? BACKGROUND & RGB : color(texel);
        assertEquals(hex(expected), hex(frame[y * WIDTH + x]), () -> place(x, y));
    }

    /**
     * Checks that a pixel shows a color.
     *
     * @param frame The frame.
     * @param x The column of the pixel.
     * @param y The row of the pixel.
     * @param argb The color.
     */
    private static void assertColor(int[] frame, int x, int y, int argb)
    {
        assertEquals(hex(argb), hex(frame[y * WIDTH + x]), () -> place(x, y));
    }

    /**
     * Checks that a pixel shows a pixel of the scene of the line scroll.
     *
     * @param frame The frame.
     * @param x The column of the pixel.
     * @param y The row of the pixel.
     * @param column The column of the pixel of the scene.
     * @param row The row of the pixel of the scene.
     */
    private static void assertScene(int[] frame, int x, int y, long column, int row)
    {
        assertEquals(hex(scene((int) column, row)), hex(frame[y * WIDTH + x]), () -> place(x, y));
    }

    /**
     * A table that shows each line as it is draws the image row by row, repeated over the width of the entry, and
     * nothing around it (REQ-FLOOR-002).
     */
    @Test
    void testLinesIdentity()
    {
        start();
        background();
        final int width = 3 * IMAGE_WIDTH + 2;
        plane(new LineTable(IMAGE_HEIGHT), width, WrapMode.REPEAT).position(5.0F, 4.0F);

        final int[] frame = check(0);

        for (int j = 0; j < IMAGE_HEIGHT; j++)
        {
            for (int i = 0; i < width; i++)
            {
                assertShows(frame, 5 + i, 4 + j, i % IMAGE_WIDTH, j);
            }
            assertColor(frame, 4, 4 + j, BACKGROUND);
            assertColor(frame, 5 + width, 4 + j, BACKGROUND);
        }
        assertColor(frame, 5, 3, BACKGROUND);
        assertColor(frame, 5, 4 + IMAGE_HEIGHT, BACKGROUND);
    }

    /**
     * The pixel {@code x} of a line shows the column {@code floor((start + x * step) / ONE)} modulo the width of the
     * source rectangle: magnified, reduced, started before the image, walked backward, by thirds of a texel, and at
     * the largest values of a table, computed without overflow (REQ-FLOOR-002, REQ-FLOOR-003).
     */
    @Test
    void testLinesWalk()
    {
        start();
        background();
        plane(walks(), 40, WrapMode.REPEAT).position(3.0F, 2.0F);

        final int[] frame = check(0);

        assertShows(frame, 3, 2, 0, 0);
        assertShows(frame, 4, 2, 0, 0);
        assertShows(frame, 5, 2, 1, 0);
        assertShows(frame, 6, 2, 1, 0);
        assertShows(frame, 3, 3, 0, 1);
        assertShows(frame, 4, 3, 2, 1);
        assertShows(frame, 6, 3, 6, 1);
        assertShows(frame, 7, 3, 1, 1);
        assertShows(frame, 3, 4, 3, 2);
        assertShows(frame, 4, 4, 4, 2);
        assertShows(frame, 3, 5, 0, 3);
        assertShows(frame, 4, 5, 6, 3);
        assertShows(frame, 5, 6, 0, 4);
        assertShows(frame, 6, 6, 1, 4);
        assertShows(frame, 3, 7, 1, 0);
        assertShows(frame, 4, 7, 3, 0);
        assertShows(frame, 3, 8, 5, 1);
        assertShows(frame, 4, 8, 3, 1);
    }

    /**
     * A line whose step is {@code 0} shows one column at every pixel, and so does a repeated line whose step is the
     * width of the source rectangle, or twice that width backward (REQ-FLOOR-002).
     */
    @Test
    void testLinesStill()
    {
        start();
        background();
        plane(walks(), 40, WrapMode.REPEAT).position(3.0F, 2.0F);

        final int[] frame = check(0);

        for (int x = 3; x < 43; x++)
        {
            assertShows(frame, x, 9, 3, 2);
            assertShows(frame, x, 10, 2, 3);
            assertShows(frame, x, 11, 5, 4);
        }
        assertColor(frame, 3, 12, BACKGROUND);
    }

    /**
     * With {@link WrapMode#CLAMP} a line shows the first column before the source rectangle and the last one after
     * it (REQ-FLOOR-002).
     */
    @Test
    void testLinesClamp()
    {
        start();
        background();
        plane(walks(), 40, WrapMode.CLAMP).position(3.0F, 2.0F);

        final int[] frame = check(0);

        assertShows(frame, 3, 2, 0, 0);
        assertShows(frame, 16, 2, 6, 0);
        assertShows(frame, 42, 2, 6, 0);
        assertShows(frame, 5, 3, 4, 1);
        assertShows(frame, 7, 3, 6, 1);
        assertShows(frame, 3, 4, 0, 2);
        assertShows(frame, 7, 4, 0, 2);
        assertShows(frame, 8, 4, 1, 2);
        assertShows(frame, 3, 5, 6, 3);
        assertShows(frame, 3, 7, 6, 0);
        assertShows(frame, 3, 8, 0, 1);
        assertShows(frame, 3, 9, 3, 2);
        assertShows(frame, 42, 9, 3, 2);
        assertShows(frame, 3, 10, 2, 3);
        assertShows(frame, 4, 10, 6, 3);
        assertShows(frame, 3, 11, 5, 4);
        assertShows(frame, 4, 11, 0, 4);
    }

    /**
     * Each line shows the row of the source rectangle its table names, in any order and more than once; a line whose
     * row is outside the source rectangle draws nothing (REQ-FLOOR-002).
     */
    @Test
    void testLinesRows()
    {
        start();
        background();
        final int[] rows =
        {
            4, 3, 2, 2, -1, IMAGE_HEIGHT, 0, Integer.MIN_VALUE, Integer.MAX_VALUE, 1
        };
        final LineTable table = new LineTable(rows.length);
        for (int line = 0; line < rows.length; line++)
        {
            table.set(line, rows[line], 0, ONE);
        }
        plane(table, IMAGE_WIDTH, WrapMode.REPEAT).position(20.0F, 10.0F);

        final int[] frame = check(0);

        for (int line = 0; line < rows.length; line++)
        {
            if (rows[line] >= 0 && rows[line] < IMAGE_HEIGHT)
            {
                assertShows(frame, 20, 10 + line, 0, rows[line]);
                assertShows(frame, 26, 10 + line, 6, rows[line]);
            }
            else
            {
                assertColor(frame, 20, 10 + line, BACKGROUND);
                assertColor(frame, 26, 10 + line, BACKGROUND);
            }
        }
    }

    /**
     * A source rectangle wider and higher than its texture, or that passes one side of it only: the texels outside the
     * texture are transparent, and the walk wraps by the width of the rectangle, not by the one of the texture
     * (REQ-FLOOR-002).
     */
    @Test
    void testLinesOutsideTexture()
    {
        start();
        background();
        final int[] colors =
        {
            0xFF102030, 0xFF405060, 0xFF708090, 0xFFA0B0C0, 0xFFD0E0F0, 0xFF112233
        };
        final int small = texture(3, colors);
        for (final WrapMode wrap : WrapMode.values())
        {
            commands.add(small, -2, -1, 7, 4)
                    .layer(1)
                    .lines(new LineTable(4), 16, wrap)
                    .position(10.0F, wrap == WrapMode.REPEAT ? 10.0F : 20.0F);
        }

        commands.add(small, -2, 0, 4, 2).layer(1).lines(new LineTable(2), 12, WrapMode.REPEAT).position(30.0F, 30.0F);
        commands.add(small, 1, 0, 4, 2).layer(1).lines(new LineTable(2), 12, WrapMode.REPEAT).position(30.0F, 36.0F);

        final int[] frame = check(0);

        assertColor(frame, 30, 30, BACKGROUND);
        assertColor(frame, 32, 30, colors[0]);
        assertColor(frame, 33, 30, colors[1]);
        assertColor(frame, 34, 30, BACKGROUND);
        assertColor(frame, 37, 31, colors[4]);
        assertColor(frame, 30, 36, colors[1]);
        assertColor(frame, 31, 36, colors[2]);
        assertColor(frame, 32, 36, BACKGROUND);
        assertColor(frame, 34, 37, colors[4]);
        assertColor(frame, 12, 11, colors[0]);
        assertColor(frame, 14, 12, colors[5]);
        assertColor(frame, 19, 11, colors[0]);
        assertColor(frame, 10, 11, BACKGROUND);
        assertColor(frame, 15, 11, BACKGROUND);
        assertColor(frame, 12, 10, BACKGROUND);
        assertColor(frame, 12, 13, BACKGROUND);
        assertColor(frame, 12, 21, colors[0]);
        assertColor(frame, 14, 22, colors[5]);
        assertColor(frame, 19, 21, BACKGROUND);
        assertColor(frame, 25, 22, BACKGROUND);
    }

    /**
     * The position of an entry given a line table is rounded down, and the entry is clipped to the frame on its four
     * sides (REQ-FLOOR-002).
     */
    @Test
    void testLinesPosition()
    {
        start();
        background();
        plane(rows(IMAGE_HEIGHT), 10, WrapMode.REPEAT).position(-3.5F, -2.25F);
        plane(rows(IMAGE_HEIGHT), 10, WrapMode.REPEAT).position(WIDTH - 4.75F, 2.5F);
        plane(rows(IMAGE_HEIGHT), 10, WrapMode.REPEAT).position(3.99F, HEIGHT - 2.01F);
        plane(rows(IMAGE_HEIGHT), 10, WrapMode.REPEAT).position(-2.0F, 20.0F);
        plane(rows(IMAGE_HEIGHT), 10, WrapMode.REPEAT).position(-40.0F, 30.0F);
        plane(rows(IMAGE_HEIGHT), 10, WrapMode.REPEAT).position(30.0F, -40.0F);
        plane(rows(IMAGE_HEIGHT), 10, WrapMode.REPEAT).position(WIDTH, HEIGHT);

        final int[] frame = check(0);

        assertShows(frame, 0, 0, 4, 3);
        assertShows(frame, 5, 1, 2, 4);
        assertColor(frame, 6, 1, BACKGROUND);
        assertColor(frame, 0, 2, BACKGROUND);
        assertShows(frame, WIDTH - 5, 2, 0, 0);
        assertShows(frame, WIDTH - 1, 3, 4, 1);
        assertColor(frame, WIDTH - 6, 2, BACKGROUND);
        assertShows(frame, 3, HEIGHT - 3, 0, 0);
        assertShows(frame, 3, HEIGHT - 1, 0, 2);
        assertColor(frame, 2, HEIGHT - 3, BACKGROUND);
        assertShows(frame, 0, 20, 2, 0);
        assertShows(frame, 7, 24, 2, 4);
        assertColor(frame, 8, 24, BACKGROUND);
    }

    /**
     * An entry given a line table is offset by its viewport and clipped to it, the viewport itself clipped to the
     * frame (REQ-FLOOR-002).
     */
    @Test
    void testLinesViewport()
    {
        start();
        background();
        commands.setViewport(new Viewport(10, 8, 30, 20));
        plane(rows(IMAGE_HEIGHT), 40, WrapMode.REPEAT).position(-2.5F, 3.0F);
        plane(rows(IMAGE_HEIGHT), 9, WrapMode.REPEAT).position(4.0F, 17.0F);
        plane(rows(IMAGE_HEIGHT), 9, WrapMode.REPEAT).position(20.0F, -2.0F);
        commands.setViewport(new Viewport(-5, 40, 20, 20));
        plane(rows(IMAGE_HEIGHT), 40, WrapMode.REPEAT);
        commands.resetViewport();

        final int[] frame = check(0);

        assertShows(frame, 10, 11, 3, 0);
        assertColor(frame, 9, 11, BACKGROUND);
        assertShows(frame, 38, 11, 3, 0);
        assertShows(frame, 39, 15, 4, 4);
        assertColor(frame, 40, 11, BACKGROUND);
        assertShows(frame, 14, 25, 0, 0);
        assertShows(frame, 14, 27, 0, 2);
        assertColor(frame, 14, 28, BACKGROUND);
        assertShows(frame, 30, 8, 0, 2);
        assertShows(frame, 38, 10, 1, 4);
        assertColor(frame, 30, 7, BACKGROUND);
        assertShows(frame, 0, 40, 5, 0);
        assertShows(frame, 14, 44, 5, 4);
        assertColor(frame, 15, 40, BACKGROUND);
    }

    /**
     * An entry given a line table is tinted, faded and blended as every entry, each texel by the formulas of ADR-0196,
     * opaque or translucent, repeated or clamped (REQ-FLOOR-002).
     */
    @Test
    void testLinesFormulas()
    {
        start();
        background();
        final int texels = texture(FORMULA_TEXELS.length, FORMULA_TEXELS);
        final LineTable table = new LineTable(2);
        for (int row = 0; row < MODES.length; row++)
        {
            for (int column = 0; column < TINTS.length; column++)
            {
                commands.add(texels, 0, 0, FORMULA_TEXELS.length, 1)
                        .position(2.0F + column * CELL, 2.0F + row * CELL)
                        .tint(TINTS[column])
                        .alpha(ALPHAS[column])
                        .blend(MODES[row])
                        .layer(1)
                        .lines(table,
                               2 * FORMULA_TEXELS.length,
                               column == TINTS.length - 1 ? WrapMode.CLAMP : WrapMode.REPEAT);
            }
        }
        table.set(1, 0, 0, ONE);

        final int[] frame = draw();

        assertFrame(reference.draw(commands), frame, getTolerance());
        final int[] opaque =
        {
            OPAQUE | 0x112233, OPAQUE | 0x5182B3, OPAQUE | 0x040D1A
        };
        final int[] expected = new int[WIDTH * HEIGHT];
        Arrays.fill(expected, BACKGROUND);
        final int[] drawn = expected.clone();
        for (int row = 0; row < MODES.length; row++)
        {
            final int index = (2 + row * CELL) * WIDTH + 2;
            expected[index] = opaque[row];
            drawn[index] = frame[index];
            expected[index + WIDTH + FORMULA_TEXELS.length] = opaque[row];
            drawn[index + WIDTH + FORMULA_TEXELS.length] = frame[index + WIDTH + FORMULA_TEXELS.length];
        }
        assertFrame(expected, drawn, getTolerance());
    }

    /**
     * The scale, the rotation, the pivot, the normal map and the raster of an entry given a line table are not used
     * (REQ-FLOOR-002, ADR-0256).
     */
    @Test
    void testLinesIgnoredFields()
    {
        start();
        background();
        final byte[] slots = new byte[TEXTURE_WIDTH * TEXTURE_HEIGHT];
        Arrays.fill(slots, (byte) 1);
        final int indexMap = store.createIndexMap(0, 0, TEXTURE_WIDTH, TEXTURE_HEIGHT, 1, slots);
        final int linePalette = store.createLinePalette(1, 1, new int[]
        {
            0x00FF00
        });
        plane(walks(), 30, WrapMode.REPEAT).position(6.0F, 5.0F)
                                           .scale(2.0F, -3.0F)
                                           .rotation(30.0F)
                                           .pivot(3.0F, 2.0F)
                                           .normalMap(sheet)
                                           .raster(indexMap, linePalette);

        final int[] frame = check(0);

        assertShows(frame, 6, 5, 0, 0);
        assertShows(frame, 8, 5, 1, 0);
        assertShows(frame, 7, 6, 2, 1);
        assertColor(frame, 5, 5, BACKGROUND);
        assertColor(frame, 36, 5, BACKGROUND);
    }

    /**
     * An entry given a line table is ordered as every entry: over the entries of the lower layers and those added
     * before it in its layer, under the others (REQ-FLOOR-002).
     */
    @Test
    void testLinesOrder()
    {
        start();
        background();
        rectangle(MARK, 12, 9, 6, 6);
        plane(rows(IMAGE_HEIGHT), 20, WrapMode.REPEAT).position(10.0F, 10.0F);
        plane(rows(2), 9, WrapMode.CLAMP).position(16.0F, 12.0F);
        rectangle(OVERLAY, 20, 11, 4, 2).layer(2);
        rectangle(FOREIGN, 11, 13, 2, 1).layer(1);

        final int[] frame = check(0);

        assertColor(frame, 12, 9, MARK);
        assertShows(frame, 12, 10, 2, 0);
        assertColor(frame, 14, 10, MARK);
        assertColor(frame, 20, 11, OVERLAY);
        assertShows(frame, 16, 12, 0, 0);
        assertShows(frame, 24, 12, 6, 0);
        assertShows(frame, 24, 13, 0, 3);
        assertShows(frame, 25, 12, 1, 2);
        assertColor(frame, 11, 13, FOREIGN);
    }

    /**
     * A table is read at the present: the values written after the entry was added are drawn, one table may serve
     * several entries of a frame, and the next frame shows what its owner wrote meanwhile (ADR-0256, ADR-0258).
     */
    @Test
    void testLinesTableAtPresent()
    {
        start();
        background();
        final LineTable table = new LineTable(2);
        plane(table, 10, WrapMode.REPEAT).position(3.0F, 3.0F);
        plane(table, 10, WrapMode.REPEAT).position(20.0F, 9.0F);
        table.set(0, 2, 3 * ONE, ONE);
        table.set(1, 0, 0, 2 * ONE);

        final int[] first = check(0);

        assertShows(first, 3, 3, 3, 2);
        assertShows(first, 20, 9, 3, 2);
        assertShows(first, 4, 4, 2, 0);

        commands.clear();
        background();
        plane(table, 10, WrapMode.REPEAT).position(3.0F, 3.0F);
        table.set(0, 1, ONE, ONE);

        final int[] second = check(0);

        assertShows(second, 3, 3, 1, 1);
        assertColor(second, 20, 9, BACKGROUND);
    }

    /**
     * An entry given a line table whose texture was released draws nothing (REQ-FLOOR-002).
     */
    @Test
    void testLinesReleasedTexture()
    {
        start();
        background();
        final int released = texture(TEXTURE_WIDTH, sheet());
        commands.add(released, IMAGE_X, IMAGE_Y, IMAGE_WIDTH, IMAGE_HEIGHT)
                .layer(1)
                .lines(rows(IMAGE_HEIGHT), 20, WrapMode.REPEAT);
        store.release(released);
        reference.release(released);

        final int[] frame = check(0);

        for (int i = 0; i < frame.length; i++)
        {
            assertColor(frame, i % WIDTH, i / WIDTH, BACKGROUND);
        }
    }

    /**
     * Returns the color of a texel of the wide image.
     *
     * @param column The column of the texel.
     * @param row The row of the texel.
     * @return Its color, {@code 0xRRGGBB}.
     */
    private static int wide(long column, int row)
    {
        return (int) column * 2 + 16 << 16 | row * 60 + 20 << 8 | 0xAA;
    }

    /**
     * An image far wider than a step is walked many pixels between two ends of its rectangle, forward and backward:
     * each pixel shows the column of the rule, also in a frame lit by a white ambient light, where the entry covers
     * the normals under it and the lighting changes no color (REQ-FLOOR-002, REQ-FLOOR-003).
     */
    @Test
    void testLinesWide()
    {
        final int[][] walks =
        {
            {
                0, ONE
            },
            {
                90 * ONE + 7, ONE / 2
            },
            {
                5 * ONE, -ONE
            },
            {
                -40 * ONE - 3, -ONE / 3
            },
            {
                17, 2 * ONE + 3
            },
            {
                ONE / 2, 3 * ONE
            },
            {
                0, (WIDE_WIDTH - 1) * ONE
            },
            {
                11 * ONE, -(WIDE_WIDTH - 2) * ONE - 5
            }
        };
        for (int drawing = 0; drawing < 2; drawing++)
        {
            start();
            background();
            final int[] argb = new int[WIDE_WIDTH * WIDE_HEIGHT];
            for (int i = 0; i < argb.length; i++)
            {
                argb[i] = (i % 11 == 3 ? 0 : OPAQUE) | wide(i % WIDE_WIDTH, i / WIDE_WIDTH);
            }
            final LineTable table = new LineTable(walks.length);
            for (int line = 0; line < walks.length; line++)
            {
                table.set(line, line % WIDE_HEIGHT, walks[line][0], walks[line][1]);
            }
            if (drawing == 1)
            {
                rectangle(GREY, 0, 0, 2, 2).normalMap(texel(NORMAL_RIGHT));
                commands.lighting(1, 0xFFFFFF);
            }
            commands.add(texture(WIDE_WIDTH, argb), 0, 0, WIDE_WIDTH, WIDE_HEIGHT)
                    .layer(1)
                    .lines(table, WIDTH, WrapMode.REPEAT)
                    .position(0.0F, 20.0F);

            final int[] frame = drawing == 0 ? check(0) : draw();

            for (int i = 0; i < walks.length * WIDTH; i++)
            {
                final int x = i % WIDTH;
                final int line = i / WIDTH;
                final long position = Math.floorDiv(walks[line][0] + (long) x * walks[line][1], (long) ONE);
                final long column = Math.floorMod(position, (long) WIDE_WIDTH);
                final boolean hole = (line % WIDE_HEIGHT * WIDE_WIDTH + column) % 11 == 3;
                assertColor(frame, x, 20 + line, hole ? BACKGROUND : wide(column, line % WIDE_HEIGHT));
            }
        }
    }

    /**
     * The largest values draw the same pixels: a table of a hundred thousand lines whose last ones reach the frame,
     * an entry two billion pixels to the left and as wide as an {@code int}, and viewports at both ends of the
     * coordinates, where an entry and a line scroll draw nothing (REQ-FLOOR-002, REQ-FLOOR-003).
     */
    @Test
    void testLinesExtremes()
    {
        start();
        background();
        final int lines = 100_000;
        plane(rows(lines), Integer.MAX_VALUE, WrapMode.REPEAT).position(-2.0E9F, 10.0F - lines);
        final int[] corners =
        {
            Integer.MAX_VALUE - 10, Integer.MIN_VALUE
        };
        for (final int corner : corners)
        {
            commands.setViewport(new Viewport(corner, corner, 10, 10));
            plane(rows(IMAGE_HEIGHT), Integer.MAX_VALUE, WrapMode.CLAMP);
            commands.lineScroll(1, offsets());
        }
        commands.resetViewport();

        final int[] frame = check(0);

        for (int i = 0; i < 10 * WIDTH; i++)
        {
            final int x = i % WIDTH;
            final int y = i / WIDTH;
            assertShows(frame, x, y, (x + 5) % IMAGE_WIDTH, y % IMAGE_HEIGHT);
        }
        assertColor(frame, 0, 10, BACKGROUND);
    }

    /**
     * A plane whose two scales are {@code 1} is the image repeated unscaled from the vanishing point, at any scroll,
     * negative or of ten million pixels (REQ-FLOOR-001, REQ-FLOOR-003).
     */
    @Test
    void testPlaneFlat()
    {
        start();
        final long[] scrolls =
        {
            0, 3, -1, 6, -1_000_003, 10_000_000
        };
        for (final long scroll : scrolls)
        {
            commands.clear();
            background();
            plane(model(1.0, 1.0, (double) scroll, false), WIDTH, WrapMode.REPEAT).position(0.0F, 12.0F);

            final int[] frame = check(0);

            for (int i = 0; i < IMAGE_HEIGHT * WIDTH; i++)
            {
                final int x = i % WIDTH;
                final int row = i / WIDTH;
                assertShows(frame, x, 12 + row, (int) Math.floorMod(x - WIDTH / 2 + scroll, (long) IMAGE_WIDTH), row);
            }
        }
    }

    /**
     * A plane in perspective, floor and ceiling, at several depths and scrolls in both directions: each pixel shows
     * the texel of the exact walk, and with no scroll the image starts at the vanishing point on every row
     * (REQ-FLOOR-001, REQ-FLOOR-003).
     */
    @Test
    void testPlanePerspective()
    {
        start();
        final double[][] scales =
        {
            {
                0.5, 2.0
            },
            {
                1.0, 4.0
            },
            {
                0.75, 1.25
            },
            {
                3.0, 1.0
            }
        };
        final double[] scrolls =
        {
            0.0, 0.25, 3.7, -5.3, 10_000_000.6, -9_999_999.1
        };
        for (final double[] scale : scales)
        {
            for (final double scroll : scrolls)
            {
                commands.clear();
                background();
                plane(model(scale[0], scale[1], scroll, false), WIDTH, WrapMode.REPEAT).position(0.0F, 6.0F);
                plane(model(scale[0], scale[1], scroll, true), WIDTH, WrapMode.REPEAT).position(0.0F, 30.0F);

                final int[] frame = check(0);

                for (int row = 0; row < IMAGE_HEIGHT && Double.compare(scroll, 0.0) == 0; row++)
                {
                    assertShows(frame, WIDTH / 2, 6 + row, 0, row);
                    assertShows(frame, WIDTH / 2 - 1, 6 + row, IMAGE_WIDTH - 1, row);
                    assertShows(frame, WIDTH / 2, 30 + row, 0, IMAGE_HEIGHT - 1 - row);
                    assertShows(frame, WIDTH / 2 - 1, 30 + row, IMAGE_WIDTH - 1, IMAGE_HEIGHT - 1 - row);
                }
            }
        }
    }

    /**
     * In a frame with normal maps and a lighting, an entry given a line table writes no normal where it covers the
     * frame at half its opacity or more, as an entry without normal map drawn as a rectangle: the two frames are the
     * same, also when the entry is too faint to cover the normals or adds its colors, and whatever normal map the
     * entry names, which it does not use. A pixel it covers is then lit whatever the normal under it; one it does not
     * cover keeps that normal, here turned away from the light (ADR-0209, ADR-0256, ADR-0259).
     */
    @Test
    void testLinesNormals()
    {
        final BlendMode[] modes =
        {
            BlendMode.NORMAL, BlendMode.NORMAL, BlendMode.ADDITIVE
        };
        final float[] alphas =
        {
            1.0F, 0.4F, 1.0F
        };
        for (int i = 0; i < modes.length; i++)
        {
            final int[][] frames = new int[2][];
            for (int drawing = 0; drawing < frames.length; drawing++)
            {
                start();
                background();
                rectangle(GREY, 10, 10, 20, 10).normalMap(texel(NORMAL_RIGHT));
                final CommandBuffer cover = commands.add(sheet, IMAGE_X, IMAGE_Y, IMAGE_WIDTH, IMAGE_HEIGHT);
                if (drawing == 1)
                {
                    cover.lines(new LineTable(IMAGE_HEIGHT), IMAGE_WIDTH, WrapMode.REPEAT)
                         .normalMap(texel(NORMAL_LEFT));
                }
                cover.position(14.0F, 12.0F).alpha(alphas[i]).blend(modes[i]);
                commands.lighting(0, AMBIENT);
                commands.light(12.5F, 14.5F, 20.0F, 0xFFFFFF, 1.0F);
                frames[drawing] = draw();
            }
            final int exact = modes[i] == BlendMode.NORMAL && Float.compare(alphas[i], 1.0F) == 0 ? 0 : 2;
            assertFrame(frames[0], frames[1], Math.max(exact, getTolerance()));
            final int covered = frames[1][16 * WIDTH + 14];
            assertEquals(Boolean.valueOf(i == 0), Boolean.valueOf((covered & 0xFF) > 100), () -> hex(covered));
        }
    }

    /**
     * A line scroll shifts each line by its offset in whole pixels, the columns uncovered repeating the edge pixel of
     * the line; a line without offset is unchanged (REQ-RASTER-002, ADR-0245).
     */
    @Test
    void testLineScrollOffsets()
    {
        start();
        scene();
        commands.lineScroll(0, offsets());

        final int[] frame = check(0);

        for (int i = 0; i < frame.length; i++)
        {
            final int x = i % WIDTH;
            final int y = i / WIDTH;
            assertScene(frame, x, y, Math.clamp((long) x - offset(y), 0, WIDTH - 1), y);
        }
    }

    /**
     * A line of a line scroll shows the line its table names, kept inside the viewport of the stage, shifted by its
     * own offset (REQ-RASTER-002, ADR-0245).
     */
    @Test
    void testLineScrollRows()
    {
        start();
        scene();
        final LineTable table = offsets();
        for (int y = HEIGHT / 2; y < HEIGHT; y++)
        {
            table.set(y, HEIGHT - 1 - y, table.getStart(y), ONE);
        }
        table.set(3, -5, 0, ONE);
        table.set(4, HEIGHT + 100, ONE, ONE);
        table.set(5, 6, 0, ONE);
        table.set(6, 5, 0, ONE);
        commands.lineScroll(0, table);

        final int[] frame = check(0);

        for (int x = 0; x < WIDTH; x++)
        {
            assertScene(frame, x, 3, x, 0);
            assertScene(frame, x, 4, Math.min(x + 1, WIDTH - 1), HEIGHT - 1);
            assertScene(frame, x, 5, x, 6);
            assertScene(frame, x, 6, x, 5);
            assertScene(frame, x, HEIGHT - 2, Math.clamp((long) x - offset(HEIGHT - 2), 0, WIDTH - 1), 1);
        }
    }

    /**
     * A line scroll changes the pixels of its viewport only, clipped to the frame, and reads none outside it: its
     * edge pixels are repeated, its rows kept inside it (REQ-RASTER-002, ADR-0245).
     */
    @Test
    void testLineScrollViewport()
    {
        start();
        scene();
        final LineTable table = offsets();
        table.set(10, 0, 0, ONE);
        table.set(11, HEIGHT - 1, 0, ONE);
        commands.setViewport(new Viewport(8, 6, 40, 30));
        commands.lineScroll(0, table);
        commands.setViewport(new Viewport(52, -10, 30, 14));
        commands.lineScroll(0, table);
        commands.resetViewport();

        final int[] frame = check(0);

        for (int i = 0; i < frame.length; i++)
        {
            final int x = i % WIDTH;
            final int y = i / WIDTH;
            final boolean named = y == 10 || y == 11;
            if (x >= 8 && x < 48 && y >= 6 && y < 36)
            {
                final int row = y == 10 ? 6 : 35;
                assertScene(frame, x, y, named ? x : Math.clamp((long) x - offset(y), 8, 47), named ? row : y);
            }
            else if (x >= 52 && y < 4)
            {
                assertScene(frame, x, y, Math.clamp((long) x - offset(y), 52, WIDTH - 1), y);
            }
            else
            {
                assertScene(frame, x, y, x, y);
            }
        }
    }

    /**
     * A line scroll between two lines of the frame, as wide as the frame, whose lower lines show its upper lines
     * mirrored and shifted, as a reflection under a water line: nothing changes above and under its viewport
     * (REQ-RASTER-002, ADR-0245).
     */
    @Test
    void testLineScrollBand()
    {
        start();
        scene();
        final LineTable table = offsets();
        for (int y = 24; y < 40; y++)
        {
            table.set(y, 47 - y, table.getStart(y), ONE);
        }
        table.set(40, 0, 5 * ONE, ONE);
        commands.setViewport(new Viewport(0, 8, WIDTH, 32));
        commands.lineScroll(0, table);
        commands.resetViewport();

        final int[] frame = check(0);

        for (int i = 0; i < frame.length; i++)
        {
            final int x = i % WIDTH;
            final int y = i / WIDTH;
            final boolean inside = y >= 8 && y < 40;
            assertScene(frame,
                        x,
                        y,
                        inside ? Math.clamp((long) x - offset(y), 0, WIDTH - 1) : x,
                        inside && y >= 24 ? 47 - y : y);
        }
    }

    /**
     * A line of a line scroll walked with a start and a step that are not whole pixels shows, at the column
     * {@code x} of the frame, the column {@code floor((start + x * step) / ONE)} kept inside the viewport: magnified,
     * reduced, mirrored, or moved by a part of a pixel (REQ-RASTER-002, REQ-FLOOR-002, ADR-0256).
     */
    @Test
    void testLineScrollSteps()
    {
        start();
        scene();
        final int[][] walks =
        {
            {
                0, ONE / 2
            },
            {
                16 * ONE, 2 * ONE
            },
            {
                (WIDTH - 1) * ONE + ONE - 1, -ONE
            },
            {
                ONE / 2, ONE
            },
            {
                -ONE / 2, ONE
            },
            {
                1, ONE + 1
            },
            {
                Integer.MIN_VALUE, Integer.MAX_VALUE
            },
            {
                0, ONE
            },
            {
                20 * ONE + 5, 0
            }
        };
        final LineTable table = new LineTable(HEIGHT);
        for (int y = 0; y < HEIGHT; y++)
        {
            table.set(y, y < HEIGHT / 2 ? y : HEIGHT - 1 - y, walks[y % walks.length][0], walks[y % walks.length][1]);
        }
        commands.setViewport(new Viewport(4, 0, WIDTH - 8, HEIGHT));
        commands.lineScroll(0, table);
        commands.resetViewport();

        final int[] frame = check(0);

        for (int i = 0; i < frame.length; i++)
        {
            final int x = i % WIDTH;
            final int y = i / WIDTH;
            final int[] walk = walks[y % walks.length];
            final long column = Math.floorDiv(walk[0] + (long) x * walk[1], (long) ONE);
            final boolean inside = x >= 4 && x < WIDTH - 4;
            assertScene(frame,
                        x,
                        y,
                        inside ? Math.clamp(column, 4, WIDTH - 5) : x,
                        inside && y >= HEIGHT / 2 ? HEIGHT - 1 - y : y);
        }
        assertScene(frame, 10, 0, 5, 0);
        assertScene(frame, 10, 1, 36, 1);
        assertScene(frame, 10, 2, 53, 2);
        assertScene(frame, 10, 3, 10, 3);
        assertScene(frame, 10, 4, 9, 4);
    }

    /**
     * Returns the starts and the steps of the lines of the in-place cases of the line scroll: magnified, reduced,
     * mirrored, moved by a part of a pixel forward and backward, still, and as they are.
     *
     * @return The start and the step of each line, taken in turn.
     */
    private static int[][] inPlace()
    {
        return new int[][]
        {
            {
                0, ONE / 2
            },
            {
                -ONE / 2, ONE
            },
            {
                16 * ONE, 2 * ONE
            },
            {
                (WIDTH - 1) * ONE + ONE - 1, -ONE
            },
            {
                20 * ONE + 5, 0
            },
            {
                ONE - 1, ONE
            },
            {
                -ONE - 1, ONE
            },
            {
                3, ONE + 37
            }
        };
    }

    /**
     * The lines of a line scroll that show themselves, walked with a step or from a start that is not a whole pixel,
     * show the column of the rule: a start under one pixel changes nothing, one just under a whole pixel backward
     * shifts by that pixel (REQ-RASTER-002, REQ-FLOOR-002, ADR-0256).
     */
    @Test
    void testLineScrollStepsInPlace()
    {
        start();
        scene();
        final int[][] walks = inPlace();
        final LineTable table = new LineTable(HEIGHT);
        for (int y = 0; y < HEIGHT; y++)
        {
            table.set(y, y, walks[y % walks.length][0], walks[y % walks.length][1]);
        }
        commands.setViewport(new Viewport(4, 2, WIDTH - 8, HEIGHT - 4));
        commands.lineScroll(0, table);
        commands.resetViewport();

        final int[] frame = check(0);

        for (int i = 0; i < frame.length; i++)
        {
            final int x = i % WIDTH;
            final int y = i / WIDTH;
            final int[] walk = walks[y % walks.length];
            final long column = Math.floorDiv(walk[0] + (long) x * walk[1], (long) ONE);
            final boolean inside = x >= 4 && x < WIDTH - 4 && y >= 2 && y < HEIGHT - 2;
            assertScene(frame, x, y, inside ? Math.clamp(column, 4, WIDTH - 5) : x, y);
        }
        assertScene(frame, 10, 9, 9, 9);
        assertScene(frame, 10, 5, 10, 5);
        assertScene(frame, 10, 6, 8, 6);
        assertScene(frame, 10, 4, 20, 4);
    }

    /**
     * A line scroll whose lines show themselves, after a stage whose lines showed other lines, reads the frame that
     * stage left, not what it copied: the stages of a layer run each on the result of the one before
     * (REQ-RASTER-002, ADR-0209).
     */
    @Test
    void testLineScrollAfterAnother()
    {
        start();
        scene();
        final int[][] walks = inPlace();
        final LineTable mirror = offsets();
        final LineTable table = new LineTable(HEIGHT);
        for (int y = 0; y < HEIGHT; y++)
        {
            mirror.set(y, HEIGHT - 1 - y, mirror.getStart(y), ONE);
            table.set(y, y, walks[y % walks.length][0], walks[y % walks.length][1]);
        }
        commands.lineScroll(0, mirror);
        commands.setViewport(new Viewport(8, 6, 40, 30));
        commands.lineScroll(0, table);
        commands.resetViewport();

        final int[] frame = check(0);

        for (int x = 8; x < 48; x++)
        {
            final long first = Math.clamp(Math.floorDiv((long) x * (ONE / 2), (long) ONE), 8, 47);
            assertScene(frame, x, 8, Math.clamp(first - offset(8), 0, WIDTH - 1), HEIGHT - 9);
            final long still = Math.clamp(20L - offset(12), 0, WIDTH - 1);
            assertScene(frame, x, 12, still, HEIGHT - 13);
        }
    }

    /**
     * A line scroll whose lines all show the lines under them moves the frame up, each line shifted by its own
     * offset (REQ-RASTER-002, ADR-0245).
     */
    @Test
    void testLineScrollUp()
    {
        start();
        scene();
        final LineTable table = offsets();
        for (int y = 0; y < HEIGHT; y++)
        {
            table.set(y, y + 3, table.getStart(y), ONE);
        }
        commands.lineScroll(0, table);

        final int[] frame = check(0);

        for (int i = 0; i < frame.length; i++)
        {
            final int x = i % WIDTH;
            final int y = i / WIDTH;
            assertScene(frame, x, y, Math.clamp((long) x - offset(y), 0, WIDTH - 1), Math.min(y + 3, HEIGHT - 1));
        }
    }

    /**
     * A line scroll moves what the layers up to its own drew, an entry given a line table included, and nothing of
     * the higher layers, drawn over its result; the stages of one layer run in the order added, each on the result of
     * the one before (REQ-RASTER-002, ADR-0209).
     */
    @Test
    void testLineScrollOrder()
    {
        start();
        scene();
        rectangle(MARK, 30, 20, 4, 4).layer(1);
        plane(rows(IMAGE_HEIGHT), IMAGE_WIDTH, WrapMode.REPEAT).position(40.0F, 30.0F);
        rectangle(OVERLAY, 10, 10, 4, 4).layer(2);
        final LineTable right = new LineTable(HEIGHT);
        final LineTable left = new LineTable(HEIGHT);
        for (int y = 0; y < HEIGHT; y++)
        {
            right.set(y, y, -3 * ONE, ONE);
            left.set(y, y, y < HEIGHT / 2 ? 0 : ONE, ONE);
        }
        commands.lineScroll(1, right);
        commands.lineScroll(1, left);

        final int[] frame = check(0);

        assertColor(frame, 10, 10, OVERLAY);
        assertColor(frame, 13, 13, OVERLAY);
        assertScene(frame, 14, 10, 11, 10);
        assertColor(frame, 33, 20, MARK);
        assertColor(frame, 36, 23, MARK);
        assertScene(frame, 30, 20, 27, 20);
        assertShows(frame, 42, 30, 0, 0);
        assertShows(frame, 48, 34, 6, 4);
        assertScene(frame, 62, 40, 60, 40);
        assertScene(frame, 63, 40, 60, 40);
        assertScene(frame, 0, 40, 0, 40);
    }

    /**
     * A line scroll whose table shows each line as it is changes nothing, and neither does a table longer than the
     * frame beyond its last line (REQ-RASTER-002).
     */
    @Test
    void testLineScrollIdentity()
    {
        final int[][] frames = new int[2][];
        for (int drawing = 0; drawing < frames.length; drawing++)
        {
            start();
            scene();
            plane(walks(), 40, WrapMode.REPEAT).position(3.0F, 2.0F);
            if (drawing == 1)
            {
                final LineTable table = new LineTable(HEIGHT + 3);
                table.set(HEIGHT, 0, 5 * ONE, 2 * ONE);
                commands.lineScroll(1, table);
            }
            frames[drawing] = check(0);
        }
        assertFrame(frames[0], frames[1], 0);
        assertNotEquals(hex(BACKGROUND), hex(frames[1][0]));
    }

    /**
     * A line scroll moves the colors of the frame, not its normals: a lighting after it lights each pixel by the
     * normal the entries drew there (ADR-0245, decision 18).
     */
    @Test
    void testLineScrollKeepsNormals()
    {
        final int[][] frames = new int[2][];
        for (int drawing = 0; drawing < frames.length; drawing++)
        {
            start();
            final int grey = texture(2, new int[]
            {
                GREY, GREY
            });
            final int normals = texture(2, new int[]
            {
                NORMAL_RIGHT, NORMAL_LEFT
            });
            commands.add(grey, 0, 0, 2, 1).scale(WIDTH / 2.0F, HEIGHT).normalMap(normals);
            if (drawing == 1)
            {
                final LineTable table = new LineTable(HEIGHT);
                for (int y = 0; y < HEIGHT; y++)
                {
                    table.set(y, HEIGHT - 1 - y, -8 * ONE, ONE);
                }
                commands.lineScroll(0, table);
            }
            commands.lighting(1, AMBIENT);
            commands.light(WIDTH / 2.0F - 6.0F, HEIGHT / 2.0F, 30.0F, 0xFFFFFF, 1.0F);
            frames[drawing] = draw();
        }
        assertFrame(frames[0], frames[1], getTolerance());
        final int lit = frames[0][HEIGHT / 2 * WIDTH + 20] & RGB;
        final int unlit = frames[0][HEIGHT / 2 * WIDTH + WIDTH / 2 - 3] & RGB;
        assertNotEquals(hex(lit), hex(unlit));
        assertNotEquals(hex(unlit), hex(frames[0][HEIGHT / 2 * WIDTH + WIDTH / 2 + 4]));
    }

    /**
     * Adds the wide scene of the guard (ADR-0452): each pixel of the logical frame and of its guard band of its own
     * color, at layer {@code 0}, in a viewport that covers the band; the next entries take the whole frame again.
     */
    private void wideScene()
    {
        final int wide = WIDTH + 2 * GUARD;
        final int[] argb = new int[wide * HEIGHT];
        for (int i = 0; i < argb.length; i++)
        {
            argb[i] = OPAQUE | guardScene(i % wide - GUARD, i / wide);
        }
        commands.getGuardBand().setColumns(GUARD);
        commands.setViewport(new Viewport(-GUARD, 0, wide, HEIGHT));
        commands.add(texture(wide, argb), 0, 0, wide, HEIGHT);
    }

    /**
     * Checks that a pixel shows a pixel of the wide scene of the guard.
     *
     * @param frame The frame.
     * @param x The column of the pixel.
     * @param y The row of the pixel.
     * @param column The column of the pixel of the scene, in the logical frame.
     * @param row The row of the pixel of the scene.
     */
    private static void assertGuardScene(int[] frame, int x, int y, long column, int row)
    {
        assertEquals(hex(guardScene((int) column, row)), hex(frame[y * WIDTH + x]), () -> place(x, y));
    }

    /**
     * With a guard band, a line scroll whose viewport covers the band shifts the columns of the band into the logical
     * frame instead of repeating its edge pixel, the band itself never presented: a line shifted to the right shows
     * the columns left of the frame, a line shifted to the left those right of it, and a shift beyond the band repeats
     * the edge pixel of the band (ADR-0452, REQ-RASTER-002).
     */
    @Test
    void testLineScrollGuard()
    {
        start();
        wideScene();
        commands.lineScroll(0, offsets());
        commands.resetViewport();

        final int[] frame = draw();

        for (int i = 0; i < frame.length; i++)
        {
            final int x = i % WIDTH;
            final int y = i / WIDTH;
            assertGuardScene(frame, x, y, Math.clamp((long) x - offset(y), -GUARD, WIDTH + GUARD - 1), y);
        }
        assertGuardScene(frame, 0, 1, -1, 1);
        assertGuardScene(frame, WIDTH - 1, 2, WIDTH, 2);
    }

    /**
     * With a guard band, the walk of a line of a line scroll still starts at the column {@code 0} of the logical
     * frame: the pixel {@code x} shows the column {@code floor((start + x * step) / ONE)}, kept inside the viewport
     * that covers the band (ADR-0452, ADR-0256, REQ-RASTER-002).
     */
    @Test
    void testLineScrollGuardSteps()
    {
        start();
        wideScene();
        final LineTable table = offsets();
        table.set(0, 0, 0, 2 * ONE);
        table.set(1, 1, (WIDTH + 1) * ONE, -ONE);
        table.set(2, 2, -3 * ONE, ONE / 2);
        commands.lineScroll(0, table);
        commands.resetViewport();

        final int[] frame = draw();

        for (int x = 0; x < WIDTH; x++)
        {
            assertGuardScene(frame, x, 0, Math.min(2L * x, WIDTH + GUARD - 1), 0);
            assertGuardScene(frame, x, 1, WIDTH + 1L - x, 1);
            assertGuardScene(frame, x, 2, Math.floorDiv(-3 * ONE + x * (ONE / 2), ONE), 2);
        }
    }

    /**
     * With a guard band, a line scroll whose viewport stays inside the logical frame repeats its edge pixel as
     * without guard, and an entry of the whole-frame viewport is cut at the edge of the logical frame (ADR-0452,
     * ADR-0245 decision 11).
     */
    @Test
    void testLineScrollGuardUnused()
    {
        start();
        wideScene();
        commands.resetViewport();
        commands.lineScroll(0, offsets());

        final int[] frame = draw();

        for (int i = 0; i < frame.length; i++)
        {
            final int x = i % WIDTH;
            final int y = i / WIDTH;
            assertGuardScene(frame, x, y, Math.clamp((long) x - offset(y), 0, WIDTH - 1), y);
        }
    }

    /**
     * A guard band changes no pixel of the logical frame drawn by viewports inside it: entries, entries given a line
     * table, a viewport with a zoom, a line scroll and a lighting give the same frame with and without guard, and the
     * guard is followed from a frame to the next (ADR-0452).
     */
    @Test
    void testGuardKeepsFrame()
    {
        start();
        final int[][] frames = new int[3][];
        final int[] guards =
        {
            0, GUARD + 3, 0
        };
        for (int drawing = 0; drawing < frames.length; drawing++)
        {
            commands.clear();
            commands.getGuardBand().setColumns(guards[drawing]);
            background();
            plane(walks(), 3 * IMAGE_WIDTH, WrapMode.REPEAT).position(3.0F, 2.0F);
            commands.setViewport(new Viewport(8, 14, 40, 30, 2.0F));
            rectangle(OVERLAY, 2, 3, 5, 4).layer(1);
            plane(rows(8), 9, WrapMode.CLAMP).position(-1.0F, 6.0F);
            commands.lineScroll(1, offsets());
            commands.lighting(1, AMBIENT);
            commands.light(10.0F, 8.0F, 20.0F, 0xFFFFFF, 1.0F);
            commands.resetViewport();
            rectangle(MARK, WIDTH - 3, 0, 6, 2).layer(2);
            frames[drawing] = draw();
        }
        assertFrame(frames[0], frames[1], 0);
        assertFrame(frames[0], frames[2], 0);
    }
}
