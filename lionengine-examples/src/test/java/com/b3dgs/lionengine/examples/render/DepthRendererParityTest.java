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
package com.b3dgs.lionengine.examples.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.examples.depth.DepthArt;
import com.b3dgs.lionengine.examples.depth.DepthCorridorExample;
import com.b3dgs.lionengine.examples.depth.DepthFlightExample;
import com.b3dgs.lionengine.examples.depth.DepthFont;
import com.b3dgs.lionengine.examples.depth.DepthKeys;
import com.b3dgs.lionengine.examples.depth.DepthPlay;
import com.b3dgs.lionengine.examples.depth.DepthSceneWalk;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.WindowSize;
import com.b3dgs.lionengine.platform.awt.AwtPlatform;
import com.b3dgs.lionengine.platform.lwjgl.LwjglPlatform;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * The two desktop renderers draw the same pixels for the entries a depth layer writes: sprites scaled up and down,
 * mirrored and flipped, at fractional positions, cut by the edges of the frame and by a viewport, with a tint and an
 * alpha, from whole and trimmed frames (platform test, REQ-DEPTH-005, ADR-0250, ADR-0253). The same commands are
 * presented by {@code render-awt} in an AWT window and by {@code render-opengl} on the OpenGL context of the LWJGL
 * platform, and their logical frames, read through {@link RenderBackend#capture(FrameSource, int[])} right after the
 * present, are compared pixel by pixel within {@value #TOLERANCE} units per channel.
 *
 * <p>
 * Rule of both renderers: a pixel shows the texel that holds the inverse image of its center. A center that lies on a
 * boundary between two texels, or on an edge of an entry, belongs to both sides: each renderer may take either one,
 * and the two do differ there, by the rounding of their arithmetic (the AWT renderer computes in {@code double}, the
 * OpenGL one in 32-bit floats on vertices its rasterizer snaps to a sub-pixel grid). Such a pixel, a <em>tie</em>, is
 * found from the commands themselves ({@link #distances(CommandBuffer, int, int, boolean)}): its center is closer
 * than {@value #TIE_DIVISOR}th of a pixel, the sub-pixel grid of a desktop rasterizer, to a boundary or an edge of an
 * entry that reaches it, or than {@value #TIE_DIVISOR}th of a texel on an axis where the entry is enlarged, the
 * fraction of a texel a GPU keeps when it chooses the nearest one. A tie is not compared; every other pixel is, and
 * the report of each test counts the ties, those closer than a ten-thousandth of a pixel (ties but for the rounding of
 * a 32-bit float), those the two renderers show differently and how far from its boundary the farthest of these is.
 * When the batch was written (Mesa llvmpipe), the renderers differed on ties closer than a ten-thousandth of a pixel
 * only: the wider limit is for a GPU.
 * </p>
 *
 * <p>
 * Three frames are compared. {@link #testEntries()}: one image drawn by twenty entries, each of its own case, one of
 * them at the scale 20 / 8 on a whole position, where every fifth column and row is a tie; the frame is also compared
 * with the colors computed by the rule ({@link #expected(int, int, double)}): {@code render-awt} on every pixel that
 * is not an exact tie, {@code render-opengl} outside the ties of a rasterizer of 4 sub-pixel bits, as the device test
 * {@code AndroidDepthParityTest} compares the same entries on OpenGL ES 2.0 with the same computation; both tests
 * count the same {@value #COMPARED} pixels compared that way, so that a change of one copy fails without the other.
 * {@link #testExamples()}: the scenes of the depth examples at five moments: the walk after two seconds to the right,
 * the corridor at 1.5 s, at 6 s (the camera stands at 48 m exactly, so the scales are 20 / 8, 20 / 12, 20 / 16 on
 * whole and half positions) and at 11.5 s, the flight after ten seconds.
 * {@link #testSprites()}: the corridor of 200 sprites of the budget of the feature, in a frame of 640 by 360, whose
 * time on each renderer is written to the report (no budget: under {@code xvfb-run}, OpenGL is Mesa llvmpipe, which
 * draws on the processor). {@link #testTies()} needs no window: it counts the ties of each frame of the walk of the
 * corridor, to tell how often a depth layer produces them.
 * </p>
 *
 * <p>
 * A rotated entry is not drawn here: the rotations are the subject of {@code DesktopRendererParityTest}. The reports
 * are written to {@value #REPORTS} of the module and logged.
 * </p>
 */
@Tag("platform")
@Tag("lwjgl")
@DisabledOnOs(value = OS.MAC,
              disabledReason = "AWT and GLFW cannot share a JVM on macOS: "
                               + "AWT deadlocks under -XstartOnFirstThread, GLFW hangs once AWT started (ADR-0167)")
final class DepthRendererParityTest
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
     * Distance of a pixel center to a texel boundary or to an edge of an entry under which a device may show either
     * side, in pixels: the coarsest sub-pixel grid OpenGL ES 2.0 allows a rasterizer ({@code GL_SUBPIXEL_BITS} at
     * least 4), the one of {@code AndroidDepthParityTest}.
     */
    static final double DEVICE_TIE = 1.0 / 16.0;
    /**
     * Pixels of an entry of the frame of the entries that are not a tie of a device: the count of this test and of
     * {@code AndroidDepthParityTest}, which fails on either side when the entries or the computation of one of the
     * two copies change without the other.
     */
    static final int COMPARED = 6901;
    /** Folder of the reports, relative to the module directory. */
    static final String REPORTS = "target/benchmark-reports";
    /**
     * Divisor of the distance of a tie on the desktop: the 8 sub-pixel bits a rasterizer snaps its vertices to, and
     * the 8 bits of the fraction of a texel a GPU keeps when it chooses the nearest texel.
     */
    private static final int TIE_DIVISOR = 256;
    /**
     * Distance of a pixel center to a texel boundary or to an edge of an entry under which it is a tie: in pixels,
     * and in texels on an axis where the entry is enlarged, whichever is reached first.
     */
    private static final double TIE = 1.0 / TIE_DIVISOR;
    /** Distance under which a center is on a boundary but for the rounding of a 32-bit float, in pixels. */
    private static final double EXACT = 1.0e-4;
    /** Largest difference allowed per channel. */
    private static final int TOLERANCE = 2;
    /** Largest number of frames of a run. */
    private static final int MAX_FRAMES = 1200;
    /** Logical frame width of the examples. */
    private static final int EXAMPLE_WIDTH = DepthCorridorExample.WIDTH;
    /** Logical frame height of the examples. */
    private static final int EXAMPLE_HEIGHT = DepthCorridorExample.HEIGHT;
    /** Duration of a step of the examples, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps of the walk to the right before its frame. */
    private static final int WALK_STEPS = 120;
    /** Steps of the corridor before each of its frames, from the previous one: 1.5 s, 6 s and 11.5 s. */
    private static final int[] CORRIDOR_STEPS =
    {
        90, 270, 330
    };
    /** Steps of the flight before its frame. */
    private static final int FLIGHT_STEPS = 600;
    /** Steps of the walk of the corridor: its two legs of 6 seconds. */
    private static final int CORRIDOR_WALK = 720;
    /** Names of the frames of the examples. */
    private static final List<String> EXAMPLES = List.of("walk after 2 s",
                                                         "corridor at 1.5 s",
                                                         "corridor at 6 s",
                                                         "corridor at 11.5 s",
                                                         "flight after 10 s");
    /** Capacity of the commands of a frame. */
    private static final int COMMANDS = 512;
    /** Logical frame width of the sprites. */
    private static final int SPRITES_WIDTH = 640;
    /** Logical frame height of the sprites. */
    private static final int SPRITES_HEIGHT = 360;
    /** Sprite width in pixels. */
    private static final int SPRITE_WIDTH = 48;
    /** Sprite height in pixels. */
    private static final int SPRITE_HEIGHT = 96;
    /** Sprites of the corridor of the budget. */
    private static final int SPRITES = 200;
    /** Depth at which a sprite has its authored size, in meters. */
    private static final double REFERENCE_DEPTH = 20.0;
    /** Pixels of a meter at the reference depth. */
    private static final double PIXELS_PER_METER = 16.0;
    /** Depth of the nearest sprite, in meters. */
    private static final double NEAREST = 6.0;
    /** Depth between two sprites, in meters. */
    private static final double SPACING = 0.5;
    /** Distance of the sprites to the axis of the corridor, in meters. */
    private static final double SIDE = 3.0;
    /** Height of the camera over the floor, in meters. */
    private static final double CAMERA_HEIGHT = 1.5;
    /** Frames drawn before the measure of the sprites. */
    private static final int WARM_UP = 200;
    /** Frames measured. */
    private static final int MEASURED = 200;
    /** Nanoseconds per millisecond. */
    private static final double MILLISECOND = 1_000_000.0;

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
     * Returns the request of a window of the size of the logical frame.
     *
     * @param width The logical frame width.
     * @param height The logical frame height.
     * @return The request.
     */
    private static DisplayRequest request(int width, int height)
    {
        return new DisplayRequest(ScreenMode.WINDOWED,
                                  null,
                                  new WindowSize(width, height),
                                  ScalingPolicy.INTEGER,
                                  List.of());
    }

    /**
     * Returns, for each pixel of a frame, the distance of its center to the nearest texel boundary or edge of the
     * entries that reach it, by the commands: an entry reaches a center that lies inside it or closer to it than a
     * tie ({@link #TIE}: pixels, or texels on an axis where the entry is enlarged), on both axes.
     *
     * @param commands The commands, without rotated entry.
     * @param width The logical frame width.
     * @param height The logical frame height.
     * @param grid {@code true} for distances in the unit of a tie: in texels on an axis where an entry is enlarged
     *            and in pixels elsewhere; {@code false} for distances in pixels.
     * @return The distances, by row, {@link Double#MAX_VALUE} for a pixel no entry reaches.
     */
    private static double[] distances(CommandBuffer commands, int width, int height, boolean grid)
    {
        final double[] nearest = new double[width * height];
        Arrays.fill(nearest, Double.MAX_VALUE);
        final RenderCommand command = new RenderCommand();
        final double[] columns = new double[width];
        final double[] rows = new double[height];
        for (int rank = 0; rank < commands.size(); rank++)
        {
            commands.read(rank, command);
            assertEquals(0.0F, command.getRotation(), "A rotated entry is not the subject of this test");
            final long across = axis(columns,
                                     command.getViewportX() + (double) command.getX(),
                                     command.getScaleX(),
                                     command.getPivotX(),
                                     command.getSourceWidth(),
                                     grid);
            final long down = axis(rows,
                                   command.getViewportY() + (double) command.getY(),
                                   command.getScaleY(),
                                   command.getPivotY(),
                                   command.getSourceHeight(),
                                   grid);
            for (int j = (int) (down >> Integer.SIZE); j < (int) down; j++)
            {
                for (int i = (int) (across >> Integer.SIZE); i < (int) across; i++)
                {
                    nearest[j * width + i] = Math.min(nearest[j * width + i], Math.min(rows[j], columns[i]));
                }
            }
        }
        return nearest;
    }

    /**
     * Computes, for the pixels of a line of the frame an entry reaches, the distance of their center to the nearest
     * texel boundary of the entry on this axis, its two edges included.
     *
     * @param line The distances, written for the pixels reached.
     * @param origin The position of the pivot on this axis, in pixels of the frame.
     * @param scale The scale of the entry on this axis.
     * @param pivot The pivot of the entry on this axis, in texels from the start of its source rectangle.
     * @param size The size of the source rectangle on this axis, in texels.
     * @param grid {@code true} for distances in the unit of a tie, {@code false} for distances in pixels.
     * @return The first pixel reached in the high half, the pixel after the last one in the low half.
     */
    private static long axis(double[] line, double origin, double scale, double pivot, int size, boolean grid)
    {
        final double pixels = Math.abs(scale);
        final double unit = Math.min(pixels, 1.0);
        final double measure = grid ? unit : pixels;
        final double first = origin - pivot * scale;
        final double last = origin + (size - pivot) * scale;
        final double margin = TIE * pixels / unit;
        final int start = (int) Math.clamp(Math.floor(Math.min(first, last) - margin), 0.0, line.length);
        final int end = (int) Math.clamp(Math.ceil(Math.max(first, last) + margin) + 1.0, 0.0, line.length);
        int from = end;
        int to = start;
        for (int i = start; i < end; i++)
        {
            final double place = (i + 0.5 - origin) / scale + pivot;
            if (place * unit > -TIE && (place - size) * unit < TIE)
            {
                line[i] = Math.abs(place - Math.rint(place)) * measure;
                from = Math.min(from, i);
                to = i + 1;
            }
        }
        return (long) from << Integer.SIZE | Math.max(from, to);
    }

    /**
     * Counts the distances under a limit.
     *
     * @param nearest The distances.
     * @param limit The limit.
     * @return The count.
     */
    private static int count(double[] nearest, double limit)
    {
        int count = 0;
        for (final double distance : nearest)
        {
            count += distance < limit ? 1 : 0;
        }
        return count;
    }

    /**
     * Returns the largest difference of a channel between two colors.
     *
     * @param first The first color.
     * @param second The second color.
     * @return The largest difference.
     */
    private static int difference(int first, int second)
    {
        int largest = 0;
        for (int shift = 0; shift < 24; shift += 8)
        {
            largest = Math.max(largest, Math.abs((first >> shift & 0xFF) - (second >> shift & 0xFF)));
        }
        return largest;
    }

    /**
     * Compares the frame of both renderers: every pixel that is not a tie within the tolerance; the frame not empty.
     *
     * @param name The name of the frame, for the messages and the report.
     * @param awt The frame of {@code render-awt}.
     * @param gl The frame of {@code render-opengl}.
     * @param commands The commands of the frame.
     * @param width The logical frame width.
     * @return The line of the report: the pixels, the ties, the exact ones, the ties shown differently and the
     *         largest distance of one of those to its boundary, in pixels.
     */
    private static String compare(String name, int[] awt, int[] gl, CommandBuffer commands, int width)
    {
        final double[] grid = distances(commands, width, awt.length / width, true);
        final double[] nearest = distances(commands, width, awt.length / width, false);
        assertEquals(nearest.length, gl.length, name);
        int colored = 0;
        int different = 0;
        int ties = 0;
        double farthest = 0.0;
        final List<String> mismatches = new ArrayList<>();
        for (int i = 0; i < awt.length; i++)
        {
            colored += awt[i] == awt[0] ? 0 : 1;
            if (difference(awt[i], gl[i]) > TOLERANCE)
            {
                if (grid[i] < TIE)
                {
                    ties++;
                    farthest = Math.max(farthest, nearest[i]);
                }
                else
                {
                    different++;
                    if (mismatches.size() < 10)
                    {
                        mismatches.add(i % width + "," + i / width + ": awt " + Integer.toHexString(awt[i]) + " gl "
                                       + Integer.toHexString(gl[i]) + " at " + nearest[i] + " of a boundary");
                    }
                }
            }
        }
        assertEquals(0, different, name + ": " + mismatches);
        assertTrue(colored > awt.length / 100, name + " almost of one color: " + colored);
        final int masked = count(grid, TIE);
        assertTrue(masked * 10 < awt.length, name + ": too many ties to compare the frame: " + masked);
        return String.format(Locale.ROOT,
                             "| %s | %d | %d | %d | %d | %.6f |%n",
                             name,
                             Integer.valueOf(awt.length),
                             Integer.valueOf(masked),
                             Integer.valueOf(count(nearest, EXACT)),
                             Integer.valueOf(ties),
                             Double.valueOf(farthest));
    }

    /**
     * Returns the head of the table of a report.
     *
     * @param title The title of the report.
     * @return The head.
     */
    private static StringBuilder head(String title)
    {
        return new StringBuilder(1024).append("## ")
                                      .append(title)
                                      .append(" (ADR-0253, REQ-DEPTH-005)\n\n")
                                      .append("Ties: pixel centers closer than 1/")
                                      .append(TIE_DIVISOR)
                                      .append(" px to a texel boundary or to an edge of an entry, or than 1/")
                                      .append(TIE_DIVISOR)
                                      .append(" texel on an axis where the entry is enlarged, not compared; ")
                                      .append("exact: closer than ")
                                      .append(EXACT)
                                      .append(" px; differing: ties the two renderers show differently; farthest: ")
                                      .append("the largest distance of a differing tie to its boundary, in px.\n\n")
                                      .append("| Frame | Pixels | Ties | Exact ties | Differing ties ")
                                      .append("| Farthest differing tie |\n")
                                      .append("|---|---|---|---|---|---|\n");
    }

    /**
     * Writes a report to its file and to the log.
     *
     * @param name The name of the file.
     * @param text The report.
     * @throws IOException If the report cannot be written.
     */
    private static void report(String name, CharSequence text) throws IOException
    {
        final Path path = Path.of(REPORTS, name);
        Files.createDirectories(path.getParent());
        Files.writeString(path, text, StandardCharsets.UTF_8);
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);
        log.log(LogLevel.INFO, text.toString());
    }

    /**
     * Runs a platform on the calling thread until each frame is captured, or {@value #MAX_FRAMES} frames, then
     * releases what the frames hold.
     *
     * @param platform The platform with the renderer attached.
     * @param backend The renderer.
     * @param pixels The pixels of the logical frame.
     * @param scenes The creation of the frames.
     * @param measured {@code true} to measure the time of the first frame once it is captured.
     * @return The state of the run, with its captures.
     */
    private static Session run(Platform platform, RenderBackend backend, int pixels, Scenes scenes, boolean measured)
    {
        final List<Runnable> closing = new ArrayList<>();
        final List<CommandBuffer> frames = scenes.create(backend.getTextureStore(), closing);
        final Session session = new Session(backend, frames, pixels, measured);
        final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, new Log(), step ->
        {
            // Nothing to update: the frames are fixed.
        }, (alpha, delta) -> session.onFrame());
        session.loop = loop;
        platform.start(loop, loop.getInbox());
        closing.forEach(Runnable::run);
        assertEquals(frames.size(), session.captures.size(), () -> "Captures after " + session.total + " frames");
        return session;
    }

    /**
     * Presents frames with {@code render-awt} on the platform of an AWT window and reads each one through its capture.
     *
     * @param width The logical frame width.
     * @param height The logical frame height.
     * @param scenes The creation of the frames.
     * @param measured {@code true} to measure the time of the first frame.
     * @return The state of the run, with its captures.
     */
    private static Session runAwt(int width, int height, Scenes scenes, boolean measured)
    {
        final AwtPlatform platform = new AwtPlatform(width, height, request(width, height), new Log().getSink());
        final AwtRenderBackend backend = new AwtRenderBackend(platform);
        platform.attach(backend);
        return run(platform, backend, width * height, scenes, measured);
    }

    /**
     * Presents frames with {@code render-opengl} on the LWJGL platform and reads each one through its capture.
     *
     * @param width The logical frame width.
     * @param height The logical frame height.
     * @param scenes The creation of the frames.
     * @param measured {@code true} to measure the time of the first frame.
     * @return The state of the run, with its captures.
     */
    private static Session runOpenGl(int width, int height, Scenes scenes, boolean measured)
    {
        final LwjglPlatform platform;
        try
        {
            platform = new LwjglPlatform(width, height, request(width, height), new Log().getSink());
        }
        catch (final IllegalStateException exception)
        {
            return Assumptions.abort("GLFW cannot start here: " + exception.getMessage());
        }
        final GlRenderBackend backend = new GlRenderBackend(platform, new Resources());
        platform.attach(backend);
        return run(platform, backend, width * height, scenes, measured);
    }

    /**
     * Creates the frame of the entries.
     *
     * @param textures The texture store of the renderer.
     * @param closing What to release after the run, unused.
     * @return The frame.
     */
    private static List<CommandBuffer> entries(TextureStore textures, List<Runnable> closing)
    {
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, COMMANDS);
        fill(textures, commands);
        return List.of(commands);
    }

    /**
     * Steps a scene and writes its frame, at the end of its last step.
     *
     * @param play The scene.
     * @param input The input of the scene.
     * @param steps The steps before the frame.
     * @return The commands of the frame.
     */
    private static CommandBuffer frame(DepthPlay play, InputState input, int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            input.advance();
            play.update(input, STEP);
        }
        final CommandBuffer commands = new CommandBuffer(EXAMPLE_WIDTH, EXAMPLE_HEIGHT, COMMANDS);
        play.render(commands, 1.0);
        return commands;
    }

    /**
     * Creates the frames of the examples, in the order of {@link #EXAMPLES}.
     *
     * @param textures The texture store of the renderer.
     * @param closing Receives the release of the scenes and of their font.
     * @return The frames.
     */
    private static List<CommandBuffer> examples(TextureStore textures, List<Runnable> closing)
    {
        final List<CommandBuffer> frames = new ArrayList<>();
        final InputState input = new InputState(DepthKeys.createBindings());
        final DepthFont font = DepthFont.load(textures);
        final DepthSceneWalk walk = new DepthSceneWalk(DepthArt.createCache(textures));
        input.press(Key.D);
        frames.add(frame(walk, input, WALK_STEPS));
        input.release(Key.D);
        final DepthPlay corridor = new DepthCorridorExample(DepthArt.createCache(textures), textures, font.font());
        for (final int steps : CORRIDOR_STEPS)
        {
            frames.add(frame(corridor, input, steps));
        }
        final DepthPlay flight = new DepthFlightExample(DepthArt.createCache(textures));
        frames.add(frame(flight, input, FLIGHT_STEPS));
        closing.add(walk::close);
        closing.add(corridor::close);
        closing.add(flight::close);
        closing.add(font::release);
        return frames;
    }

    /**
     * Creates the frame of the corridor of sprites of the budget of the feature, the one of
     * {@code AwtScaledBenchmarkTest}: {@value #SPRITES} sprites of 48 by 96 pixels, a gradient inside an ellipse with
     * a translucent rim, on both sides of a corridor, from the farthest to the nearest, each at the scale of its depth.
     *
     * @param textures The texture store of the renderer.
     * @param closing What to release after the run, unused.
     * @return The frame.
     */
    private static List<CommandBuffer> sprites(TextureStore textures, List<Runnable> closing)
    {
        final int[] pixels = new int[SPRITE_WIDTH * SPRITE_HEIGHT];
        for (int i = 0; i < pixels.length; i++)
        {
            final double x = (i % SPRITE_WIDTH + 0.5) / SPRITE_WIDTH * 2.0 - 1.0;
            final double y = (i / SPRITE_WIDTH + 0.5) / SPRITE_HEIGHT * 2.0 - 1.0;
            final double distance = x * x + y * y;
            final int color = (i % SPRITE_WIDTH * 5 & 0xFF) << 16 | (i / SPRITE_WIDTH * 2 & 0xFF) << 8 | 0x80;
            if (distance < 0.9)
            {
                pixels[i] = 0xFF000000 | color;
            }
            else if (distance < 0.97)
            {
                pixels[i] = 0x80000000 | color;
            }
        }
        final int texture = textures.create(SPRITE_WIDTH, SPRITE_HEIGHT, pixels);
        final CommandBuffer commands = new CommandBuffer(SPRITES_WIDTH, SPRITES_HEIGHT, COMMANDS);
        for (int i = SPRITES - 1; i >= 0; i--)
        {
            final double scale = REFERENCE_DEPTH / (NEAREST + i * SPACING);
            final double side = i % 2 == 0 ? -SIDE : SIDE;
            commands.add(texture, 0, 0, SPRITE_WIDTH, SPRITE_HEIGHT)
                    .pivot(SPRITE_WIDTH / 2.0F, SPRITE_HEIGHT)
                    .position((float) (SPRITES_WIDTH / 2.0 + side * PIXELS_PER_METER * scale),
                              (float) (SPRITES_HEIGHT / 2.0 + CAMERA_HEIGHT * PIXELS_PER_METER * scale))
                    .scale((float) scale, (float) scale);
        }
        return List.of(commands);
    }

    /**
     * Returns the line of the report of the times of a renderer.
     *
     * @param name The name of the renderer.
     * @param times The median times of its run, in milliseconds.
     * @return The line.
     */
    private static String times(String name, double[] times)
    {
        return String.format(Locale.ROOT,
                             "| %s | %.3f | %.3f | %.3f | %.3f |%n",
                             name,
                             Double.valueOf(times[0]),
                             Double.valueOf(times[1]),
                             Double.valueOf(times[2]),
                             Double.valueOf(times[2] - times[0]));
    }

    /**
     * The frame of the entries is the same on both renderers but for its ties, and both show the colors of the rule,
     * computed as the device test computes them: {@code render-awt} on every pixel whose center is not exactly on a
     * boundary, {@code render-opengl} outside the ties of a device; the pixels compared with a device are counted.
     *
     * @throws IOException If the report cannot be written.
     */
    @Test
    void testEntries() throws IOException
    {
        PlatformRequirement.require(!GraphicsEnvironment.isHeadless(), "No display: headless graphics environment");
        final int[] awt = runAwt(WIDTH, HEIGHT, DepthRendererParityTest::entries, false).captures.get(0);
        final int[] gl = runOpenGl(WIDTH, HEIGHT, DepthRendererParityTest::entries, false).captures.get(0);

        final CommandBuffer commands = entries(new RecordingBackend(), new ArrayList<>()).get(0);
        final StringBuilder text = head("Depth parity: entries");
        text.append(compare("entries", awt, gl, commands, WIDTH));
        int certain = 0;
        int exact = 0;
        final List<String> mismatches = new ArrayList<>();
        for (int i = 0; i < awt.length; i++)
        {
            final int wanted = expected(i % WIDTH, i / WIDTH, DEVICE_TIE);
            final int sharp = expected(i % WIDTH, i / WIDTH, EXACT);
            certain += wanted == 0 || wanted == BACKGROUND ? 0 : 1;
            exact += sharp == 0 || sharp == BACKGROUND ? 0 : 1;
            final boolean wrong = sharp != 0 && difference(sharp, awt[i]) > TOLERANCE
                                  || wanted != 0 && difference(wanted, gl[i]) > TOLERANCE;
            if (wrong && mismatches.size() < 10)
            {
                mismatches.add(i % WIDTH + "," + i / WIDTH + ": awt " + Integer.toHexString(awt[i]) + " gl "
                               + Integer.toHexString(gl[i]) + " not " + Integer.toHexString(sharp) + " / "
                               + Integer.toHexString(wanted));
            }
        }
        text.append("\nPixels of an entry compared with the colors of the rule: on render-awt, outside the exact ")
            .append("ties, ")
            .append(exact)
            .append("; on render-opengl, outside the ties of a device (1/16 px), ")
            .append(certain)
            .append(".\n");
        report("depth-parity-entries.md", text);

        assertEquals(List.of(), mismatches);
        assertEquals(COMPARED, certain, () -> "Pixels compared with the rule as a device compares them: " + text);
        assertTrue(exact > certain, () -> "Pixels compared with the rule on render-awt: " + text);
    }

    /**
     * The scenes of the depth examples are the same on both renderers but for their ties, at each of the five
     * moments, and the five frames differ.
     *
     * @throws IOException If the report cannot be written.
     */
    @Test
    void testExamples() throws IOException
    {
        PlatformRequirement.require(!GraphicsEnvironment.isHeadless(), "No display: headless graphics environment");
        final Scenes scenes = DepthRendererParityTest::examples;
        final List<int[]> awt = runAwt(EXAMPLE_WIDTH, EXAMPLE_HEIGHT, scenes, false).captures;
        final List<int[]> gl = runOpenGl(EXAMPLE_WIDTH, EXAMPLE_HEIGHT, scenes, false).captures;

        final List<Runnable> closing = new ArrayList<>();
        final List<CommandBuffer> frames = examples(new RecordingBackend(), closing);
        final StringBuilder text = head("Depth parity: scenes of the examples");
        for (int k = 0; k < frames.size(); k++)
        {
            text.append(compare(EXAMPLES.get(k), awt.get(k), gl.get(k), frames.get(k), EXAMPLE_WIDTH));
            for (int other = 0; other < k; other++)
            {
                assertFalse(Arrays.equals(awt.get(other), awt.get(k)), EXAMPLES.get(k));
            }
        }
        closing.forEach(Runnable::run);
        report("depth-parity-examples.md", text);
    }

    /**
     * The corridor of 200 sprites is the same on both renderers but for its ties; its time on each is reported.
     *
     * @throws IOException If the report cannot be written.
     */
    @Test
    void testSprites() throws IOException
    {
        PlatformRequirement.require(!GraphicsEnvironment.isHeadless(), "No display: headless graphics environment");
        final Session awt = runAwt(SPRITES_WIDTH, SPRITES_HEIGHT, DepthRendererParityTest::sprites, true);
        final Session gl = runOpenGl(SPRITES_WIDTH, SPRITES_HEIGHT, DepthRendererParityTest::sprites, true);

        final CommandBuffer commands = sprites(new RecordingBackend(), new ArrayList<>()).get(0);
        final StringBuilder text = head("Depth parity: 200 scaled sprites");
        text.append(compare("200 sprites", awt.captures.get(0), gl.captures.get(0), commands, SPRITES_WIDTH))
            .append("\nMedian times of ")
            .append(MEASURED)
            .append(" frames after ")
            .append(WARM_UP)
            .append(", in milliseconds, logical frame of 640 x 360, with the coverage agent if the build has one. ")
            .append("A read back waits for the frame to be drawn, which a present alone does not on OpenGL.\n\n")
            .append("| Renderer | Empty frame presented and read back | Sprites presented ")
            .append("| Sprites presented and read back | Difference with the empty frame |\n")
            .append("|---|---|---|---|---|\n")
            .append(times("render-awt", awt.times))
            .append(times("render-opengl", gl.times));
        report("depth-parity-sprites.md", text);
    }

    /**
     * Counts the ties of each frame of the walk of the corridor, headless: the camera stands at a round depth at its
     * stops, where the frame has exact ties, and none while it moves.
     *
     * @throws IOException If the report cannot be written.
     */
    @Test
    void testTies() throws IOException
    {
        final RecordingBackend textures = new RecordingBackend();
        final InputState input = new InputState(DepthKeys.createBindings());
        final DepthFont font = DepthFont.load(textures);
        final DepthPlay corridor = new DepthCorridorExample(DepthArt.createCache(textures), textures, font.font());
        final CommandBuffer commands = new CommandBuffer(EXAMPLE_WIDTH, EXAMPLE_HEIGHT, COMMANDS);
        final int[] exact = new int[CORRIDOR_WALK + 1];
        int frames = 0;
        long ties = 0;
        long exacts = 0;
        for (int step = 0; step <= CORRIDOR_WALK; step++)
        {
            commands.clear();
            corridor.render(commands, 1.0);
            exact[step] = count(distances(commands, EXAMPLE_WIDTH, EXAMPLE_HEIGHT, false), EXACT);
            frames += exact[step] > 0 ? 1 : 0;
            exacts += exact[step];
            ties += count(distances(commands, EXAMPLE_WIDTH, EXAMPLE_HEIGHT, true), TIE);
            input.advance();
            corridor.update(input, STEP);
        }
        corridor.close();
        font.release();
        final double pixels = (double) EXAMPLE_WIDTH * EXAMPLE_HEIGHT * (CORRIDOR_WALK + 1);
        final String text = String.format(Locale.ROOT,
                                          "## Depth parity: ties of the walk of the corridor (ADR-0253, REQ-DEPTH-005)"
                                                       + "%n%nFrames at the end of each step, from 0 to %d: %d with "
                                                       + "exact ties (closer than %s px); exact ties: %.4f %% of the "
                                                       + "pixels; ties (closer than 1/%d px, or texel of an enlarged "
                                                       + "entry): %.4f %%; exact ties at "
                                                       + "0 s, 1.5 s, 6 s, 11.5 s and 12 s: %d, %d, %d, %d, %d.%n",
                                          Integer.valueOf(CORRIDOR_WALK),
                                          Integer.valueOf(frames),
                                          Double.toString(EXACT),
                                          Double.valueOf(exacts * 100.0 / pixels),
                                          Integer.valueOf(TIE_DIVISOR),
                                          Double.valueOf(ties * 100.0 / pixels),
                                          Integer.valueOf(exact[0]),
                                          Integer.valueOf(exact[CORRIDOR_STEPS[0]]),
                                          Integer.valueOf(exact[CORRIDOR_STEPS[0] + CORRIDOR_STEPS[1]]),
                                          Integer.valueOf(exact[CORRIDOR_WALK - 30]),
                                          Integer.valueOf(exact[CORRIDOR_WALK]));
        report("depth-parity-ties.md", text);

        assertTrue(exact[CORRIDOR_STEPS[0] + CORRIDOR_STEPS[1]] > 0, text);
        assertEquals(0, exact[CORRIDOR_STEPS[0]], text);
    }

    /**
     * Creation of the frames of a run with the textures of its renderer.
     */
    @FunctionalInterface
    private interface Scenes
    {
        /**
         * Creates the frames.
         *
         * @param textures The texture store of the renderer.
         * @param closing Receives what to release after the run.
         * @return The commands of each frame.
         */
        List<CommandBuffer> create(TextureStore textures, List<Runnable> closing);
    }

    /**
     * State of a run: each frame is presented until two consecutive captures of the logical frame are the same, then
     * the next one; after the last one, the time of the first frame is measured if asked, and the loop stopped.
     */
    private static final class Session
    {
        /** Renderer of the run. */
        private final RenderBackend backend;
        /** Commands of each frame. */
        private final List<CommandBuffer> frames;
        /** Pixels of the logical frame. */
        private final int pixels;
        /** {@code true} to measure the time of the first frame. */
        private final boolean measured;
        /** Captures kept, one per frame. */
        private final List<int[]> captures = new ArrayList<>();
        /**
         * Median times in milliseconds: an empty frame presented and read back, the first frame presented, the first
         * frame presented and read back.
         */
        private final double[] times = new double[3];
        /** Loop of the run, stopped at the end. */
        private GameLoop loop;
        /** Previous capture of the current frame, {@code null} if none. */
        private int[] previous;
        /** Frames of the run. */
        private int total;

        /**
         * Creates the state.
         *
         * @param backend The renderer of the run.
         * @param frames The commands of each frame.
         * @param pixels The pixels of the logical frame.
         * @param measured {@code true} to measure the time of the first frame.
         */
        Session(RenderBackend backend, List<CommandBuffer> frames, int pixels, boolean measured)
        {
            this.backend = backend;
            this.frames = frames;
            this.pixels = pixels;
            this.measured = measured;
        }

        /**
         * Presents the current frame and captures it; called at each frame, on the runtime thread.
         */
        void onFrame()
        {
            backend.present(frames.get(Math.min(captures.size(), frames.size() - 1)));
            total++;
            final int[] image = new int[pixels];
            backend.capture(FrameSource.LOGICAL, image);
            if (Arrays.equals(image, previous))
            {
                captures.add(image);
                previous = null;
            }
            else
            {
                previous = image;
            }
            if (captures.size() == frames.size())
            {
                if (measured)
                {
                    measure();
                }
                loop.stop();
            }
            else if (total >= MAX_FRAMES)
            {
                loop.stop();
            }
        }

        /**
         * Measures the first frame: an empty frame presented and read back, then the frame presented, then read back,
         * {@value #MEASURED} times after {@value #WARM_UP}.
         */
        private void measure()
        {
            final CommandBuffer empty = new CommandBuffer(SPRITES_WIDTH, SPRITES_HEIGHT, 1);
            final int[] scratch = new int[pixels];
            final long[][] durations = new long[times.length][MEASURED];
            for (int i = -WARM_UP; i < MEASURED; i++)
            {
                final long start = System.nanoTime();
                backend.present(empty);
                backend.capture(FrameSource.LOGICAL, scratch);
                final long cleared = System.nanoTime();
                backend.present(frames.get(0));
                final long presented = System.nanoTime();
                backend.capture(FrameSource.LOGICAL, scratch);
                final long read = System.nanoTime();
                if (i >= 0)
                {
                    durations[0][i] = cleared - start;
                    durations[1][i] = presented - cleared;
                    durations[2][i] = read - cleared;
                }
            }
            for (int k = 0; k < times.length; k++)
            {
                Arrays.sort(durations[k]);
                times[k] = durations[k][MEASURED / 2] / MILLISECOND;
            }
        }
    }
}
