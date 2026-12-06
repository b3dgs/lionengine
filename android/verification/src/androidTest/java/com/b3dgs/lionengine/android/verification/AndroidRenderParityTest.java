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
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Hqx;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * GPU parity of {@code render-opengl} on the OpenGL ES 2.0 context of a device (ADR-0144, ADR-0169): {@code HQ2X} and
 * {@code HQ3X}, drawn by the hqx shaders compiled as {@code #version 100} with their rules, give the pixels of the CPU
 * {@link Hqx} of {@code render-api} (REQ-FILTER-004); the tint and the alpha applied per frame give the colors of the CPU
 * bake of {@code graphics} (REQ-SPRITE-004, ADR-0056); the additive and multiply blend modes give the colors of their
 * formulas (REQ-SPRITE-014, ADR-0196). The surface is read back on the GL thread right after a present.
 * The same checks ran on desktop OpenGL 2.1 (Mesa llvmpipe) when the batch was written, and run in every Linux build in
 * {@code DesktopRendererParityTest} and {@code LwjglRenderWindowTest}.
 */
@RunWith(AndroidJUnit4.class)
public final class AndroidRenderParityTest
{
    /** Logical frame width. */
    private static final int WIDTH = 64;
    /** Logical frame height. */
    private static final int HEIGHT = 48;
    /** Side of the pattern of the hqx tests. */
    private static final int PATTERN = 8;
    /** Frames presented before a capture. */
    private static final int SETTLE = 4;
    /** Tolerance of a color channel read from the surface. */
    private static final int TOLERANCE = 2;
    /** Colors of the parity test, opaque and translucent. */
    private static final int[] COLORS =
    {
        0xFFC08040, 0xFF20E0A0, 0x80FFFFFF, 0xC0102030
    };
    /** Tint of the parity test. */
    private static final int TINT = 0xC0FF8040;
    /** Alpha of the parity test. */
    private static final float ALPHA = 0.75F;
    /** Background of the blend test, the destination of each blended square. */
    private static final int DESTINATION = 0xFF406080;
    /** Modes of the blend test, one row of squares each. */
    private static final BlendMode[] MODES =
    {
        BlendMode.ADDITIVE, BlendMode.MULTIPLY
    };
    /** Sources of the blend test: white, mid-grey, half-transparent orange, and mid-grey at half the opacity. */
    private static final int[] SOURCES =
    {
        0xFFFFFFFF, 0xFF808080, 0x80FF8000, 0xFF808080
    };
    /** Alpha of each source of the blend test. */
    private static final float[] SOURCE_ALPHAS =
    {
        1.0F, 1.0F, 1.0F, 0.5F
    };

    /**
     * Returns the pattern of the hqx tests: a white staircase, a red diagonal and a green dot, which hqx smooths, on
     * black.
     *
     * @return The pixels of the pattern, {@value #PATTERN} by {@value #PATTERN}.
     */
    static int[] pattern()
    {
        final int[] pixels = new int[PATTERN * PATTERN];
        for (int y = 0; y < PATTERN; y++)
        {
            for (int x = 0; x < PATTERN; x++)
            {
                final int color;
                if (x <= y / 2)
                {
                    color = 0xFFFFFFFF;
                }
                else if (x == PATTERN - 1 - y)
                {
                    color = 0xFFFF0000;
                }
                else
                {
                    color = x == 5 && y == 6 ? 0xFF00FF00 : 0xFF000000;
                }
                pixels[y * PATTERN + x] = color;
            }
        }
        return pixels;
    }

    /**
     * Returns the logical frame of the hqx tests: the pattern at the top-left corner of a black frame.
     *
     * @return The pixels of the frame.
     */
    static int[] frame()
    {
        final int[] frame = new int[WIDTH * HEIGHT];
        final int[] pattern = pattern();
        for (int i = 0; i < frame.length; i++)
        {
            frame[i] = 0xFF000000;
        }
        for (int y = 0; y < PATTERN; y++)
        {
            System.arraycopy(pattern, y * PATTERN, frame, y * WIDTH, PATTERN);
        }
        return frame;
    }

    /**
     * Enlarges a frame with the CPU {@link Hqx}.
     *
     * @param source The frame.
     * @param width The frame width.
     * @param height The frame height.
     * @param scale The scale of hqx.
     * @return The enlarged frame.
     */
    static int[] enlarge(int[] source, int width, int height, int scale)
    {
        final int[] target = new int[scale * scale * width * height];
        new Hqx(scale).apply(source, width, height, target, scale * width, scale * height);
        return target;
    }

    /**
     * Returns the device pixel showing a pixel of the enlarged frame, sampled nearest-neighbor into the geometry.
     *
     * @param enlarged The x or y of the pixel in the enlarged frame.
     * @param origin The x or y of the geometry.
     * @param size The width or height of the geometry.
     * @param logical The width or height of the logical frame.
     * @param scale The scale of hqx.
     * @return The device pixel at the center of the enlarged pixel.
     */
    static int device(int enlarged, int origin, int size, int logical, int scale)
    {
        return origin + (int) Math.floor((enlarged + 0.5) * size / ((double) scale * logical));
    }

    /**
     * Bakes a tint and an alpha into a pixel, with the CPU formula of {@code graphics} (ADR-0056).
     *
     * @param argb The pixel.
     * @param tint The tint.
     * @param alpha The alpha.
     * @return The baked pixel.
     */
    static int baked(int argb, int tint, float alpha)
    {
        int result = 0;
        for (int shift = 0; shift < 24; shift += 8)
        {
            final int value = (int) (((argb >>> shift) & 0xFF) * ((tint >>> shift) & 0xFF) / 255.0 + 0.5);
            result |= value << shift;
        }
        final int opacity = (int) ((argb >>> 24) * ((tint >>> 24) / 255.0) * alpha + 0.5);
        return result | opacity << 24;
    }

    /**
     * Combines a source with an opaque destination by a blend mode, with the formulas of ADR-0196: {@code d + s * a}
     * capped at 255 for {@link BlendMode#ADDITIVE}, {@code d * (1 - a + a * s / 255)} for {@link BlendMode#MULTIPLY},
     * each channel rounded half up, the result opaque.
     *
     * @param mode The blend mode, {@link BlendMode#ADDITIVE} or {@link BlendMode#MULTIPLY}.
     * @param destination The destination.
     * @param source The source.
     * @param alpha The alpha of the entry.
     * @return The combined pixel.
     */
    static int blended(BlendMode mode, int destination, int source, float alpha)
    {
        final double opacity = (source >>> 24) / 255.0 * alpha;
        int result = 0xFF000000;
        for (int shift = 0; shift < 24; shift += 8)
        {
            final int d = destination >>> shift & 0xFF;
            final int s = source >>> shift & 0xFF;
            final double value;
            if (mode == BlendMode.ADDITIVE)
            {
                value = d + s * opacity;
            }
            else
            {
                value = d * (1.0 - opacity + opacity * s / 255.0);
            }
            result |= Math.min(255, (int) (value + 0.5)) << shift;
        }
        return result;
    }

    /**
     * Tells whether a color read from the surface is the expected one within the tolerance.
     *
     * @param expected The expected color.
     * @param actual The color read.
     * @return {@code true} if each channel is within the tolerance.
     */
    static boolean isColor(int expected, int actual)
    {
        for (int shift = 0; shift < 24; shift += 8)
        {
            if (Math.abs((expected >> shift & 0xFF) - (actual >> shift & 0xFF)) > TOLERANCE)
            {
                return false;
            }
        }
        return true;
    }

    /**
     * Fills the frame of the hqx tests.
     *
     * @param textures The texture store.
     * @param commands The commands.
     */
    static void fillPattern(TextureStore textures, CommandBuffer commands)
    {
        commands.add(textures.create(PATTERN, PATTERN, pattern()), 0, 0, PATTERN, PATTERN);
    }

    /**
     * Fills the frame of the color test: each color tinted and faded in the upper row, baked on the CPU in the lower
     * row, in squares of 8 pixels.
     *
     * @param textures The texture store.
     * @param commands The commands.
     */
    static void fillColors(TextureStore textures, CommandBuffer commands)
    {
        for (int i = 0; i < COLORS.length; i++)
        {
            final int plain = textures.create(1, 1, new int[]
            {
                COLORS[i]
            });
            final int bake = textures.create(1, 1, new int[]
            {
                baked(COLORS[i], TINT, ALPHA)
            });
            final float x = 8.0F * i;
            commands.add(plain, 0, 0, 1, 1).position(x, 0.0F).scale(8.0F, 8.0F).tint(TINT).alpha(ALPHA);
            commands.add(bake, 0, 0, 1, 1).position(x, 8.0F).scale(8.0F, 8.0F);
        }
    }

    /**
     * Fills the frame of the blend test: the destination over the whole frame, then one row of squares of 8 pixels per
     * mode, one square per source, the rows 16 pixels apart.
     *
     * @param textures The texture store.
     * @param commands The commands.
     */
    static void fillBlend(TextureStore textures, CommandBuffer commands)
    {
        final int background = textures.create(1, 1, new int[]
        {
            DESTINATION
        });
        commands.add(background, 0, 0, 1, 1).scale((float) WIDTH, (float) HEIGHT);
        for (int i = 0; i < SOURCES.length; i++)
        {
            final int source = textures.create(1, 1, new int[]
            {
                SOURCES[i]
            });
            for (int row = 0; row < MODES.length; row++)
            {
                commands.add(source, 0, 0, 1, 1)
                        .position(8.0F * i, 16.0F * row)
                        .scale(8.0F, 8.0F)
                        .alpha(SOURCE_ALPHAS[i])
                        .layer(1)
                        .blend(MODES[row]);
            }
        }
    }

    /**
     * Compares the squares of the blend test of a surface with the formulas of their modes.
     *
     * @param surface The surface read back.
     * @param surfaceWidth The surface width.
     * @param geometry The presentation geometry.
     * @return The mismatches, empty if none.
     */
    static List<String> compareBlend(int[] surface, int surfaceWidth, PresentationGeometry geometry)
    {
        final List<String> mismatches = new ArrayList<>();
        for (int row = 0; row < MODES.length; row++)
        {
            final int y = geometry.y() + (int) ((16 * row + 4) * geometry.scaleY());
            for (int i = 0; i < SOURCES.length; i++)
            {
                final int x = geometry.x() + (int) ((8 * i + 4) * geometry.scaleX());
                final int wanted = blended(MODES[row], DESTINATION, SOURCES[i], SOURCE_ALPHAS[i]);
                final int actual = surface[y * surfaceWidth + x];
                if (!isColor(wanted, actual))
                {
                    mismatches.add(MODES[row] + " " + i + ": " + Integer.toHexString(actual) + " not "
                                   + Integer.toHexString(wanted));
                }
            }
        }
        final int y = geometry.y() + (int) (12 * geometry.scaleY());
        final int x = geometry.x() + (int) (4 * geometry.scaleX());
        if (!isColor(DESTINATION, surface[y * surfaceWidth + x]))
        {
            mismatches.add("destination: " + Integer.toHexString(surface[y * surfaceWidth + x]));
        }
        return mismatches;
    }

    /**
     * Compares the enlarged pattern area of a surface with the CPU {@link Hqx}.
     *
     * @param surface The surface read back.
     * @param surfaceWidth The surface width.
     * @param geometry The presentation geometry.
     * @param scale The scale of hqx.
     * @return The mismatches, at most ten, empty if none.
     */
    static List<String> compareHqx(int[] surface, int surfaceWidth, PresentationGeometry geometry, int scale)
    {
        final int[] expected = enlarge(frame(), WIDTH, HEIGHT, scale);
        final List<String> mismatches = new ArrayList<>();
        for (int y = 0; y < scale * (PATTERN + 2) && mismatches.size() < 10; y++)
        {
            for (int x = 0; x < scale * (PATTERN + 2) && mismatches.size() < 10; x++)
            {
                final int px = device(x, geometry.x(), geometry.width(), WIDTH, scale);
                final int py = device(y, geometry.y(), geometry.height(), HEIGHT, scale);
                final int wanted = expected[y * scale * WIDTH + x];
                final int actual = surface[py * surfaceWidth + px];
                if (!isColor(wanted, actual))
                {
                    mismatches.add(x + "," + y + ": " + Integer.toHexString(actual) + " not "
                                   + Integer.toHexString(wanted));
                }
            }
        }
        return mismatches;
    }

    /**
     * Creates a full-window request.
     *
     * @param filters The filters.
     * @return The request.
     */
    private static DisplayRequest request(List<OutputFilter> filters)
    {
        return new DisplayRequest(ScreenMode.FULL_WINDOW, null, null, ScalingPolicy.FIT, filters);
    }

    /**
     * Creates the test.
     */
    public AndroidRenderParityTest()
    {
        super();
    }

    /**
     * {@code HQ2X} is kept, and at a scale of at least 2 each pixel of the doubled pattern shows the color the CPU
     * {@link Hqx} gives it; the staircase and the diagonal are smoothed, so the result is not the frame doubled.
     */
    @Test
    public void testHq2x()
    {
        assertHqx(OutputFilter.HQ2X, Hqx.MIN_SCALE);
    }

    /**
     * {@code HQ3X} is kept, and at a scale of at least 3 each pixel of the tripled pattern shows the color the CPU
     * {@link Hqx} gives it.
     */
    @Test
    public void testHq3x()
    {
        assertHqx(OutputFilter.HQ3X, Hqx.MAX_SCALE);
    }

    /**
     * Presents the pattern with an hqx filter and compares the enlarged pattern with the CPU {@link Hqx}.
     *
     * @param filter The filter, {@code HQ2X} or {@code HQ3X}.
     * @param scale Its scale, which the presentation scale of the device must reach.
     */
    private static void assertHqx(OutputFilter filter, int scale)
    {
        final SurfaceGame game = new SurfaceGame(WIDTH,
                                                 HEIGHT,
                                                 request(List.of(filter)),
                                                 AndroidRenderParityTest::fillPattern);
        try (ActivityScenario<GameActivity> scenario = ActivityScenario.launch(GameActivity.class))
        {
            scenario.onActivity(game::start);
            assertTrue(SurfaceGame.waitFor(() -> game.frames.get() >= SETTLE && game.surfaceWidth > 0));
            final int[] surface = game.capture();
            assertNotNull(surface);

            assertEquals(List.of(filter), game.result.effective().filters());
            final PresentationGeometry geometry = game.geometry;
            assertEquals(geometry.toString(), scale, Hqx.scaleOf(filter, geometry.scaleX(), geometry.scaleY()));
            assertEquals(List.of(), compareHqx(surface, game.surfaceWidth, geometry, scale));
        }
    }

    /**
     * Each color drawn tinted and faded by the GPU matches the same color baked on the CPU and drawn plain, both
     * blended over the black frame (REQ-SPRITE-004).
     */
    @Test
    public void testColorParity()
    {
        final SurfaceGame game = new SurfaceGame(WIDTH, HEIGHT, request(List.of()), AndroidRenderParityTest::fillColors);
        try (ActivityScenario<GameActivity> scenario = ActivityScenario.launch(GameActivity.class))
        {
            scenario.onActivity(game::start);
            assertTrue(SurfaceGame.waitFor(() -> game.frames.get() >= SETTLE && game.surfaceWidth > 0));
            final int[] surface = game.capture();
            assertNotNull(surface);

            final PresentationGeometry geometry = game.geometry;
            final int width = game.surfaceWidth;
            for (int i = 0; i < COLORS.length; i++)
            {
                final int x = geometry.x() + (int) ((8 * i + 4) * geometry.scaleX());
                final int tinted = surface[(geometry.y() + (int) (4 * geometry.scaleY())) * width + x];
                final int bake = surface[(geometry.y() + (int) (12 * geometry.scaleY())) * width + x];
                assertTrue(Integer.toHexString(tinted) + " not " + Integer.toHexString(bake), isColor(bake, tinted));
                assertNotEquals(Integer.toHexString(tinted), 0xFF000000, tinted);
            }
        }
    }

    /**
     * Each square drawn with the additive or the multiply blend mode over the destination shows the color of the
     * formula of its mode within the tolerance, and the destination between the rows is unchanged (REQ-SPRITE-014).
     */
    @Test
    public void testBlendParity()
    {
        final SurfaceGame game = new SurfaceGame(WIDTH, HEIGHT, request(List.of()), AndroidRenderParityTest::fillBlend);
        try (ActivityScenario<GameActivity> scenario = ActivityScenario.launch(GameActivity.class))
        {
            scenario.onActivity(game::start);
            assertTrue(SurfaceGame.waitFor(() -> game.frames.get() >= SETTLE && game.surfaceWidth > 0));
            final int[] surface = game.capture();
            assertNotNull(surface);

            assertEquals(List.of(), compareBlend(surface, game.surfaceWidth, game.geometry));
        }
    }
}
