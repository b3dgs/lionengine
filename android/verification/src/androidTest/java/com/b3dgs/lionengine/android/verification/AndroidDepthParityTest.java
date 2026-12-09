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
import com.b3dgs.lionengine.render.Viewport;

/**
 * Pixels of the entries a depth layer writes, on the OpenGL ES 2.0 context of a device (REQ-DEPTH-005, ADR-0250,
 * ADR-0253): sprites scaled up and down, mirrored and flipped, at fractional positions, cut by the edges of the frame
 * and by a viewport, with a tint and an alpha, from whole and trimmed frames. Each pixel shows the texel that holds
 * the inverse image of its center, blended by the formula of the normal blend mode, as computed here; the frame, its
 * entries and the computation are those of {@code DepthRendererParityTest} of the examples, which compares the same
 * frame on {@code render-awt} and on desktop OpenGL with these colors.
 *
 * <p>
 * A pixel center closer than {@link #TIE} to a boundary between two texels or to an edge of an entry may show either
 * side, by the sub-pixel grid of the rasterizer: such a pixel is not compared. The surface is read back on the GL
 * thread right after a present, and each logical pixel is read at its center.
 * </p>
 */
@RunWith(AndroidJUnit4.class)
public final class AndroidDepthParityTest
{
    /** Logical frame width of the entries. */
    static final int WIDTH = 160;
    /** Logical frame height of the entries. */
    static final int HEIGHT = 96;
    /** Color of the frame under the entries. */
    static final int BACKGROUND = 0xFF203040;
    /** Side of the image of the entries, in texels. */
    static final int ATLAS = 16;
    /** Index of the horizontal position in an entry. */
    static final int X = 0;
    /** Index of the vertical position in an entry. */
    static final int Y = 1;
    /** Index of the horizontal scale in an entry. */
    static final int SCALE_X = 2;
    /** Index of the vertical scale in an entry. */
    static final int SCALE_Y = 3;
    /** Index of the frame in an entry. */
    static final int FRAME = 4;
    /** Index of the alpha in an entry. */
    static final int ALPHA = 5;
    /** Index of the viewport flag in an entry. */
    static final int VIEW = 6;
    /** Index of the horizontal pivot in a frame, after its source rectangle. */
    static final int PIVOT_X = 4;
    /** Index of the vertical pivot in a frame. */
    static final int PIVOT_Y = 5;
    /** Viewport of the entries that have one: x, y, width, height. */
    static final int[] VIEWPORT =
    {
        52, 68, 20, 14
    };
    /**
     * Frames of the image: source x, y, width and height, pivot x and y. The whole sprite from its corner; the whole
     * sprite from the middle of its foot, as a depth layer anchors it; a trimmed part of it, whose pivot lies outside
     * the part, as a depth layer writes a trimmed frame.
     */
    static final float[][] FRAMES =
    {
        {
            2.0F, 3.0F, 12.0F, 10.0F, 0.0F, 0.0F
        },
        {
            2.0F, 3.0F, 12.0F, 10.0F, 6.0F, 10.0F
        },
        {
            5.0F, 4.0F, 6.0F, 7.0F, 1.5F, 8.0F
        }
    };
    /**
     * Entries: position x and y, scale x and y, frame, alpha, 1 inside the viewport. In order: twice and three times
     * the size, the second at a fractional position; 20 / 8 on a whole position (ties); enlarged and reduced by
     * non-integer factors; mirrored and cut by the top edge; flipped; mirrored and flipped, reduced; with a tint and
     * an alpha; with a translucent tint; with an alpha; a trimmed frame; cut by the left and the bottom edges; mirrored
     * with a tint, cut by the right and the bottom edges; two far sprites anchored by their foot; cut by a viewport;
     * translucent over two other entries; at its own size at a fractional position; mirrored at its own size.
     */
    static final float[][] ENTRIES =
    {
        {
            4.0F, 4.0F, 2.0F, 2.0F, 0.0F, 1.0F, 0.0F
        },
        {
            31.3F, 3.7F, 3.0F, 3.0F, 0.0F, 1.0F, 0.0F
        },
        {
            70.0F, 4.0F, 2.5F, 2.5F, 0.0F, 1.0F, 0.0F
        },
        {
            103.63F, 5.21F, 1.37F, 1.37F, 0.0F, 1.0F, 0.0F
        },
        {
            124.4F, 4.6F, 0.61F, 0.73F, 0.0F, 1.0F, 0.0F
        },
        {
            155.2F, -5.3F, -1.7F, 1.7F, 0.0F, 1.0F, 0.0F
        },
        {
            6.6F, 62.2F, 2.2F, -1.3F, 0.0F, 1.0F, 0.0F
        },
        {
            52.3F, 60.9F, -0.8F, -0.8F, 0.0F, 1.0F, 0.0F
        },
        {
            56.4F, 40.2F, 2.3F, 1.9F, 0.0F, 0.75F, 0.0F
        },
        {
            86.7F, 41.3F, 1.6F, 1.6F, 0.0F, 1.0F, 0.0F
        },
        {
            108.2F, 40.8F, 1.25F, 1.25F, 0.0F, 0.5F, 0.0F
        },
        {
            136.2F, 65.3F, 3.3F, 3.3F, 2.0F, 1.0F, 0.0F
        },
        {
            -7.4F, 70.3F, 4.6F, 4.6F, 0.0F, 1.0F, 0.0F
        },
        {
            171.7F, 68.4F, -5.2F, 3.9F, 0.0F, 1.0F, 0.0F
        },
        {
            70.6F, 90.2F, 0.35F, 0.35F, 1.0F, 1.0F, 0.0F
        },
        {
            88.0F, 92.0F, 1.6666666F, 1.6666666F, 1.0F, 1.0F, 0.0F
        },
        {
            -3.2F, -2.6F, 2.1F, 2.1F, 0.0F, 1.0F, 1.0F
        },
        {
            20.7F, 20.3F, 1.45F, 1.45F, 0.0F, 0.6F, 0.0F
        },
        {
            140.7F, 14.2F, 1.0F, 1.0F, 0.0F, 1.0F, 0.0F
        },
        {
            133.3F, 26.6F, -1.0F, 1.0F, 0.0F, 1.0F, 0.0F
        }
    };
    /** Tint of each entry. */
    static final int[] TINTS =
    {
        CommandBuffer.NO_TINT, CommandBuffer.NO_TINT, CommandBuffer.NO_TINT, CommandBuffer.NO_TINT,
        CommandBuffer.NO_TINT, CommandBuffer.NO_TINT, CommandBuffer.NO_TINT, CommandBuffer.NO_TINT, 0xFFFF8040,
        0xC080FF80, CommandBuffer.NO_TINT, CommandBuffer.NO_TINT, CommandBuffer.NO_TINT, 0xFF60A0FF,
        CommandBuffer.NO_TINT, CommandBuffer.NO_TINT, CommandBuffer.NO_TINT, CommandBuffer.NO_TINT,
        CommandBuffer.NO_TINT, CommandBuffer.NO_TINT
    };
    /**
     * Distance of a pixel center to a texel boundary or to an edge of an entry under which the GPU may show either
     * side, in pixels: the coarsest sub-pixel grid OpenGL ES 2.0 allows a rasterizer ({@code GL_SUBPIXEL_BITS} at
     * least 4), which snaps the vertices of the entries.
     */
    static final double TIE = 1.0 / 16.0;
    /** Frames presented before a capture. */
    private static final int SETTLE = 4;
    /** Tolerance of a color channel read from the surface. */
    private static final int TOLERANCE = 2;
    /**
     * Pixels of an entry that are not a tie: the count of this test and of {@code DepthRendererParityTest}, which
     * fails on either side when the entries or the computation of one of the two copies change without the other.
     */
    private static final int COMPARED = 6901;

    /**
     * Creates the pixels of the image of the entries: every texel differs from its neighbours by 15 units of red or of
     * green and by 180 of blue, so that a texel shown for another one cannot pass for it; some are translucent, some
     * transparent.
     *
     * @return The pixels, {@code 0xAARRGGBB}.
     */
    static int[] atlas()
    {
        final int[] argb = new int[ATLAS * ATLAS];
        for (int i = 0; i < argb.length; i++)
        {
            final int x = i % ATLAS;
            final int y = i / ATLAS;
            final int alpha;
            if ((x + 2 * y) % 11 == 0)
            {
                alpha = 0;
            }
            else if ((x * 3 + y * 5) % 7 == 0)
            {
                alpha = 0x80;
            }
            else
            {
                alpha = 0xFF;
            }
            argb[i] = alpha << 24 | 15 + x * 15 << 16 | 10 + y * 15 << 8 | ((x + y) % 2 == 0 ? 40 : 220);
        }
        return argb;
    }

    /**
     * Fills the frame of the entries: the background, then each entry of {@link #ENTRIES}.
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
        final int atlas = textures.create(ATLAS, ATLAS, atlas());
        for (int k = 0; k < ENTRIES.length; k++)
        {
            final float[] entry = ENTRIES[k];
            final float[] frame = FRAMES[(int) entry[FRAME]];
            if (entry[VIEW] > 0.0F)
            {
                commands.setViewport(new Viewport(VIEWPORT[0], VIEWPORT[1], VIEWPORT[2], VIEWPORT[3]));
            }
            else
            {
                commands.resetViewport();
            }
            commands.add(atlas, (int) frame[0], (int) frame[1], (int) frame[2], (int) frame[3])
                    .position(entry[X], entry[Y])
                    .scale(entry[SCALE_X], entry[SCALE_Y])
                    .pivot(frame[PIVOT_X], frame[PIVOT_Y])
                    .tint(TINTS[k])
                    .alpha(entry[ALPHA]);
        }
        commands.resetViewport();
    }

    /**
     * Blends a texel over a color by the formula of the normal blend mode (ADR-0196), rounded half up.
     *
     * @param target The color under the texel, opaque.
     * @param texel The texel, {@code 0xAARRGGBB}.
     * @param tint The tint of the entry.
     * @param alpha The alpha of the entry.
     * @return The color, opaque.
     */
    static int blended(int target, int texel, int tint, double alpha)
    {
        final double opacity = (texel >>> 24) / 255.0 * ((tint >>> 24) / 255.0) * alpha;
        int result = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8)
        {
            final double source = (texel >> shift & 0xFF) * (tint >> shift & 0xFF) / 255.0;
            result |= (int) (source * opacity + (target >> shift & 0xFF) * (1.0 - opacity) + 0.5) << shift;
        }
        return result;
    }

    /**
     * Tells whether an entry may draw a pixel: every pixel for an entry without viewport, those of
     * {@link #VIEWPORT} for the others.
     *
     * @param entry The entry.
     * @param x The horizontal pixel of the frame.
     * @param y The vertical pixel of the frame.
     * @return {@code true} if the pixel is not cut away.
     */
    static boolean isShown(float[] entry, int x, int y)
    {
        final boolean inside = x >= VIEWPORT[0] && x < VIEWPORT[0] + VIEWPORT[2];
        return entry[VIEW] <= 0.0F || inside && y >= VIEWPORT[1] && y < VIEWPORT[1] + VIEWPORT[3];
    }

    /**
     * Returns the place of a pixel center along an axis of the frame of an entry, by the pixel-center rule.
     *
     * @param pixel The pixel of the frame on this axis.
     * @param origin The origin of the viewport of the entry on this axis.
     * @param position The position of the entry.
     * @param scale The scale of the entry.
     * @param pivot The pivot of the frame.
     * @return The place, in texels from the start of the frame.
     */
    static double locate(int pixel, int origin, float position, float scale, float pivot)
    {
        return (pixel + 0.5 - origin - position) / scale + pivot;
    }

    /**
     * Returns the expected color of a pixel of the frame of the entries: each entry in turn blends the texel that
     * holds the inverse image of the pixel center over the color so far.
     *
     * @param x The horizontal pixel of the frame.
     * @param y The vertical pixel of the frame.
     * @param tie The distance to a texel boundary or to an edge of an entry under which a center is a tie, in pixels.
     * @return The color, opaque, or {@code 0} if the pixel is a tie of an entry: a renderer may show either side.
     */
    static int expected(int x, int y, double tie)
    {
        final int[] atlas = atlas();
        int color = BACKGROUND;
        boolean certain = true;
        for (int k = 0; k < ENTRIES.length; k++)
        {
            final float[] entry = ENTRIES[k];
            final float[] frame = FRAMES[(int) entry[FRAME]];
            final boolean clipped = entry[VIEW] > 0.0F;
            final double u = locate(x, clipped ? VIEWPORT[0] : 0, entry[X], entry[SCALE_X], frame[PIVOT_X]);
            final double v = locate(y, clipped ? VIEWPORT[1] : 0, entry[Y], entry[SCALE_Y], frame[PIVOT_Y]);
            final double reachU = tie / Math.abs(entry[SCALE_X]);
            final double reachV = tie / Math.abs(entry[SCALE_Y]);
            final boolean nearU = u > -reachU && u < frame[2] + reachU;
            final boolean nearV = v > -reachV && v < frame[3] + reachV;
            if (isShown(entry, x, y) && nearU && nearV)
            {
                if (Math.abs(u - Math.rint(u)) < reachU || Math.abs(v - Math.rint(v)) < reachV)
                {
                    certain = false;
                }
                else
                {
                    final int texel = atlas[((int) frame[1] + (int) v) * ATLAS + (int) frame[0] + (int) u];
                    color = blended(color, texel, TINTS[k], entry[ALPHA]);
                }
            }
        }
        return certain ? color : 0;
    }

    /**
     * Compares a frame with the expected colors.
     *
     * @param frame The colors of the frame pixels, by row.
     * @param compared Receives, at index 0, the number of pixels of an entry compared.
     * @return The first mismatches, empty if every pixel that is not a tie has its expected color within the tolerance.
     */
    static List<String> compare(int[] frame, int[] compared)
    {
        final List<String> mismatches = new ArrayList<>();
        for (int i = 0; i < frame.length; i++)
        {
            final int wanted = expected(i % WIDTH, i / WIDTH, TIE);
            int largest = 0;
            for (int shift = 0; shift < 24; shift += 8)
            {
                largest = Math.max(largest, Math.abs((wanted >> shift & 0xFF) - (frame[i] >> shift & 0xFF)));
            }
            if (wanted != 0 && wanted != BACKGROUND)
            {
                compared[0]++;
            }
            if (wanted != 0 && largest > TOLERANCE && mismatches.size() < 10)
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
    public AndroidDepthParityTest()
    {
        super();
    }

    /**
     * Each pixel of the frame that is not a tie shows the color of the rule within the tolerance, and the pixels of
     * the entries compared are those the desktop test counts for a device (REQ-DEPTH-005).
     */
    @Test
    public void testDepthParity()
    {
        final DisplayRequest request = new DisplayRequest(ScreenMode.FULL_WINDOW,
                                                          null,
                                                          null,
                                                          ScalingPolicy.FIT,
                                                          List.of());
        final SurfaceGame game = new SurfaceGame(WIDTH, HEIGHT, request, AndroidDepthParityTest::fill);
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
            final int[] compared = new int[1];
            assertEquals(List.of(), compare(frame, compared));
            assertEquals("Pixels compared", COMPARED, compared[0]);
        }
    }
}
