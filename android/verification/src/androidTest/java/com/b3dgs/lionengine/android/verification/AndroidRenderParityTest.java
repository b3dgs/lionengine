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
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * GPU parity of {@code render-opengl} on the OpenGL ES 2.0 context of a device (ADR-0144): {@code HQ2X}, drawn by its
 * stand-in {@code Scale2x} compiled as {@code #version 100}, gives the pixels of the CPU {@code Scale2x} of
 * {@code render-awt} (REQ-FILTER-004, ADR-0063); the tint and the alpha applied per frame give the colors of the CPU
 * bake of {@code graphics} (REQ-SPRITE-004, ADR-0056). The surface is read back on the GL thread right after a present.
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
    /** Side of the pattern of the {@code Scale2x} test. */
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

    /**
     * Returns the pattern of the {@code Scale2x} test: a white staircase, a red diagonal and a green dot, which
     * {@code Scale2x} smooths, on black.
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
     * Returns the logical frame of the {@code Scale2x} test: the pattern at the top-left corner of a black frame.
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
     * Doubles a frame with {@code Scale2x} (AdvMAME2x), as {@code Scale2x} of {@code render-awt} does: the neighbors
     * beyond an edge are the edge pixel.
     *
     * @param source The frame.
     * @param width The frame width.
     * @param height The frame height.
     * @return The doubled frame.
     */
    static int[] scale2x(int[] source, int width, int height)
    {
        final int[] target = new int[4 * width * height];
        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                final int e = source[y * width + x];
                final int b = source[Math.max(0, y - 1) * width + x];
                final int h = source[Math.min(height - 1, y + 1) * width + x];
                final int d = source[y * width + Math.max(0, x - 1)];
                final int f = source[y * width + Math.min(width - 1, x + 1)];
                final boolean corners = b != h && d != f;
                final int top = 2 * y * 2 * width + 2 * x;
                final int bottom = top + 2 * width;
                target[top] = corners && d == b ? d : e;
                target[top + 1] = corners && f == b ? f : e;
                target[bottom] = corners && d == h ? d : e;
                target[bottom + 1] = corners && f == h ? f : e;
            }
        }
        return target;
    }

    /**
     * Returns the device pixel showing a pixel of the doubled frame, sampled nearest-neighbor into the geometry.
     *
     * @param doubled The x or y of the pixel in the doubled frame.
     * @param origin The x or y of the geometry.
     * @param size The width or height of the geometry.
     * @param logical The width or height of the logical frame.
     * @return The device pixel at the center of the doubled pixel.
     */
    static int device(int doubled, int origin, int size, int logical)
    {
        return origin + (int) Math.floor((doubled + 0.5) * size / (2.0 * logical));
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
     * Fills the frame of the {@code Scale2x} test.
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
     * Compares the doubled pattern area of a surface with the CPU {@code Scale2x}.
     *
     * @param surface The surface read back.
     * @param surfaceWidth The surface width.
     * @param geometry The presentation geometry.
     * @return The mismatches, at most ten, empty if none.
     */
    static List<String> compareScale2x(int[] surface, int surfaceWidth, PresentationGeometry geometry)
    {
        final int[] expected = scale2x(frame(), WIDTH, HEIGHT);
        final List<String> mismatches = new ArrayList<>();
        for (int y = 0; y < 2 * (PATTERN + 2) && mismatches.size() < 10; y++)
        {
            for (int x = 0; x < 2 * (PATTERN + 2) && mismatches.size() < 10; x++)
            {
                final int px = device(x, geometry.x(), geometry.width(), WIDTH);
                final int py = device(y, geometry.y(), geometry.height(), HEIGHT);
                final int wanted = expected[y * 2 * WIDTH + x];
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
     * {@code Scale2x} gives it; the staircase and the diagonal are smoothed, so the result is not the frame doubled.
     */
    @Test
    public void testScale2x()
    {
        final SurfaceGame game = new SurfaceGame(WIDTH,
                                                 HEIGHT,
                                                 request(List.of(OutputFilter.HQ2X)),
                                                 AndroidRenderParityTest::fillPattern);
        try (ActivityScenario<GameActivity> scenario = ActivityScenario.launch(GameActivity.class))
        {
            scenario.onActivity(game::start);
            assertTrue(SurfaceGame.waitFor(() -> game.frames.get() >= SETTLE && game.surfaceWidth > 0));
            final int[] surface = game.capture();
            assertNotNull(surface);

            assertEquals(List.of(OutputFilter.HQ2X), game.result.effective().filters());
            final PresentationGeometry geometry = game.geometry;
            assertTrue(geometry.toString(), geometry.scaleX() >= 2.0 && geometry.scaleY() >= 2.0);
            assertEquals(List.of(), compareScale2x(surface, game.surfaceWidth, geometry));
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
}
