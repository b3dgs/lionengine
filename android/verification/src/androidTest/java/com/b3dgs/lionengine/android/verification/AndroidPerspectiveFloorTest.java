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
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;
import org.junit.runner.RunWith;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.ParallaxLayer;
import com.b3dgs.lionengine.graphics.PerspectiveLayer;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.LineTable;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;

/**
 * The perspective floor of {@code graphics} on the OpenGL ES 2.0 context of a device (ADR-0256, REQ-FLOOR-001,
 * REQ-FLOOR-002): the scene of {@code PerspectiveFloorExample}, whose classes are not compiled into this application,
 * rebuilt here from the classes a game uses, {@link PerspectiveLayer} and {@link ParallaxLayer}. A ceiling that drifts,
 * mountains that follow the scroll at half its distance and a floor, both planes of the same far scale, near scale and
 * speed of the near edge, are drawn over a background color that no image holds, from images made in code whose every
 * texel is opaque and of its own color. At each frame, at several scrolls (none, a fraction, a negative one, thousands
 * of pixels) and for two sets of values, every pixel the renderer presents is compared with the pixel computed here
 * from the data and from the model of the plane (ADR-0256, decision 16), never read from the layers: the row {@code i}
 * of a plane of {@code H} rows has the scale {@code top + (bottom - top) * (i + 0.5) / H}, starts at
 * {@code floor(u * 4096)} in 1/4096 of a texel, {@code u} the position at the first pixel wrapped into the width of
 * the image, and steps by {@code round(4096 / scale)}. The surface is read back on the GL thread right after a
 * present. The same scene ran on desktop OpenGL (Mesa llvmpipe) when the test was written; the example itself runs on
 * desktop AWT and on LWJGL in its own tests.
 */
@RunWith(AndroidJUnit4.class)
public final class AndroidPerspectiveFloorTest
{
    /** Logical frame width, as the other renderer device tests. */
    private static final int WIDTH = 60;
    /** Logical frame height. */
    private static final int HEIGHT = 48;
    /** Frames presented before a capture. */
    private static final int SETTLE = 4;
    /** Color of the frame under the layers: no texel of an image has it. */
    private static final int BACKGROUND = 0xFF406080;
    /** One texel in the whole numbers of a row: {@link LineTable#ONE}. */
    private static final int ONE = LineTable.ONE;
    /** Maximum number of mismatches told in a message. */
    private static final int REPORTED = 5;

    /** Width of the image of the ceiling, in texels. */
    private static final int CEILING_WIDTH = 10;
    /** Rows of the ceiling, and of its image. */
    private static final int CEILING_ROWS = 8;
    /** Top row of the ceiling on the frame. */
    private static final int CEILING_TOP = 0;
    /** Width of the image of the mountains, in pixels. */
    private static final int MOUNTAINS_WIDTH = 20;
    /** Height of the image of the mountains, in pixels. */
    private static final int MOUNTAINS_HEIGHT = 28;
    /** Top row of the mountains on the frame: under a gap of background, and under the floor at their foot. */
    private static final int MOUNTAINS_TOP = 10;
    /** Width of the image of the floor, in texels. */
    private static final int FLOOR_WIDTH = 12;
    /** Rows of the floor, and of its image. */
    private static final int FLOOR_ROWS = 16;
    /** Top row of the floor on the frame: over the foot of the mountains. */
    private static final int FLOOR_TOP = 32;
    /** Part of the scroll the mountains follow. */
    private static final double MOUNTAINS_FACTOR = 0.5;
    /** Speed of the drift of the ceiling, in pixels per second at its near edge. */
    private static final double DRIFT = 16.0;
    /** Times the drift is advanced by, in seconds: {@code 0.75} s in two steps. */
    private static final double[] DRIFT_STEPS =
    {
        0.25, 0.5
    };
    /** Render layer of the background. */
    private static final int BACKGROUND_LAYER = 0;
    /** Render layer of the ceiling, under the mountains. */
    private static final int CEILING_LAYER = 1;
    /** Render layer of the mountains, between the planes. */
    private static final int MOUNTAINS_LAYER = 2;
    /** Render layer of the floor, over the mountains. */
    private static final int FLOOR_LAYER = 3;

    /**
     * Sets of values: the scale of the far edge, the scale of the near edge and the speed of the near edge. The first
     * are the start values of the example; the others differ on the three.
     */
    private static final double[][] VALUES =
    {
        {
            0.5, 2.0, 1.0
        },
        {
            0.75, 2.5, 1.75
        }
    };
    /** Scrolls, in pixels: none, with a fraction, negative, and thousands of pixels. */
    private static final double[] SCROLLS =
    {
        0.0, 7.75, -13.4, 12_345.678
    };

    /**
     * Creates the texels of an image: each of its own opaque color, different from the background.
     *
     * @param seed The number of the image, so that no two images share a color.
     * @param count The number of texels.
     * @return The pixels, by row.
     */
    static int[] texels(int seed, int count)
    {
        final int[] argb = new int[count];
        for (int i = 0; i < count; i++)
        {
            argb[i] = 0xFF000000 | (seed * 1000 + i + 1) * 0x9E3779B1 >>> 8;
        }
        return argb;
    }

    /**
     * Wraps a value into a period.
     *
     * @param value The value.
     * @param period The period, positive.
     * @return The value in {@code [0, period)}.
     */
    static double wrap(double value, double period)
    {
        return value - period * Math.floor(value / period);
    }

    /**
     * Computes the scale of a row of a plane: linear from the far edge to the near edge.
     *
     * @param values The values: far scale, near scale, speed of the near edge.
     * @param rows The rows of the plane.
     * @param row The row, {@code 0} at the far edge.
     * @return The scale, in frame pixels per texel.
     */
    static double rowScale(double[] values, int rows, int row)
    {
        return values[0] + (values[1] - values[0]) * (row + 0.5) / rows;
    }

    /**
     * Computes the step of a row, in 1/4096 of a texel per pixel.
     *
     * @param values The values: far scale, near scale, speed of the near edge.
     * @param rows The rows of the plane.
     * @param row The row, {@code 0} at the far edge.
     * @return The step.
     */
    static int rowStep(double[] values, int rows, int row)
    {
        return (int) Math.round(ONE / rowScale(values, rows, row));
    }

    /**
     * Computes the drift of a plane at its near edge: the pixels it is worth, wrapped into the width of the image
     * there.
     * The drift moves a plane to the right, so it is taken from the phase.
     *
     * @param values The values: far scale, near scale, speed of the near edge.
     * @param width The width of the image, in texels.
     * @return The drift, in pixels.
     */
    static double drift(double[] values, int width)
    {
        double seconds = 0.0;
        for (final double step : DRIFT_STEPS)
        {
            seconds += step;
        }
        return wrap(-DRIFT * seconds, width * values[1]);
    }

    /**
     * Computes the start of a row, in 1/4096 of a texel: the position of its first pixel in the image.
     *
     * @param values The values: far scale, near scale, speed of the near edge.
     * @param width The width of the image, in texels.
     * @param rows The rows of the plane.
     * @param row The row, {@code 0} at the far edge.
     * @param scroll The scroll, in pixels.
     * @param drift The drift at the near edge, in pixels.
     * @return The start, in {@code [0, width * 4096)}.
     */
    static int rowStart(double[] values, int width, int rows, int row, double scroll, double drift)
    {
        final double phase = wrap(scroll * values[2] + drift, width * values[1]) / values[1];
        final double first = wrap((0.5 - WIDTH / 2.0) / rowScale(values, rows, row) + phase, width);
        return (int) Math.floor(first * ONE);
    }

    /**
     * Lays a plane over a frame: each pixel of each of its rows shows the texel of the walk of the row.
     *
     * @param frame The frame, opaque colors by row.
     * @param image The pixels of the image of the plane.
     * @param width The width of the image, in texels.
     * @param rows The rows of the plane.
     * @param top The top row of the plane on the frame.
     * @param ceiling {@code true} for the plane upside down: the far edge at the bottom.
     * @param values The values: far scale, near scale, speed of the near edge.
     * @param scroll The scroll, in pixels.
     * @param drift The drift at the near edge, in pixels.
     */
    static void plane(int[] frame,
                      int[] image,
                      int width,
                      int rows,
                      int top,
                      boolean ceiling,
                      double[] values,
                      double scroll,
                      double drift)
    {
        for (int line = 0; line < rows; line++)
        {
            final int row = ceiling ? rows - 1 - line : line;
            final long start = rowStart(values, width, rows, row, scroll, drift);
            final long step = rowStep(values, rows, row);
            for (int x = 0; x < WIDTH; x++)
            {
                final int texel = (int) Math.floorMod(Math.floorDiv(start + x * step, (long) ONE), (long) width);
                frame[(top + line) * WIDTH + x] = image[row * width + texel];
            }
        }
    }

    /**
     * Lays the mountains over a frame: the image at {@code floor(-scroll * factor)}, repeated on x only.
     *
     * @param frame The frame, opaque colors by row.
     * @param scroll The scroll, in pixels.
     */
    static void mountains(int[] frame, double scroll)
    {
        final int[] image = texels(2, MOUNTAINS_WIDTH * MOUNTAINS_HEIGHT);
        final int left = (int) Math.floor(-scroll * MOUNTAINS_FACTOR);
        for (int y = 0; y < MOUNTAINS_HEIGHT; y++)
        {
            for (int x = 0; x < WIDTH; x++)
            {
                frame[(MOUNTAINS_TOP + y) * WIDTH + x] = image[y * MOUNTAINS_WIDTH
                                                               + Math.floorMod(x - left, MOUNTAINS_WIDTH)];
            }
        }
    }

    /**
     * Computes the expected frame: the background, then the ceiling, the mountains and the floor, in the order of their
     * layers.
     *
     * @param values The values: far scale, near scale, speed of the near edge.
     * @param scroll The scroll, in pixels.
     * @return The colors of the frame pixels, opaque, by row.
     */
    static int[] expected(double[] values, double scroll)
    {
        final int[] frame = new int[WIDTH * HEIGHT];
        Arrays.fill(frame, BACKGROUND);
        plane(frame,
              texels(1, CEILING_WIDTH * CEILING_ROWS),
              CEILING_WIDTH,
              CEILING_ROWS,
              CEILING_TOP,
              true,
              values,
              scroll,
              drift(values, CEILING_WIDTH));
        mountains(frame, scroll);
        plane(frame,
              texels(3, FLOOR_WIDTH * FLOOR_ROWS),
              FLOOR_WIDTH,
              FLOOR_ROWS,
              FLOOR_TOP,
              false,
              values,
              scroll,
              0.0);
        return frame;
    }

    /**
     * Compares a frame with the expected colors, every pixel exactly.
     *
     * @param frame The colors of the frame pixels, by row.
     * @param wanted The expected colors.
     * @return The count of differing pixels and the first of them, empty if every pixel is the expected one.
     */
    static String compare(int[] frame, int[] wanted)
    {
        int count = 0;
        final List<String> first = new ArrayList<>();
        for (int i = 0; i < frame.length; i++)
        {
            if (((frame[i] ^ wanted[i]) & 0xFFFFFF) != 0)
            {
                count++;
                if (first.size() < REPORTED)
                {
                    first.add(i % WIDTH + "," + i / WIDTH + ": " + Integer.toHexString(frame[i]) + " not "
                              + Integer.toHexString(wanted[i]));
                }
            }
        }
        return count == 0 ? "" : count + " differing pixels, first " + first;
    }

    /**
     * Creates the test.
     */
    public AndroidPerspectiveFloorTest()
    {
        super();
    }

    /**
     * Each pixel of the frame is the pixel of the model: for each set of values and each scroll, the ceiling that
     * drifts, the mountains, the floor over their foot, the background between them; and the start and the step the
     * layers computed for each row of a plane are the ones of the model.
     */
    @Test
    public void testPerspectiveFloor()
    {
        final List<String> failures = new ArrayList<>();
        for (int set = 0; set < VALUES.length; set++)
        {
            for (final double scroll : SCROLLS)
            {
                final Scene scene = new Scene(VALUES[set], scroll);
                final int[] frame = run(scene);
                final String name = "set " + set + ", scroll " + scroll + ": ";
                final String difference = compare(frame, expected(VALUES[set], scroll));
                if (!difference.isEmpty())
                {
                    failures.add(name + difference);
                }
                if (!scene.rows().isEmpty())
                {
                    failures.add(name + "rows " + scene.rows());
                }
            }
        }
        assertEquals(List.of(), failures);
    }

    /**
     * The expected frames are not trivial: they differ between scrolls and between sets of values, each band shows
     * more than one color, the texels of the images are all different and not the background, the drift is not zero
     * and the rows of a plane do not start at the same place.
     */
    @Test
    public void testExpectedFramesAreNotTrivial()
    {
        final Set<String> seen = new HashSet<>();
        for (final double[] values : VALUES)
        {
            assertNotEquals(0.0, drift(values, CEILING_WIDTH), 0.0);
            assertNotEquals(rowStart(values, FLOOR_WIDTH, FLOOR_ROWS, 0, 1.0, 0.0),
                            rowStart(values, FLOOR_WIDTH, FLOOR_ROWS, FLOOR_ROWS - 1, 1.0, 0.0));
            for (final double scroll : SCROLLS)
            {
                final int[] frame = expected(values, scroll);
                assertTrue(seen.add(Arrays.toString(frame)));
                assertTrue(colors(frame, CEILING_TOP, CEILING_ROWS) > 1);
                assertTrue(colors(frame, MOUNTAINS_TOP, FLOOR_TOP - MOUNTAINS_TOP) > 1);
                assertTrue(colors(frame, FLOOR_TOP, FLOOR_ROWS) > 1);
                assertEquals(1, colors(frame, CEILING_ROWS, MOUNTAINS_TOP - CEILING_ROWS));
                assertEquals(BACKGROUND, frame[CEILING_ROWS * WIDTH]);
            }
        }
        for (int seed = 1; seed <= 3; seed++)
        {
            final int[] image = texels(seed, MOUNTAINS_WIDTH * MOUNTAINS_HEIGHT);
            final Set<Integer> distinct = new HashSet<>();
            for (final int texel : image)
            {
                assertTrue(distinct.add(texel));
                assertEquals(0xFF000000, texel & 0xFF000000);
                assertNotEquals(BACKGROUND, texel);
            }
            assertEquals(image.length, distinct.size());
        }
        assertFalse(seen.isEmpty());
    }

    /**
     * Counts the colors of the rows of a frame.
     *
     * @param frame The frame.
     * @param top The first row.
     * @param rows The number of rows.
     * @return The number of different colors.
     */
    private static int colors(int[] frame, int top, int rows)
    {
        final Set<Integer> colors = new HashSet<>();
        for (int i = top * WIDTH; i < (top + rows) * WIDTH; i++)
        {
            colors.add(frame[i]);
        }
        return colors.size();
    }

    /**
     * Presents a scene on a device and reads its frame back.
     *
     * @param scene The scene.
     * @return The colors of the frame pixels, by row.
     */
    private static int[] run(Scene scene)
    {
        final DisplayRequest request = new DisplayRequest(ScreenMode.FULL_WINDOW,
                                                          null,
                                                          null,
                                                          ScalingPolicy.FIT,
                                                          List.of());
        final SurfaceGame game = new SurfaceGame(WIDTH, HEIGHT, request, scene::fill);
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
            return frame;
        }
    }

    /**
     * The scene of the example, small: a ceiling, mountains and a floor, rendered once from the layers of a game.
     */
    private static final class Scene
    {
        /** The values: far scale, near scale, speed of the near edge. */
        private final double[] values;
        /** The scroll, in pixels. */
        private final double scroll;
        /** The differences between the rows the layers computed and the model, filled with the frame. */
        private final List<String> rows = new ArrayList<>();

        /**
         * Creates the scene.
         *
         * @param values The values: far scale, near scale, speed of the near edge.
         * @param scroll The scroll, in pixels.
         */
        Scene(double[] values, double scroll)
        {
            this.values = values.clone();
            this.scroll = scroll;
        }

        /**
         * Returns the differences found between the rows the layers computed and the model.
         *
         * @return The differences, empty if the layers computed every row of the model.
         */
        List<String> rows()
        {
            return rows;
        }

        /**
         * Creates an image of a cache, from texels made in code.
         *
         * @param cache The cache.
         * @param name The name of the image.
         * @param seed The number of the image.
         * @param width The width of the image.
         * @param height The height of the image.
         * @return The image, kept by the scene: the application ends with the test.
         */
        private Image image(ImageCache cache, String name, int seed, int width, int height)
        {
            final PixelBuffer pixels = new PixelBuffer(width, height);
            pixels.setPixels(texels(seed, width * height));
            return cache.add(new ResourceKey(name), "texels", pixels);
        }

        /**
         * Compares the rows of a layer with the model, once it is rendered.
         *
         * @param name The name of the plane.
         * @param layer The layer.
         * @param width The width of its image, in texels.
         * @param count The rows of the plane.
         * @param drift The drift at the near edge, in pixels.
         */
        private void check(String name, PerspectiveLayer layer, int width, int count, double drift)
        {
            for (int row = 0; row < count; row++)
            {
                final int start = rowStart(values, width, count, row, scroll, drift);
                final int step = rowStep(values, count, row);
                if (layer.getRowStart(row) != start || layer.getRowStep(row) != step)
                {
                    rows.add(name + " " + row + ": " + layer.getRowStart(row) + "," + layer.getRowStep(row) + " not "
                             + start + "," + step);
                }
            }
        }

        /**
         * Fills the commands of the frame as the example does in its constructor, its {@code apply} and its
         * {@code render}: the ceiling with its drift advanced, the mountains, the floor.
         *
         * @param textures The texture store of the renderer.
         * @param commands The commands.
         */
        void fill(TextureStore textures, CommandBuffer commands)
        {
            final int background = textures.create(1, 1, new int[]
            {
                BACKGROUND
            });
            commands.add(background, 0, 0, 1, 1).scale((float) WIDTH, (float) HEIGHT).layer(BACKGROUND_LAYER);
            final ImageCache cache = new ImageCache(new Resources(new MemoryProvider()), textures);
            final PerspectiveLayer ceiling = new PerspectiveLayer(image(cache,
                                                                        "floor/clouds.png",
                                                                        1,
                                                                        CEILING_WIDTH,
                                                                        CEILING_ROWS));
            ceiling.setOrientation(PerspectiveLayer.Orientation.CEILING);
            ceiling.setOffset(0.0, CEILING_TOP);
            ceiling.setDrift(DRIFT);
            ceiling.setLayer(CEILING_LAYER);
            final ParallaxLayer mountains = new ParallaxLayer(image(cache,
                                                                    "floor/mountains.png",
                                                                    2,
                                                                    MOUNTAINS_WIDTH,
                                                                    MOUNTAINS_HEIGHT));
            mountains.setFactor(MOUNTAINS_FACTOR, 0.0);
            mountains.setOffset(0.0, MOUNTAINS_TOP);
            mountains.setRepeat(true, false);
            mountains.setLayer(MOUNTAINS_LAYER);
            final PerspectiveLayer floor = new PerspectiveLayer(image(cache,
                                                                      "floor/floor.png",
                                                                      3,
                                                                      FLOOR_WIDTH,
                                                                      FLOOR_ROWS));
            floor.setOffset(0.0, FLOOR_TOP);
            floor.setLayer(FLOOR_LAYER);
            for (final PerspectiveLayer plane : List.of(ceiling, floor))
            {
                plane.setScale(values[0], values[1]);
                plane.setFactor(values[2], 0.0);
            }
            for (final double step : DRIFT_STEPS)
            {
                ceiling.advance(step);
            }
            ceiling.render(commands, scroll, 0.0, WIDTH, HEIGHT);
            mountains.render(commands, scroll, 0.0, WIDTH, HEIGHT);
            floor.render(commands, scroll, 0.0, WIDTH, HEIGHT);
            check("ceiling", ceiling, CEILING_WIDTH, CEILING_ROWS, drift(values, CEILING_WIDTH));
            check("floor", floor, FLOOR_WIDTH, FLOOR_ROWS, 0.0);
        }
    }
}
