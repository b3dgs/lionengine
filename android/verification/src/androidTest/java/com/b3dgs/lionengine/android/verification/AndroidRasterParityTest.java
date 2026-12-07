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
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * Raster parity of {@code render-opengl} on the OpenGL ES 2.0 context of a device (ADR-0245, ADR-0248,
 * REQ-RASTER-001, REQ-RASTER-005): the raster program compiled as {@code #version 100}, its index map as a
 * {@code LUMINANCE} texture and its line palette on three texture units give each pixel of an entry the color of the
 * slot of its texel on the line of the pixel, by the formulas computed here. The frame holds an image whose index map
 * covers a part of it, with translucent texels, drawn texel for pixel, mirrored, flipped, enlarged twice from a part
 * of the image, and with a tint and an alpha, under a palette that changes at every line; and an image of 255 colors, one
 * slot per texel, which reads every column of the widest palette. The surface is read back on the GL thread right
 * after a present. The same checks ran on desktop OpenGL 2.1 (Mesa llvmpipe) when the batch was written.
 */
@RunWith(AndroidJUnit4.class)
public final class AndroidRasterParityTest
{
    /** Logical frame width. */
    static final int WIDTH = 64;
    /** Logical frame height. */
    static final int HEIGHT = 48;
    /** Frames presented before a capture. */
    private static final int SETTLE = 4;
    /** Tolerance of a color channel read from the surface. */
    private static final int TOLERANCE = 2;
    /** Color of the frame under the entries. */
    private static final int BACKGROUND = 0xFF406080;
    /** Side of the image, in texels. */
    private static final int SIDE = 8;
    /** Rectangle of the index map in the image: x, y, width, height. */
    private static final int[] MAP =
    {
        1, 1, 6, 6
    };
    /** Colors per line of the palette of the image. */
    private static final int COLORS = 3;
    /** Side of the image of every color, in texels. */
    private static final int WIDE_SIDE = 16;
    /** Colors of the palette of the image of every color: the most a palette holds. */
    private static final int WIDE_COLORS = 255;
    /** Lines of the palette of the image of every color: the frame lines beyond take the last one. */
    private static final int WIDE_LINES = 2;
    /** Position of the image of every color. */
    private static final int[] WIDE_AT =
    {
        44, 4
    };
    /**
     * Entries of the image: position x and y, scale x and y, source x, y, width and height, tint, alpha in
     * hundredths.
     */
    private static final int[][] ENTRIES =
    {
        {
            2, 2, 1, 1, 0, 0, SIDE, SIDE, CommandBuffer.NO_TINT, 100
        },
        {
            22, 2, -1, 1, 0, 0, SIDE, SIDE, CommandBuffer.NO_TINT, 100
        },
        {
            2, 14, 2, 2, 2, 1, 4, 4, CommandBuffer.NO_TINT, 100
        },
        {
            26, 2, 1, 1, 0, 0, SIDE, SIDE, 0xC0FF8040, 75
        },
        {
            14, 30, 1, -1, 0, 0, SIDE, SIDE, CommandBuffer.NO_TINT, 100
        }
    };

    /**
     * Creates the pixels of the image: each texel of its own color, one in five translucent.
     *
     * @return The pixels.
     */
    static int[] image()
    {
        final int[] argb = new int[SIDE * SIDE];
        for (int i = 0; i < argb.length; i++)
        {
            argb[i] = (i % 5 == 2 ? 0x80000000 : 0xFF000000) | (i * 3 + 20) << 16 | (200 - i * 2) << 8 | 96;
        }
        return argb;
    }

    /**
     * Creates the slots of the index map of the image: {@code 0} to {@link #COLORS} in turn, shifted on each row.
     *
     * @return The slots.
     */
    static byte[] slots()
    {
        final byte[] slots = new byte[MAP[2] * MAP[3]];
        for (int i = 0; i < slots.length; i++)
        {
            slots[i] = (byte) ((i + i / MAP[2]) % (COLORS + 1));
        }
        return slots;
    }

    /**
     * Creates the colors of the palette of the image: every line of its own colors.
     *
     * @return The colors.
     */
    static int[] colors()
    {
        final int[] rgb = new int[HEIGHT * COLORS];
        for (int i = 0; i < rgb.length; i++)
        {
            final int line = i / COLORS;
            rgb[i] = (i % COLORS * 100 + 40) << 16 | (line * 3 + 30) << 8 | (255 - line * 2);
        }
        return rgb;
    }

    /**
     * Returns a color of the palette of the image of every color: the colors of two neighbouring slots differ by 97
     * in red and by 59 in green, so that a slot read in the column of another one cannot pass for it.
     *
     * @param line The line.
     * @param slot The slot, {@code 1} to {@link #WIDE_COLORS}.
     * @return The color.
     */
    static int wideColor(int line, int slot)
    {
        return ((slot * 97) & 0xFF) << 16 | ((slot * 59 + 13) & 0xFF) << 8 | (line * 100 + 50);
    }

    /**
     * Fills the frame: the background, the entries of the image with its raster, then the image of every color.
     *
     * @param textures The texture store.
     * @param commands The commands.
     */
    static void fill(TextureStore textures, CommandBuffer commands)
    {
        final int background = textures.create(1, 1, new int[]
        {
            BACKGROUND
        });
        commands.add(background, 0, 0, 1, 1).scale((float) WIDTH, (float) HEIGHT);
        final int image = textures.create(SIDE, SIDE, image());
        final int indexMap = textures.createIndexMap(MAP[0], MAP[1], MAP[2], MAP[3], COLORS, slots());
        final int linePalette = textures.createLinePalette(COLORS, HEIGHT, colors());
        for (final int[] entry : ENTRIES)
        {
            commands.add(image, entry[4], entry[5], entry[6], entry[7])
                    .position((float) entry[0], (float) entry[1])
                    .scale((float) entry[2], (float) entry[3])
                    .tint(entry[8])
                    .alpha(entry[9] / 100.0F)
                    .layer(1)
                    .raster(indexMap, linePalette);
        }
        final int[] grey = new int[WIDE_SIDE * WIDE_SIDE];
        final byte[] wideSlots = new byte[grey.length];
        for (int i = 0; i < grey.length; i++)
        {
            grey[i] = 0xFF808080;
            wideSlots[i] = (byte) i;
        }
        final int[] wideColors = new int[WIDE_LINES * WIDE_COLORS];
        for (int i = 0; i < wideColors.length; i++)
        {
            wideColors[i] = wideColor(i / WIDE_COLORS, i % WIDE_COLORS + 1);
        }
        commands.add(textures.create(WIDE_SIDE, WIDE_SIDE, grey), 0, 0, WIDE_SIDE, WIDE_SIDE)
                .position((float) WIDE_AT[0], (float) WIDE_AT[1])
                .layer(1)
                .raster(textures.createIndexMap(0, 0, WIDE_SIDE, WIDE_SIDE, WIDE_COLORS, wideSlots),
                        textures.createLinePalette(WIDE_COLORS, WIDE_LINES, wideColors));
    }

    /**
     * Returns the texel of the image an entry shows at a frame pixel, by the pixel-center rule.
     *
     * @param entry The entry.
     * @param x The horizontal pixel of the frame.
     * @param y The vertical pixel of the frame.
     * @return The index of the texel in the image, {@code -1} if the entry does not cover the pixel.
     */
    static int texel(int[] entry, int x, int y)
    {
        final double localX = (x + 0.5 - entry[0]) / entry[2];
        final double localY = (y + 0.5 - entry[1]) / entry[3];
        final boolean covered = localX >= 0.0 && localX < entry[6] && localY >= 0.0 && localY < entry[7];
        if (covered)
        {
            return (entry[5] + (int) localY) * SIDE + entry[4] + (int) localX;
        }
        return -1;
    }

    /**
     * Returns the color of a texel of the image on a frame line after its raster: the color of its slot on that line,
     * its own color for the slot {@code 0} and outside the index map.
     *
     * @param texel The index of the texel in the image.
     * @param line The frame line.
     * @return The color, {@code 0xRRGGBB}.
     */
    static int rastered(int texel, int line)
    {
        final int column = texel % SIDE - MAP[0];
        final int row = texel / SIDE - MAP[1];
        int slot = 0;
        if (column >= 0 && column < MAP[2] && row >= 0 && row < MAP[3])
        {
            slot = slots()[row * MAP[2] + column];
        }
        if (slot == 0)
        {
            return image()[texel] & 0xFFFFFF;
        }
        return colors()[line * COLORS + slot - 1];
    }

    /**
     * Blends a color over the background by the formula of the normal blend mode (ADR-0196), rounded half up.
     *
     * @param rgb The color of the texel, after its raster.
     * @param texelAlpha The alpha of the texel, in {@code [0, 255]}.
     * @param tint The tint of the entry.
     * @param alpha The alpha of the entry.
     * @return The color, opaque.
     */
    static int blended(int rgb, int texelAlpha, int tint, double alpha)
    {
        final double opacity = texelAlpha / 255.0 * ((tint >>> 24) / 255.0) * alpha;
        int result = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8)
        {
            final double source = (rgb >> shift & 0xFF) * (tint >> shift & 0xFF) / 255.0;
            final double target = BACKGROUND >> shift & 0xFF;
            result |= (int) (source * opacity + target * (1.0 - opacity) + 0.5) << shift;
        }
        return result;
    }

    /**
     * Tells whether a frame pixel must show its color exactly: the background, an opaque texel of an entry without
     * tint at full opacity, or the image of every color; the others are compared within the tolerance (ADR-0196).
     *
     * @param x The horizontal pixel of the frame.
     * @param y The vertical pixel of the frame.
     * @return {@code true} for an exact color.
     */
    static boolean isExact(int x, int y)
    {
        boolean exact = true;
        for (final int[] entry : ENTRIES)
        {
            final int texel = texel(entry, x, y);
            if (texel >= 0)
            {
                exact = image()[texel] >>> 24 == 0xFF && entry[8] == CommandBuffer.NO_TINT && entry[9] == 100;
            }
        }
        return exact;
    }

    /**
     * Returns the expected color of a frame pixel.
     *
     * @param x The horizontal pixel of the frame.
     * @param y The vertical pixel of the frame.
     * @return The color, opaque.
     */
    static int expected(int x, int y)
    {
        int color = BACKGROUND;
        for (final int[] entry : ENTRIES)
        {
            final int texel = texel(entry, x, y);
            if (texel >= 0)
            {
                color = blended(rastered(texel, y), image()[texel] >>> 24, entry[8], entry[9] / 100.0);
            }
        }
        final int wideX = x - WIDE_AT[0];
        final int wideY = y - WIDE_AT[1];
        if (wideX >= 0 && wideX < WIDE_SIDE && wideY >= 0 && wideY < WIDE_SIDE)
        {
            final int slot = wideY * WIDE_SIDE + wideX;
            color = 0xFF000000 | (slot == 0 ? 0x808080 : wideColor(Math.min(y, WIDE_LINES - 1), slot));
        }
        return color;
    }

    /**
     * Compares a frame with the expected colors.
     *
     * @param frame The colors of the frame pixels, by row.
     * @return The first mismatches, empty if every pixel is the expected one: exactly where {@link #isExact(int, int)}
     *         tells so, within the tolerance elsewhere.
     */
    static List<String> compare(int[] frame)
    {
        final List<String> mismatches = new ArrayList<>();
        for (int i = 0; i < frame.length && mismatches.size() < 10; i++)
        {
            final int wanted = expected(i % WIDTH, i / WIDTH);
            int largest = 0;
            for (int shift = 0; shift < 24; shift += 8)
            {
                largest = Math.max(largest, Math.abs((wanted >> shift & 0xFF) - (frame[i] >> shift & 0xFF)));
            }
            if (largest > (isExact(i % WIDTH, i / WIDTH) ? 0 : TOLERANCE))
            {
                mismatches.add(i % WIDTH + "," + i / WIDTH + ": " + Integer.toHexString(frame[i]) + " not "
                               + Integer.toHexString(wanted));
            }
        }
        return mismatches;
    }

    /**
     * Creates the test.
     */
    public AndroidRasterParityTest()
    {
        super();
    }

    /**
     * Each pixel of the frame shows the color of the formulas: the slot of its texel on its line, the texel itself
     * for the slot 0 and outside the index map, exactly for an opaque texel of an entry without tint at full opacity,
     * and within the tolerance when blended by the alpha of the texel, the tint or the alpha of its entry; every
     * column of a palette of 255 colors is read, exactly (REQ-RASTER-001).
     */
    @Test
    public void testRasterParity()
    {
        final DisplayRequest request = new DisplayRequest(ScreenMode.FULL_WINDOW,
                                                          null,
                                                          null,
                                                          ScalingPolicy.FIT,
                                                          List.of());
        final SurfaceGame game = new SurfaceGame(WIDTH, HEIGHT, request, AndroidRasterParityTest::fill);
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
