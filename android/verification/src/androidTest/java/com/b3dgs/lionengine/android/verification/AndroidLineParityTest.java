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
package com.b3dgs.lionengine.android.verification;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.LineTable;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.render.WrapMode;

/**
 * Line parity of {@code render-opengl} on the OpenGL ES 2.0 context of a device (ADR-0256, ADR-0260, REQ-FLOOR-002,
 * REQ-FLOOR-003, REQ-RASTER-002): the entries given a line table, drawn as strips of one pixel row by the sprite
 * program, and a line-scroll stage, drawn from a copy of the frame, show at each pixel the texel of the exact walk,
 * computed here from the same whole numbers. The frame holds a floor and a ceiling of the model of the perspective
 * floor at two depths and scrolls, the ceiling with transparent texels, a clamped entry with a tint and an alpha,
 * and, under them, a line scroll in a viewport whose lines are shifted, mirrored and, for some, magnified, with a
 * square of a higher layer drawn over its result. The surface is read back on the GL thread right after a present.
 * The same rules are checked on desktop OpenGL 2.1 by the line contract of the {@code render-api} test JAR.
 */
@RunWith(AndroidJUnit4.class)
public final class AndroidLineParityTest
{
    /**
     * Logical frame width: not a power of two, as the width of the image, so that no texture coordinate of a strip is
     * an exact number in single precision.
     */
    static final int WIDTH = 60;
    /** Logical frame height. */
    static final int HEIGHT = 48;
    /** Frames presented before a capture. */
    private static final int SETTLE = 4;
    /** Tolerance of a color channel of a tinted or faded pixel read from the surface. */
    private static final int TOLERANCE = 2;
    /** Color of the frame under the entries. */
    private static final int BACKGROUND = 0xFF406080;
    /** Color of the square drawn over the line scroll. */
    private static final int OVERLAY = 0xFF00FF00;
    /** Width of the image of the planes, in texels. */
    private static final int IMAGE_WIDTH = 12;
    /** Rows of the planes and of their image. */
    private static final int ROWS = 8;
    /** One pixel of a position or of a step. */
    private static final int ONE = LineTable.ONE;
    /** Tint of the clamped entry. */
    private static final int TINT = 0xC0FF8040;
    /** Alpha of the clamped entry. */
    private static final float ALPHA = 0.75F;
    /** Viewport of the line scroll: x, y, width, height. */
    private static final int[] SCROLL =
    {
        4, 26, 56, 20
    };
    /** Rectangle of the frame where a pixel is compared within the tolerance: x, y, width, height. */
    private static final int[] BLENDED =
    {
        4, 24, 20, 2
    };

    /**
     * Creates the pixels of the image of a plane: each texel of its own color.
     *
     * @param holes {@code true} for one texel in five transparent.
     * @return The pixels.
     */
    static int[] image(boolean holes)
    {
        final int[] argb = new int[IMAGE_WIDTH * ROWS];
        for (int i = 0; i < argb.length; i++)
        {
            argb[i] = (holes && i % 5 == 2 ? 0 : 0xFF000000) | (i + 64) << 16 | (255 - i) << 8 | (i * 7 & 0xFF);
        }
        return argb;
    }

    /**
     * Writes the table of a plane by the model of the perspective floor (ADR-0256, decision 16).
     *
     * @param scaleTop The scale of the far edge.
     * @param scaleBottom The scale of the near edge.
     * @param scroll The scroll in pixels.
     * @param ceiling {@code true} for the plane upside down.
     * @return The table, of one line per row of the image.
     */
    static LineTable plane(double scaleTop, double scaleBottom, double scroll, boolean ceiling)
    {
        final LineTable table = new LineTable(ROWS);
        final double loops = scroll / (IMAGE_WIDTH * scaleBottom);
        final double phase = (loops - Math.floor(loops)) * IMAGE_WIDTH;
        for (int line = 0; line < ROWS; line++)
        {
            final int row = ceiling ? ROWS - 1 - line : line;
            final double scale = scaleTop + (scaleBottom - scaleTop) * (row + 0.5) / ROWS;
            final double first = (0.5 - WIDTH / 2.0) / scale + phase;
            final double wrapped = first - Math.floor(first / IMAGE_WIDTH) * IMAGE_WIDTH;
            table.set(line, row, (int) Math.floor(wrapped * ONE), (int) Math.round(ONE / scale));
        }
        return table;
    }

    /**
     * Creates the table of the line scroll: each line of its viewport shifted by its own offset, the lower half
     * showing the upper half mirrored, one line in four magnified twice.
     *
     * @return The table, of one line per line of the frame.
     */
    static LineTable scroll()
    {
        final LineTable table = new LineTable(HEIGHT);
        final int middle = SCROLL[1] + SCROLL[3] / 2;
        for (int y = SCROLL[1]; y < SCROLL[1] + SCROLL[3]; y++)
        {
            final int row = y < middle ? y : 2 * middle - 1 - y;
            table.set(y, row, (y % 7 - 3) * ONE, y % 4 == 0 ? ONE / 2 : ONE);
        }
        return table;
    }

    /**
     * Fills the commands of the frame.
     *
     * @param textures The texture store of the renderer.
     * @param commands The commands.
     */
    static void fill(TextureStore textures, CommandBuffer commands)
    {
        final int background = textures.create(1, 1, new int[]
        {
            BACKGROUND
        });
        commands.add(background, 0, 0, 1, 1).scale((float) WIDTH, (float) HEIGHT);
        final int floor = textures.create(IMAGE_WIDTH, ROWS, image(false));
        final int clouds = textures.create(IMAGE_WIDTH, ROWS, image(true));
        commands.add(clouds, 0, 0, IMAGE_WIDTH, ROWS)
                .position(0.0F, 2.0F)
                .lines(plane(0.75, 3.0, -5.3, true), WIDTH, WrapMode.REPEAT);
        commands.add(floor, 0, 0, IMAGE_WIDTH, ROWS)
                .position(0.0F, 14.0F)
                .lines(plane(0.5, 2.0, 3.7, false), WIDTH, WrapMode.REPEAT);
        commands.add(floor, 4, 2, 8, 2)
                .position((float) BLENDED[0], (float) BLENDED[1])
                .tint(TINT)
                .alpha(ALPHA)
                .lines(new LineTable(BLENDED[3]), BLENDED[2], WrapMode.CLAMP);
        commands.setViewport(new Viewport(SCROLL[0], SCROLL[1], SCROLL[2], SCROLL[3]));
        commands.add(floor, 0, 0, IMAGE_WIDTH, ROWS)
                .position(-3.5F, 1.0F)
                .lines(plane(1.0, 4.0, 100_000.25, false), WIDTH, WrapMode.REPEAT);
        commands.lineScroll(0, scroll());
        commands.resetViewport();
        final int overlay = textures.create(1, 1, new int[]
        {
            OVERLAY
        });
        commands.add(overlay, 0, 0, 1, 1).position(30.0F, 40.0F).scale(4.0F, 4.0F).layer(1);
    }

    /**
     * Lays an entry given a line table over a frame by the rule of the walk, with the formula of the normal blend
     * mode (ADR-0196).
     *
     * @param frame The frame, opaque colors by row.
     * @param image The pixels of its texture, {@link #IMAGE_WIDTH} texels wide.
     * @param source Its source rectangle, then its position, its width in pixels, and its viewport: x, y, width,
     *            height of each.
     * @param table Its table.
     * @param clamped {@code true} if its walk is kept inside its source rectangle, {@code false} if it is repeated.
     * @param opacity Its tint, then its alpha in hundredths.
     */
    static void lay(int[] frame, int[] image, int[] source, LineTable table, boolean clamped, int[] opacity)
    {
        for (int i = 0; i < frame.length; i++)
        {
            final int x = i % WIDTH - source[4] - source[7];
            final int y = i / WIDTH - source[5] - source[8];
            final boolean clipped = i % WIDTH < source[7] || i % WIDTH >= source[7] + source[9]
                                    || i / WIDTH < source[8]
                                    || i / WIDTH >= source[8] + source[10];
            if (!clipped && x >= 0 && x < source[6] && y >= 0 && y < table.getLineCount())
            {
                final long position = Math.floorDiv(table.getStart(y) + (long) x * table.getStep(y), (long) ONE);
                final long column = clamped ? Math.max(0L, Math.min(position, source[2] - 1L))
                                            : Math.floorMod(position, (long) source[2]);
                final int texel = image[(source[1] + table.getSourceRow(y)) * IMAGE_WIDTH + source[0] + (int) column];
                final double alpha = (texel >>> 24) / 255.0 * ((opacity[0] >>> 24) / 255.0) * (opacity[1] / 100.0);
                int result = 0xFF000000;
                for (int shift = 0; shift <= 16; shift += 8)
                {
                    final double tinted = (texel >> shift & 0xFF) * (opacity[0] >> shift & 0xFF) / 255.0;
                    final double under = frame[i] >> shift & 0xFF;
                    result |= (int) (tinted * alpha + under * (1.0 - alpha) + 0.5) << shift;
                }
                frame[i] = result;
            }
        }
    }

    /**
     * Computes the expected frame: the entries by the rule of the walk, the line scroll by its rule inside its
     * viewport, the square over it.
     *
     * @return The colors of the frame pixels, opaque, by row.
     */
    static int[] expected()
    {
        final int[] frame = new int[WIDTH * HEIGHT];
        Arrays.fill(frame, BACKGROUND);
        final int[] plain =
        {
            CommandBuffer.NO_TINT, 100
        };
        lay(frame, image(true), new int[]
        {
            0, 0, IMAGE_WIDTH, ROWS, 0, 2, WIDTH, 0, 0, WIDTH, HEIGHT
        }, plane(0.75, 3.0, -5.3, true), false, plain);
        lay(frame, image(false), new int[]
        {
            0, 0, IMAGE_WIDTH, ROWS, 0, 14, WIDTH, 0, 0, WIDTH, HEIGHT
        }, plane(0.5, 2.0, 3.7, false), false, plain);
        lay(frame, image(false), new int[]
        {
            4, 2, 8, 2, BLENDED[0], BLENDED[1], BLENDED[2], 0, 0, WIDTH, HEIGHT
        }, new LineTable(BLENDED[3]), true, new int[]
        {
            TINT, 75
        });
        lay(frame, image(false), new int[]
        {
            0, 0, IMAGE_WIDTH, ROWS, -4, 1, WIDTH, SCROLL[0], SCROLL[1], SCROLL[2], SCROLL[3]
        }, plane(1.0, 4.0, 100_000.25, false), false, plain);
        final int[] before = frame.clone();
        final LineTable table = scroll();
        for (int y = SCROLL[1]; y < SCROLL[1] + SCROLL[3]; y++)
        {
            for (int x = SCROLL[0]; x < SCROLL[0] + SCROLL[2]; x++)
            {
                final long position = Math.floorDiv(table.getStart(y) + (long) x * table.getStep(y), (long) ONE);
                final int column = (int) Math.max(SCROLL[0], Math.min(position, SCROLL[0] + SCROLL[2] - 1L));
                final int row = Math.max(SCROLL[1], Math.min(table.getSourceRow(y), SCROLL[1] + SCROLL[3] - 1));
                frame[y * WIDTH + x] = before[row * WIDTH + column];
            }
        }
        for (int i = 0; i < 16; i++)
        {
            frame[(40 + i / 4) * WIDTH + 30 + i % 4] = OVERLAY;
        }
        return frame;
    }

    /**
     * Compares a frame with the expected colors.
     *
     * @param frame The colors of the frame pixels, by row.
     * @return The first mismatches, empty if every pixel is the expected one: within the tolerance for the entry with
     *         a tint and an alpha, exactly elsewhere.
     */
    static List<String> compare(int[] frame)
    {
        final int[] wanted = expected();
        final List<String> mismatches = new ArrayList<>();
        for (int i = 0; i < frame.length && mismatches.size() < 10; i++)
        {
            final int x = i % WIDTH - BLENDED[0];
            final int y = i / WIDTH - BLENDED[1];
            final boolean blended = x >= 0 && x < BLENDED[2] && y >= 0 && y < BLENDED[3];
            int largest = 0;
            for (int shift = 0; shift < 24; shift += 8)
            {
                largest = Math.max(largest, Math.abs((wanted[i] >> shift & 0xFF) - (frame[i] >> shift & 0xFF)));
            }
            if (largest > (blended ? TOLERANCE : 0))
            {
                mismatches.add(i % WIDTH + "," + i / WIDTH + ": " + Integer.toHexString(frame[i]) + " not "
                               + Integer.toHexString(wanted[i]));
            }
        }
        return mismatches;
    }

    /**
     * Creates the test.
     */
    public AndroidLineParityTest()
    {
        super();
    }

    /**
     * Each pixel of the frame shows the texel of the exact walk: the planes, floor and ceiling, exactly; the entry
     * with a tint and an alpha within the tolerance; the lines of the line scroll shifted, mirrored and magnified
     * inside its viewport, exactly; the square of the layer above unmoved (REQ-FLOOR-002, REQ-FLOOR-003,
     * REQ-RASTER-002).
     */
    @Test
    public void testLineParity()
    {
        final DisplayRequest request = new DisplayRequest(ScreenMode.FULL_WINDOW,
                                                          null,
                                                          null,
                                                          ScalingPolicy.FIT,
                                                          List.of());
        final SurfaceGame game = new SurfaceGame(WIDTH, HEIGHT, request, AndroidLineParityTest::fill);
        try (ActivityScenario<GameActivity> scenario = ActivityScenario.launch(GameActivity.class))
        {
            scenario.onActivity(game::start);
            assertTrue(SurfaceGame.waitFor(() -> game.frames.get() >= SETTLE && game.surfaceWidth > 0));
            final int[] surface = game.capture();
            assertNotNull(surface);

            final PresentationGeometry geometry = game.geometry;
            final int[] frame = new int[WIDTH * HEIGHT];
            for (int i = 0; i < frame.length; i++)
            {
                final int x = geometry.x() + (int) ((i % WIDTH + 0.5) * geometry.scaleX());
                final int y = geometry.y() + (int) ((i / WIDTH + 0.5) * geometry.scaleY());
                frame[i] = surface[y * game.surfaceWidth + x];
            }
            assertEquals(List.of(), compare(frame));
        }
    }
}
