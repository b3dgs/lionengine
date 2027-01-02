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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.examples.material.DissolveShader;
import com.b3dgs.lionengine.examples.material.MaterialPanel;
import com.b3dgs.lionengine.examples.shadow.ShadowPanel;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.WindowSize;
import com.b3dgs.lionengine.platform.awt.AwtPlatform;
import com.b3dgs.lionengine.platform.lwjgl.LwjglPlatform;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.CpuFilter;
import com.b3dgs.lionengine.render.CustomFilter;
import com.b3dgs.lionengine.render.FilterKind;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.FilterPass;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.PassScale;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.render.hqx.HqxTable;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.scenery.LineScroll;
import com.b3dgs.lionengine.scenery.PerspectiveLayer;

/**
 * The two desktop renderers draw the same pixels: the same commands presented by {@code render-awt} in an AWT window
 * and by {@code render-opengl} on the OpenGL 2.1 context of the LWJGL platform, compared pixel by pixel over the whole
 * window within 2 units per channel (platform test, REQ-FE-002, REQ-SPRITE-010, REQ-SPRITE-014, REQ-SPRITE-015,
 * REQ-SPRITE-016, REQ-FILTER-001, REQ-FILTER-002, REQ-FILTER-003, REQ-FILTER-004, REQ-FILTER-005, REQ-FILTER-007,
 * REQ-FILTER-009, REQ-RASTER-001, ADR-0114, ADR-0124, ADR-0127, ADR-0131, ADR-0135, ADR-0144, ADR-0169, ADR-0196,
 * ADR-0197, ADR-0209, ADR-0245, ADR-0248).
 *
 * <p>
 * The frame covers positions, scale, mirror, rotations of 90 and 45 degrees around a pivot (off the texel boundaries
 * for 45 degrees: a pixel center exactly on a boundary may take either texel, a tie each renderer breaks its own way),
 * tint, opacity over another entry, a viewport, a source rectangle partly outside its texture, and the blend modes (an
 * additive square over the grid enlarged, a multiplied square overlapping it, drawn after it, ADR-0196), and drawn
 * primitives of {@link Shapes} (a filled and an outlined rectangle, a filled and an outlined circle, translucent ones
 * among them, a vertical line and two diagonal lines off the pixel centers, ADR-0197), presented with
 * {@code INTEGER} scaling at a scale of 2 with black bars; then with bilinear filtering; then with a custom post filter
 * that has a CPU version for the AWT renderer and a fragment shader for the OpenGL one; then with the standard CRT post
 * filter, computed on the CPU by the AWT renderer and by its shader on the OpenGL one, first at its default parameters,
 * then tuned by the game (stronger scanlines, curvature and vignette, the aperture grille on, ADR-0131); then with a
 * custom post filter of two passes on the OpenGL renderer, the odd rows darkened then averaged with the original frame,
 * and its CPU version on the AWT renderer (ADR-0135); then with {@code HQ2X} and {@code HQ3X}, drawn by the hqx scaler
 * on the CPU by the AWT renderer and by its shaders on the OpenGL one, at the scales 2, 3 and 4 (the window resized to
 * each, ADR-0169). In every frame, an effect after layer 0 inverts the colors of the entries drawn so far inside a
 * viewport, and a lighting after layer 0 multiplies the frame inside another viewport by a light map of an ambient
 * color and two point lights, one saturated by its intensity, under the shapes of layer 1 (ADR-0209), one entry lit by
 * its normal map, rotated and flipped (REQ-SPRITE-017), and four entries drawn with a palette per line that changes at
 * every line, over an index map of a part of their texture with translucent texels: texel for pixel, mirrored,
 * enlarged, and, after the stages of layer 0, with a tint and an alpha (ADR-0245).
 * </p>
 *
 * <p>
 * Neither frame is read from the screen: each is read through {@link RenderBackend#capture(FrameSource, int[])} of its
 * renderer with {@link FrameSource#SURFACE}, in the render callback after the present and before the platform swaps
 * (ADR-0199). A screen capture depended on the window system: under Xvfb without a window manager, AWT could report
 * the canvas at the origin of the screen, every capture was then black, and each {@code Robot.waitForIdle} took up to
 * seconds, so a run made no capture, or ran for minutes.
 * </p>
 */
@Tag("platform")
@Tag("lwjgl")
@DisabledOnOs(value = OS.MAC,
              disabledReason = "AWT and GLFW cannot share a JVM on macOS: "
                               + "AWT deadlocks under -XstartOnFirstThread, GLFW hangs once AWT started (ADR-0167)")
final class DesktopRendererParityTest
{
    /** Logical frame width. */
    private static final int WIDTH = 96;
    /** Logical frame height. */
    private static final int HEIGHT = 64;
    /** Surface width: the frame at a scale of 2 with bars of 4 pixels. */
    private static final int SURFACE_WIDTH = 200;
    /** Surface height: the frame at a scale of 2 with bars of 6 pixels. */
    private static final int SURFACE_HEIGHT = 140;
    /** Place of the panels in the compared frame, on each axis. */
    private static final int BARS = 8;
    /**
     * The sizes of the surface at the scales 3 and 4 are the next multiples of this one: whole numbers of the units of
     * AWT when the display is scaled by 125, 150 or 200 %, so that its window has exactly the size asked.
     */
    private static final int SIZE_STEP = 30;
    /** Largest difference allowed per channel. */
    private static final int TOLERANCE = 2;
    /** Largest difference of a channel of a smooth texture, mixed with the weights of the graphics card. */
    private static final int SMOOTH_TOLERANCE = 6;
    /** Frames presented after a request before its capture is tried. */
    private static final int PERIOD = 4;
    /** Largest number of frames of a run. */
    private static final int MAX_FRAMES = 1200;
    /**
     * Number of captures: sharp, bilinear, custom filter, CRT, tuned CRT, filter of two passes, then {@code HQ2X} and
     * {@code HQ3X} at the scales 2, 3 and 4.
     */
    private static final int CAPTURES = 12;
    /** Index of the capture of {@code HQ2X} at a scale of 2, the first of the hqx captures. */
    private static final int HQX_CAPTURE = 6;
    /** Index of the capture of the filter of two passes. */
    private static final int PASSES_CAPTURE = 5;
    /** Index of the capture of the tuned CRT. */
    private static final int TUNED_CAPTURE = 4;
    /** Values of the tuned CRT: scanline, mask, curvature, vignette. */
    private static final float[] TUNED =
    {
        0.6F, 0.5F, 0.12F, 0.4F
    };
    /** Top side of the panel of the shadows. */
    private static final int SHADOWS = 80;
    /** Logical frame width of the frames of the perspective floor: the one of the showcase games. */
    private static final int FLOOR_WIDTH = 640;
    /** Logical frame height of the frames of the perspective floor. */
    private static final int FLOOR_HEIGHT = 360;
    /** Width of the images of the planes, in texels. */
    private static final int PLANE_WIDTH = 256;
    /** Rows of the planes and of their images. */
    private static final int PLANE_ROWS = 96;
    /** Lines of the frame under the floor, where a line scroll mirrors it. */
    private static final int WATER = 48;
    /** Image of the floor. */
    private static final ResourceKey FLOOR_IMAGE = new ResourceKey("floor.png");
    /** Image of the clouds. */
    private static final ResourceKey CLOUDS_IMAGE = new ResourceKey("clouds.png");
    /**
     * Frames of the perspective floor: the scale of the far edge, the scale of the near edge, the speed of the near
     * edge and the scroll, at several depths, in both directions and at parts of a pixel. The last three walk their
     * far rows by more than three texels per pixel: far from the left edge of the frame, their positions on the very
     * edge of a texel are where a GPU that interpolates in single precision picks a neighbour unless its strips keep
     * a guard (ADR-0260); the first of them is the frame a review found wrong at the pixel 503 of its row 220.
     */
    private static final double[][] FLOORS =
    {
        {
            0.5, 2.0, 1.0, 0.0
        },
        {
            0.5, 2.0, 1.0, 3.25
        },
        {
            0.5, 2.0, 1.0, -1234.75
        },
        {
            1.0, 4.0, 1.5, 100_000.5
        },
        {
            0.25, 1.0, 0.5, -7.125
        },
        {
            1.0, 1.0, 1.0, 17.0
        },
        {
            0.75, 3.0, 2.0, 10_000_000.5
        },
        {
            2.0, 0.5, 1.0, 55.5
        },
        {
            0.3, 1.7, 0.9, -9_999_999.3
        },
        {
            0.25, 1.0, 1.0, 1924.5
        },
        {
            0.2, 1.0, 1.0, 729.75
        },
        {
            0.135, 7.4, 1.0, -4321.25
        }
    };
    /** Post filter darkening the odd rows of the presented frame. */
    private static final OutputFilter ROWS = new OutputFilter("test:rows", FilterKind.POST);
    /** Fragment shader of {@link #ROWS}: the color halved and floored on odd rows, as the CPU version. */
    private static final ResourceKey ROWS_SHADER = new ResourceKey("shaders/rows.frag");
    /** Post filter of two passes: the odd rows darkened, then averaged with the original frame (ADR-0135). */
    private static final OutputFilter PASSES = new OutputFilter("test:passes", FilterKind.POST);
    /** Fragment shader of the second pass of {@link #PASSES}: the average of the source and the original frame. */
    private static final ResourceKey AVERAGE_SHADER = new ResourceKey("shaders/average.frag");
    /** Source of {@link #AVERAGE_SHADER}, the sum halved and floored as the CPU version. */
    private static final String AVERAGE_SOURCE = """
                                                 uniform sampler2D u_source;
                                                 uniform sampler2D u_original;
                                                 varying vec2 v_texCoord;
                                                 void main()
                                                 {
                                                     vec3 sum = texture2D(u_source, v_texCoord).rgb
                                                                + texture2D(u_original, v_texCoord).rgb;
                                                     gl_FragColor = vec4(floor(sum * 127.5 + 0.01) / 255.0, 1.0);
                                                 }
                                                 """;
    /** Effect after layer 0 inverting the colors of the frame drawn so far (ADR-0209). */
    private static final OutputFilter INVERT = new OutputFilter("test:invert", FilterKind.POST);
    /** Fragment shader of {@link #INVERT}. */
    private static final ResourceKey INVERT_SHADER = new ResourceKey("shaders/invert.frag");
    /** Source of {@link #INVERT_SHADER}, exact as the CPU version. */
    private static final String INVERT_SOURCE = """
                                                uniform sampler2D u_source;
                                                varying vec2 v_texCoord;
                                                void main()
                                                {
                                                    vec3 color = texture2D(u_source, v_texCoord).rgb;
                                                    gl_FragColor = vec4(vec3(1.0) - color, 1.0);
                                                }
                                                """;
    /** Source of {@link #ROWS_SHADER}, in the subset of GLSL ES 1.00 and GLSL 1.20. */
    private static final String ROWS_SOURCE = """
                                              uniform sampler2D u_source;
                                              uniform vec2 u_outputSize;
                                              varying vec2 v_texCoord;
                                              void main()
                                              {
                                                  vec3 color = texture2D(u_source, v_texCoord).rgb;
                                                  float row = floor((1.0 - v_texCoord.y) * u_outputSize.y);
                                                  if (mod(row, 2.0) > 0.5)
                                                  {
                                                      color = floor(color * 127.5 + 0.01) / 255.0;
                                                  }
                                                  gl_FragColor = vec4(color, 1.0);
                                              }
                                              """;

    /**
     * Creates a windowed request of the surface size, scaled by whole multiples.
     *
     * @param filters The filters.
     * @return The request.
     */
    private static DisplayRequest request(List<OutputFilter> filters)
    {
        return new DisplayRequest(ScreenMode.WINDOWED,
                                  null,
                                  new WindowSize(SURFACE_WIDTH, SURFACE_HEIGHT),
                                  ScalingPolicy.INTEGER,
                                  filters);
    }

    /**
     * Returns the request applied after a capture.
     *
     * @param capture The index of the capture just made.
     * @return The next request.
     */
    private static DisplayRequest next(int capture)
    {
        if (capture == 0)
        {
            return request(List.of(OutputFilter.BILINEAR));
        }
        if (capture == 1)
        {
            return request(List.of(OutputFilter.NONE, ROWS));
        }
        if (capture == TUNED_CAPTURE)
        {
            return request(List.of(OutputFilter.NONE, PASSES));
        }
        if (capture >= PASSES_CAPTURE)
        {
            final int next = capture + 1;
            final OutputFilter filter = (next - HQX_CAPTURE) % 2 == 0 ? OutputFilter.HQ2X : OutputFilter.HQ3X;
            return new DisplayRequest(ScreenMode.WINDOWED,
                                      null,
                                      new WindowSize(width(next), height(next)),
                                      ScalingPolicy.INTEGER,
                                      List.of(filter));
        }
        return request(List.of(OutputFilter.NONE, OutputFilter.CRT));
    }

    /**
     * Returns the presentation scale of a capture.
     *
     * @param capture The index of the capture.
     * @return 2, then 3 and 4 for the last hqx captures.
     */
    private static int scale(int capture)
    {
        return capture < HQX_CAPTURE + 2 ? 2 : 3 + (capture - HQX_CAPTURE - 2) / 2;
    }

    /**
     * Returns the surface width of a capture.
     *
     * @param capture The index of the capture.
     * @return The width: the frame at its scale with bars.
     */
    private static int width(int capture)
    {
        final int scale = scale(capture);
        return scale == 2 ? SURFACE_WIDTH : Math.ceilDiv(scale * WIDTH, SIZE_STEP) * SIZE_STEP;
    }

    /**
     * Returns the surface height of a capture.
     *
     * @param capture The index of the capture.
     * @return The height: the frame at its scale with bars.
     */
    private static int height(int capture)
    {
        final int scale = scale(capture);
        return scale == 2 ? SURFACE_HEIGHT : Math.ceilDiv(scale * HEIGHT, SIZE_STEP) * SIZE_STEP;
    }

    /**
     * Tunes the CRT of a backend with {@link #TUNED}.
     *
     * @param backend The backend.
     */
    private static void tune(RenderBackend backend)
    {
        final List<FilterParameter> parameters = backend.getParameters(OutputFilter.CRT);
        for (int i = 0; i < TUNED.length; i++)
        {
            backend.setParameter(OutputFilter.CRT, parameters.get(i).name(), TUNED[i]);
        }
    }

    /**
     * Creates the filter darkening the odd rows, with its CPU version and its fragment shader.
     *
     * @return The filter.
     */
    private static CustomFilter rows()
    {
        return new CustomFilter()
        {
            @Override
            public OutputFilter getFilter()
            {
                return ROWS;
            }

            @Override
            public ResourceKey getFragmentShader()
            {
                return ROWS_SHADER;
            }

            @Override
            public CpuFilter getCpuFilter()
            {
                return DesktopRendererParityTest::darken;
            }
        };
    }

    /**
     * CPU version of {@link #ROWS}: the odd rows of the presented frame halved, as {@code ScanlinesExample} does.
     *
     * @param source The presented frame.
     * @param sourceWidth The source width, the target one.
     * @param sourceHeight The source height, the target one.
     * @param target The filtered frame.
     * @param targetWidth The target width.
     * @param targetHeight The target height.
     */
    private static void darken(int[] source,
                               int sourceWidth,
                               int sourceHeight,
                               int[] target,
                               int targetWidth,
                               int targetHeight)
    {
        ScanlinesExample.darkenOddRows(source, targetWidth, targetHeight, target);
    }

    /**
     * Creates the effect inverting the colors, with its CPU version and its fragment shader.
     *
     * @return The filter.
     */
    private static CustomFilter invert()
    {
        return new CustomFilter()
        {
            @Override
            public OutputFilter getFilter()
            {
                return INVERT;
            }

            @Override
            public ResourceKey getFragmentShader()
            {
                return INVERT_SHADER;
            }

            @Override
            public CpuFilter getCpuFilter()
            {
                return DesktopRendererParityTest::invert;
            }
        };
    }

    /**
     * CPU version of {@link #INVERT}: each channel of the frame drawn so far inverted, opaque.
     *
     * @param source The frame drawn so far.
     * @param sourceWidth The source width, the target one.
     * @param sourceHeight The source height, the target one.
     * @param target The inverted frame.
     * @param targetWidth The target width.
     * @param targetHeight The target height.
     */
    private static void invert(int[] source,
                               int sourceWidth,
                               int sourceHeight,
                               int[] target,
                               int targetWidth,
                               int targetHeight)
    {
        for (int i = 0; i < targetWidth * targetHeight; i++)
        {
            target[i] = 0xFF000000 | ~source[i] & 0xFFFFFF;
        }
    }

    /**
     * Creates the filter of two passes, with its CPU version and its passes.
     *
     * @return The filter.
     */
    private static CustomFilter passes()
    {
        return new CustomFilter()
        {
            @Override
            public OutputFilter getFilter()
            {
                return PASSES;
            }

            @Override
            public List<FilterPass> getPasses()
            {
                return List.of(new FilterPass(FilterPass.Format.ENGINE,
                                              ROWS_SHADER,
                                              null,
                                              PassScale.SOURCE_SIZE,
                                              false,
                                              0,
                                              null),
                               new FilterPass(FilterPass.Format.ENGINE,
                                              AVERAGE_SHADER,
                                              null,
                                              PassScale.OUTPUT_SIZE,
                                              false,
                                              0,
                                              null));
            }

            @Override
            public CpuFilter getCpuFilter()
            {
                return DesktopRendererParityTest::average;
            }
        };
    }

    /**
     * CPU version of {@link #PASSES}: the odd rows darkened, then each channel the floor of the average with the
     * presented frame.
     *
     * @param source The presented frame.
     * @param sourceWidth The source width, the target one.
     * @param sourceHeight The source height, the target one.
     * @param target The filtered frame.
     * @param targetWidth The target width.
     * @param targetHeight The target height.
     */
    private static void average(int[] source,
                                int sourceWidth,
                                int sourceHeight,
                                int[] target,
                                int targetWidth,
                                int targetHeight)
    {
        ScanlinesExample.darkenOddRows(source, targetWidth, targetHeight, target);
        for (int i = 0; i < targetWidth * targetHeight; i++)
        {
            int color = 0xFF000000;
            for (int shift = 0; shift < 24; shift += 8)
            {
                color |= ((target[i] >> shift & 0xFF) + (source[i] >> shift & 0xFF) >> 1) << shift;
            }
            target[i] = color;
        }
    }

    /**
     * Creates the resources holding the shader of the filter.
     *
     * @return The resources.
     * @throws IOException If the shader cannot be written.
     */
    private static Resources resources() throws IOException
    {
        final MemoryProvider provider = new MemoryProvider();
        try (OutputStream output = provider.openWrite(ROWS_SHADER))
        {
            output.write(ROWS_SOURCE.getBytes(StandardCharsets.UTF_8));
        }
        try (OutputStream output = provider.openWrite(AVERAGE_SHADER))
        {
            output.write(AVERAGE_SOURCE.getBytes(StandardCharsets.UTF_8));
        }
        try (OutputStream output = provider.openWrite(INVERT_SHADER))
        {
            output.write(INVERT_SOURCE.getBytes(StandardCharsets.UTF_8));
        }
        return new Resources(provider);
    }

    /**
     * Fills the commands of the compared frame.
     *
     * @param textures The texture store of the renderer.
     * @param shapes The shapes drawn by the renderer.
     * @param commands The commands.
     */
    private static void fill(TextureStore textures, Shapes shapes, CommandBuffer commands)
    {
        final int quad = textures.create(2, 2, new int[]
        {
            0xFFFF0000, 0xFF00FF00, 0xFF0000FF, 0xFFFFFFFF
        });
        final int[] pixels = new int[16];
        for (int i = 0; i < pixels.length; i++)
        {
            pixels[i] = 0xFF000000 | i * 0x0F << 16 | (15 - i) * 0x0F << 8 | (i * 5 & 0xFF);
        }
        final int grid = textures.create(4, 4, pixels);
        final int white = textures.create(1, 1, new int[]
        {
            0xFFFFFFFF
        });
        commands.add(quad, 0, 0, 2, 2).position(4.0F, 4.0F);
        commands.add(quad, 0, 0, 2, 2).position(10.0F, 4.0F).scale(3.0F, 2.0F);
        commands.add(quad, 0, 0, 2, 2).position(26.0F, 4.0F).scale(-2.0F, 2.0F);
        commands.add(grid, 0, 0, 4, 4).position(36.0F, 8.0F).pivot(2.0F, 2.0F).rotation(90.0F).scale(2.0F, 2.0F);
        commands.add(grid, 0, 0, 4, 4).position(52.0F, 12.0F).pivot(1.5F, 1.5F).rotation(45.0F).scale(3.0F, 3.0F);
        commands.add(white, 0, 0, 1, 1).position(64.0F, 4.0F).scale(6.0F, 6.0F).tint(0xFFFF8000).alpha(0.75F);
        commands.add(quad, 0, 0, 1, 1).position(72.0F, 4.0F).scale(8.0F, 8.0F);
        commands.add(white, 0, 0, 1, 1).position(76.0F, 8.0F).scale(8.0F, 8.0F).tint(0xFF00FF00).alpha(0.5F);
        commands.add(grid, 1, 1, 6, 6).position(8.0F, 40.0F).scale(2.0F, 2.0F);
        final int[] normals = new int[16];
        for (int i = 0; i < normals.length; i++)
        {
            normals[i] = 0xFF0000E0 | 64 + i % 4 * 40 << 16 | 64 + i / 4 * 40 << 8;
        }
        commands.add(grid, 0, 0, 4, 4)
                .position(30.0F, 48.0F)
                .pivot(2.0F, 2.0F)
                .rotation(90.0F)
                .scale(-3.0F, 3.0F)
                .normalMap(textures.create(4, 4, normals));
        commands.setViewport(new Viewport(30, 30, 20, 20));
        commands.add(white, 0, 0, 1, 1).position(15.0F, 15.0F).scale(10.0F, 10.0F).tint(0xFF8080FF);
        commands.resetViewport();
        commands.add(grid, 0, 0, 4, 4).position(64.0F, 28.0F).scale(8.0F, 8.0F);
        commands.add(white, 0, 0, 1, 1)
                .position(66.0F, 30.0F)
                .scale(16.0F, 16.0F)
                .tint(0xFF4080C0)
                .alpha(0.75F)
                .blend(BlendMode.ADDITIVE);
        commands.add(quad, 0, 0, 2, 2).position(76.0F, 40.0F).scale(6.0F, 6.0F).alpha(0.6F).blend(BlendMode.MULTIPLY);
        rasters(textures, commands);
        commands.setViewport(new Viewport(40, 0, 24, 30));
        commands.effect(0, INVERT);
        commands.setViewport(new Viewport(0, 32, 40, 32));
        commands.lighting(0, 0x606060);
        commands.light(14.0F, 12.0F, 14.0F, 0xFFD080, 1.25F);
        commands.light(32.5F, 24.5F, 6.0F, 0x80C0FF, 1.0F);
        commands.resetViewport();
        shapes.layer(1).color(0xC0FF00FF).fillRectangle(commands, 22.0F, 54.0F, 6.0F, 5.0F);
        shapes.color(0xFF00FFFF).width(1.5F).rectangle(commands, 30.25F, 53.4F, 9.5F, 9.2F);
        shapes.color(0xFFFFFF00).fillCircle(commands, 46.0F, 58.3F, 4.6F);
        shapes.color(0x8000FF80).circle(commands, 56.5F, 58.0F, 5.0F);
        shapes.color(0xFFFF4040).line(commands, 1.3F, 62.2F, 19.1F, 54.7F);
        shapes.width(1.0F).line(commands, 24.5F, 14.0F, 24.5F, 36.0F);
        shapes.line(commands, 60.6F, 20.2F, 90.1F, 26.7F);
        shapes.color(0x80FF8000).fillPolygon(commands, 84.3F, 50.2F, 93.8F, 61.9F, 84.7F, 58.1F, 76.4F, 62.6F);
        shapes.color(0xFFFFFFFF).polygon(commands, 84.3F, 50.2F, 93.8F, 61.9F, 84.7F, 58.1F, 76.4F, 62.6F);
    }

    /**
     * Adds the entries drawn with a palette per line (ADR-0245): an image of 8 by 8 texels, one in five translucent,
     * whose index map covers the 6 by 6 texels inside its border, one slot in four left unchanged, with a palette of
     * 3 colors that changes at every line of the frame; drawn texel for pixel, mirrored, enlarged twice from a part
     * of the image, and, at layer 1, after the effect and the lighting of layer 0 ran, with a tint and an alpha.
     *
     * @param textures The texture store of the renderer.
     * @param commands The commands.
     */
    private static void rasters(TextureStore textures, CommandBuffer commands)
    {
        final int[] pixels = new int[64];
        for (int i = 0; i < pixels.length; i++)
        {
            pixels[i] = (i % 5 == 2 ? 0x80000000 : 0xFF000000) | (i * 3 + 20) << 16 | (200 - i * 2) << 8 | 96;
        }
        final int image = textures.create(8, 8, pixels);
        final byte[] slots = new byte[36];
        for (int i = 0; i < slots.length; i++)
        {
            slots[i] = (byte) ((i + i / 6) % 4);
        }
        final int[] colors = new int[HEIGHT * 3];
        for (int i = 0; i < colors.length; i++)
        {
            final int line = i / 3;
            colors[i] = (i % 3 * 100 + 40) << 16 | (line * 3 + 30) << 8 | (255 - line * 2);
        }
        final int indexMap = textures.createIndexMap(1, 1, 6, 6, 3, slots);
        final int linePalette = textures.createLinePalette(3, HEIGHT, colors);
        commands.add(image, 0, 0, 8, 8).position(2.0F, 12.0F).raster(indexMap, linePalette);
        commands.add(image, 0, 0, 8, 8).position(21.0F, 12.0F).scale(-1.0F, 1.0F).raster(indexMap, linePalette);
        commands.add(image, 2, 1, 4, 4).position(2.0F, 22.0F).scale(2.0F, 2.0F).raster(indexMap, linePalette);
        commands.add(image, 0, 0, 8, 8)
                .position(13.0F, 22.0F)
                .tint(0xFFFF8040)
                .alpha(0.75F)
                .layer(1)
                .raster(indexMap, linePalette);
    }

    /**
     * Runs a platform on the calling thread until the captures are made, or {@value #MAX_FRAMES} frames.
     *
     * @param platform The platform with the renderer attached.
     * @param backend The renderer.
     * @param diagnosis Receives the frames run and the last surface size seen, for the message of a failed assertion.
     * @return The captures, ARGB from the top-left corner.
     */
    private static List<int[]> run(Platform platform, RenderBackend backend, StringBuilder diagnosis)
    {
        try (Shapes shapes = new Shapes(backend.getTextureStore()))
        {
            final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 16);
            fill(backend.getTextureStore(), shapes, commands);
            final Session session = new Session(platform, backend);
            final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, new Log(), step ->
            {
                // Nothing to update: the frame is fixed.
            }, (alpha, delta) ->
            {
                backend.present(commands);
                session.onFrame();
            });
            session.loop = loop;
            platform.start(loop, loop.getInbox());
            diagnosis.append(session.captures.size())
                     .append(" captures after ")
                     .append(session.total)
                     .append(" frames, last surface size ")
                     .append(session.lastWidth)
                     .append('x')
                     .append(session.lastHeight);
            return session.captures;
        }
    }

    /**
     * Presents with {@code render-awt} on the platform of an AWT window and reads each frame through its capture.
     *
     * @param diagnosis Receives the diagnosis of the run.
     * @return The captures.
     */
    private static List<int[]> runAwt(StringBuilder diagnosis)
    {
        final AwtPlatform platform = new AwtPlatform(WIDTH, HEIGHT, request(List.of()), new Log().getSink());
        final AwtRenderBackend backend = new AwtRenderBackend(platform);
        backend.registerHqx(new HqxTable());
        backend.register(rows());
        backend.register(invert());
        backend.register(passes());
        platform.attach(backend);
        return run(platform, backend, diagnosis);
    }

    /**
     * Presents with {@code render-opengl} on the LWJGL platform and reads each frame through its capture.
     *
     * @param diagnosis Receives the diagnosis of the run.
     * @return The captures.
     * @throws IOException If the shader cannot be written.
     */
    private static List<int[]> runOpenGl(StringBuilder diagnosis) throws IOException
    {
        final LwjglPlatform platform;
        try
        {
            platform = new LwjglPlatform(WIDTH, HEIGHT, request(List.of()), new Log().getSink());
        }
        catch (final IllegalStateException exception)
        {
            return Assumptions.abort("GLFW cannot start here: " + exception.getMessage());
        }
        final GlRenderBackend backend = new GlRenderBackend(platform, resources());
        backend.registerHqx(new HqxTable());
        backend.register(rows());
        backend.register(invert());
        backend.register(passes());
        platform.attach(backend);
        return run(platform, backend, diagnosis);
    }

    /**
     * Tells whether a pixel of a capture samples the enlarged frame exactly on a texel boundary: {@code HQ2X} at a
     * scale of 3 draws its doubled frame at a ratio of 1.5, and the center of every third device column and row, from
     * the second, falls between two texels, a tie each renderer breaks its own way. {@code HQ2X} at 4 (a ratio of 2)
     * and {@code HQ3X} at 4 (a ratio of 4 / 3) have no tie.
     *
     * @param capture The index of the capture.
     * @param x The horizontal position on the surface.
     * @param y The vertical position on the surface.
     * @return {@code true} for a tie.
     */
    private static boolean isTie(int capture, int x, int y)
    {
        final int left = (width(capture) - scale(capture) * WIDTH) / 2;
        final int top = (height(capture) - scale(capture) * HEIGHT) / 2;
        return capture == HQX_CAPTURE + 2 && ((x - left) % 3 == 1 || (y - top) % 3 == 1);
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
     * Every pixel of the window is the same on both renderers within the tolerance, for the sharp, bilinear and
     * filtered presentations; the frame is not empty; the tuned CRT differs from the default one.
     *
     * @throws IOException If the shader cannot be written.
     */
    @Test
    void testSamePixels() throws IOException
    {
        PlatformRequirement.require(!GraphicsEnvironment.isHeadless(), "No display: headless graphics environment");
        final StringBuilder awtRun = new StringBuilder();
        final StringBuilder glRun = new StringBuilder();
        final List<int[]> awt = runAwt(awtRun);
        final List<int[]> gl = runOpenGl(glRun);

        assertEquals(CAPTURES, awt.size(), () -> "render-awt: " + awtRun);
        assertEquals(CAPTURES, gl.size(), () -> "render-opengl: " + glRun);
        for (int capture = 0; capture < CAPTURES; capture++)
        {
            final int width = width(capture);
            assertEquals(width * height(capture), awt.get(capture).length);
            assertEquals(width * height(capture), gl.get(capture).length);
            int colored = 0;
            int different = 0;
            final List<String> mismatches = new ArrayList<>();
            for (int i = 0; i < awt.get(capture).length; i++)
            {
                final int expected = awt.get(capture)[i];
                final int actual = gl.get(capture)[i];
                colored += expected == 0xFF000000 ? 0 : 1;
                if (difference(expected, actual) > TOLERANCE && !isTie(capture, i % width, i / width))
                {
                    different++;
                    if (mismatches.size() < 10)
                    {
                        mismatches.add(i % width + "," + i / width + ": awt "
                                       + Integer.toHexString(expected) + " gl " + Integer.toHexString(actual));
                    }
                }
            }
            assertEquals(0, different, "Capture " + capture + ": " + mismatches);
            assertTrue(colored > 1000, "Capture " + capture + " almost black: " + colored);
        }
        assertFalse(Arrays.equals(awt.get(TUNED_CAPTURE - 1), awt.get(TUNED_CAPTURE)),
                    "Tuning not shown by render-awt");
        assertFalse(Arrays.equals(gl.get(TUNED_CAPTURE - 1), gl.get(TUNED_CAPTURE)),
                    "Tuning not shown by render-opengl");
        assertFalse(Arrays.equals(gl.get(2), gl.get(PASSES_CAPTURE)), "Second pass not shown by render-opengl");
        for (final List<int[]> captures : List.of(awt, gl))
        {
            assertFalse(Arrays.equals(captures.get(0), captures.get(HQX_CAPTURE)), "HQ2X not shown");
            assertArrayEquals(captures.get(HQX_CAPTURE), captures.get(HQX_CAPTURE + 1), "HQ3X not HQ2X at 2");
            assertFalse(Arrays.equals(captures.get(HQX_CAPTURE + 2), captures.get(HQX_CAPTURE + 3)), "HQ3X at 3");
            assertFalse(Arrays.equals(captures.get(HQX_CAPTURE + 4), captures.get(HQX_CAPTURE + 5)), "HQ3X at 4");
        }
    }

    /**
     * Creates the pixels of an image of a plane: each texel of its own color.
     *
     * @param run The width of its transparent parts in texels, a fifth of its texels; {@code 0} for an opaque image.
     * @return The pixels.
     */
    private static PixelBuffer plane(int run)
    {
        final PixelBuffer pixels = new PixelBuffer(PLANE_WIDTH, PLANE_ROWS);
        for (int i = 0; i < PLANE_WIDTH * PLANE_ROWS; i++)
        {
            final int x = i % PLANE_WIDTH;
            final int y = i / PLANE_WIDTH;
            final boolean transparent = run > 0 && (x / run + y * 2 / run) % 5 == 0;
            pixels.setPixel(x, y, transparent ? 0 : 0xFF000000 | x << 16 | y * 2 << 8 | (x * 7 + y * 13 & 0xFF));
        }
        return pixels;
    }

    /**
     * Presents the frames of the perspective floor on a platform and reads each logical frame through the capture of
     * its renderer: a ceiling of clouds that drifts, a floor, and under it a line scroll that mirrors the floor with
     * a wave, a square of a higher layer drawn over the result (ADR-0256, ADR-0245).
     *
     * @param platform The platform with the renderer attached.
     * @param backend The renderer.
     * @return The frames, one per row of {@link #FLOORS}.
     */
    private static List<int[]> runFloor(Platform platform, RenderBackend backend)
    {
        final ImageCache cache = new ImageCache(new Resources(new MemoryProvider()), backend.getTextureStore());
        final Image ground = cache.add(FLOOR_IMAGE, "test", plane(0));
        final Image clouds = cache.add(CLOUDS_IMAGE, "test", plane(24));
        final PerspectiveLayer floor = new PerspectiveLayer(ground);
        final PerspectiveLayer ceiling = new PerspectiveLayer(clouds);
        ceiling.setOrientation(PerspectiveLayer.Orientation.CEILING);
        ceiling.setDrift(40.0);
        floor.setOffset(0.0, FLOOR_HEIGHT - WATER - PLANE_ROWS);
        final LineScroll water = new LineScroll(FLOOR_HEIGHT);
        final int sky = backend.getTextureStore().create(2, 2, new int[]
        {
            0xFF203060, 0xFF304070, 0xFF6080A0, 0xFF7090B0
        });
        final CommandBuffer commands = new CommandBuffer(FLOOR_WIDTH, FLOOR_HEIGHT, 16);
        final List<int[]> frames = new ArrayList<>();
        final GameLoop[] loop = new GameLoop[1];
        loop[0] = new GameLoop(LoopConfig.DEFAULT, new Log(), step ->
        {
            // Nothing to update: each frame is set from its row.
        }, (alpha, delta) ->
        {
            final double[] values = FLOORS[frames.size()];
            commands.clear();
            commands.add(sky, 0, 0, 2, 2).scale(FLOOR_WIDTH / 2.0F, FLOOR_HEIGHT / 2.0F);
            ceiling.setScale(values[0], values[1]);
            ceiling.setFactor(values[2], 1.0);
            ceiling.update(0.125);
            ceiling.render(commands, values[3], 0.0, FLOOR_WIDTH, FLOOR_HEIGHT);
            floor.setScale(values[0], values[1]);
            floor.setFactor(values[2], 1.0);
            floor.render(commands, values[3], 0.0, FLOOR_WIDTH, FLOOR_HEIGHT);
            water.clear();
            water.mirror(FLOOR_HEIGHT - WATER, FLOOR_HEIGHT, FLOOR_HEIGHT - WATER);
            water.wave(FLOOR_HEIGHT - WATER, FLOOR_HEIGHT, 5.0, 16.0, frames.size() * 3.0, 2);
            water.render(commands, 0);
            commands.add(sky, 0, 0, 1, 1).position(8.0F, FLOOR_HEIGHT - 20.0F).scale(12.0F, 12.0F).layer(1);
            backend.present(commands);
            final int[] frame = new int[FLOOR_WIDTH * FLOOR_HEIGHT];
            backend.capture(FrameSource.LOGICAL, frame);
            frames.add(frame);
            if (frames.size() == FLOORS.length)
            {
                loop[0].stop();
            }
        });
        platform.start(loop[0], loop[0].getInbox());
        return frames;
    }

    /**
     * The plane of the perspective floor, floor and ceiling, and a line scroll show the same pixels on both renderers
     * at the logical size of the showcase games: no pixel differs, at several depths, in both directions, at parts of
     * a pixel and at scrolls of ten million pixels (REQ-FLOOR-002, REQ-FLOOR-003, REQ-RASTER-002, ADR-0256, ADR-0260).
     */
    @Test
    void testPerspectiveFloor()
    {
        PlatformRequirement.require(!GraphicsEnvironment.isHeadless(), "No display: headless graphics environment");
        final DisplayRequest request = new DisplayRequest(ScreenMode.WINDOWED,
                                                          null,
                                                          new WindowSize(FLOOR_WIDTH, FLOOR_HEIGHT),
                                                          ScalingPolicy.INTEGER,
                                                          List.of());
        final AwtPlatform awtPlatform = new AwtPlatform(FLOOR_WIDTH, FLOOR_HEIGHT, request, new Log().getSink());
        final AwtRenderBackend awtBackend = new AwtRenderBackend(awtPlatform);
        awtPlatform.attach(awtBackend);
        final List<int[]> awt = runFloor(awtPlatform, awtBackend);
        final LwjglPlatform glPlatform;
        try
        {
            glPlatform = new LwjglPlatform(FLOOR_WIDTH, FLOOR_HEIGHT, request, new Log().getSink());
        }
        catch (final IllegalStateException exception)
        {
            Assumptions.abort("GLFW cannot start here: " + exception.getMessage());
            return;
        }
        final GlRenderBackend glBackend = new GlRenderBackend(glPlatform, new Resources(new MemoryProvider()));
        glPlatform.attach(glBackend);
        final List<int[]> gl = runFloor(glPlatform, glBackend);

        assertEquals(FLOORS.length, awt.size());
        assertEquals(FLOORS.length, gl.size());
        for (int frame = 0; frame < FLOORS.length; frame++)
        {
            int different = 0;
            final List<String> mismatches = new ArrayList<>();
            for (int i = 0; i < FLOOR_WIDTH * FLOOR_HEIGHT; i++)
            {
                final int expected = awt.get(frame)[i] & 0xFFFFFF;
                final int actual = gl.get(frame)[i] & 0xFFFFFF;
                if (expected != actual)
                {
                    different++;
                    if (mismatches.size() < 10)
                    {
                        mismatches.add(i % FLOOR_WIDTH + "," + i / FLOOR_WIDTH + ": awt "
                                       + Integer.toHexString(expected) + " gl " + Integer.toHexString(actual));
                    }
                }
            }
            assertEquals(0, different, "Frame " + frame + ": " + mismatches);
            assertFalse(Arrays.equals(awt.get(frame), awt.get((frame + 1) % FLOORS.length)), "Frame " + frame);
        }
    }

    /**
     * Draws the panel of the shaders, the meshes and the textures drawn into and that of the shadows, then reads the
     * logical frame.
     *
     * @param platform The platform.
     * @param backend The renderer, attached to it.
     * @return The frame, of {@value #FLOOR_WIDTH} by {@value #FLOOR_HEIGHT} pixels.
     */
    private static int[] runMaterials(Platform platform, RenderBackend backend)
    {
        final CommandBuffer commands = new CommandBuffer(FLOOR_WIDTH, FLOOR_HEIGHT, 16);
        final int[] frame = new int[FLOOR_WIDTH * FLOOR_HEIGHT];
        final GameLoop[] loop = new GameLoop[1];
        final MaterialPanel panel = new MaterialPanel(backend);
        final ShadowPanel shadows = new ShadowPanel(backend);
        loop[0] = new GameLoop(LoopConfig.DEFAULT, new Log(), step ->
        {
            // Nothing to update: the frame is fixed.
        }, (alpha, delta) ->
        {
            commands.clear();
            panel.render(commands, BARS, BARS);
            shadows.render(commands, BARS, SHADOWS);
            backend.present(commands);
            backend.capture(FrameSource.LOGICAL, frame);
            loop[0].stop();
        });
        platform.start(loop[0], loop[0].getInbox());
        return frame;
    }

    /**
     * A shader with a second texture and a parameter, a bent mesh with colored vertices, a texture drawn into and a sharp
     * and a soft shadow look the same on both renderers, within the tolerance (ADR-0581, ADR-0582, ADR-0583, ADR-0603,
     * REQ-SPRITE-020 to REQ-SPRITE-023).
     */
    @Test
    void testMaterials()
    {
        PlatformRequirement.require(!GraphicsEnvironment.isHeadless(), "No display: headless graphics environment");
        final DisplayRequest request = new DisplayRequest(ScreenMode.WINDOWED,
                                                          null,
                                                          new WindowSize(FLOOR_WIDTH, FLOOR_HEIGHT),
                                                          ScalingPolicy.INTEGER,
                                                          List.of());
        final AwtPlatform awtPlatform = new AwtPlatform(FLOOR_WIDTH, FLOOR_HEIGHT, request, new Log().getSink());
        final AwtRenderBackend awtBackend = new AwtRenderBackend(awtPlatform);
        awtPlatform.attach(awtBackend);
        final int[] awt = runMaterials(awtPlatform, awtBackend);
        final LwjglPlatform glPlatform;
        try
        {
            glPlatform = new LwjglPlatform(FLOOR_WIDTH, FLOOR_HEIGHT, request, new Log().getSink());
        }
        catch (final IllegalStateException exception)
        {
            Assumptions.abort("GLFW cannot start here: " + exception.getMessage());
            return;
        }
        final GlRenderBackend glBackend = new GlRenderBackend(glPlatform, DissolveShader.createResources());
        glPlatform.attach(glBackend);
        final int[] gl = runMaterials(glPlatform, glBackend);
        assertEquals("", MaterialPanel.check(awt, FLOOR_WIDTH, BARS, BARS));
        assertEquals("", MaterialPanel.check(gl, FLOOR_WIDTH, BARS, BARS));
        assertEquals("", ShadowPanel.check(awt, FLOOR_WIDTH, BARS, SHADOWS));
        assertEquals("", ShadowPanel.check(gl, FLOOR_WIDTH, BARS, SHADOWS));
        final List<String> mismatches = new ArrayList<>();
        for (int i = 0; i < awt.length; i++)
        {
            if (difference(awt[i], gl[i]) > TOLERANCE)
            {
                mismatches.add(i % FLOOR_WIDTH + "," + i / FLOOR_WIDTH + ": awt " + Integer.toHexString(awt[i]) + " gl "
                               + Integer.toHexString(gl[i]));
            }
        }
        assertEquals(List.of(), mismatches);
    }

    /**
     * Draws smooth pictures, then reads the logical frame: a drawing under a zoom of 0.75, enlarged, reduced, turned,
     * and a part of it mirrored, with a tint.
     *
     * @param platform The platform.
     * @param backend The renderer, attached to it.
     * @return The frame, of {@value #FLOOR_WIDTH} by {@value #FLOOR_HEIGHT} pixels.
     */
    private static int[] runSmooth(Platform platform, RenderBackend backend)
    {
        final CommandBuffer commands = new CommandBuffer(FLOOR_WIDTH, FLOOR_HEIGHT, 16);
        final int[] frame = new int[FLOOR_WIDTH * FLOOR_HEIGHT];
        final GameLoop[] loop = new GameLoop[1];
        final SmoothTextureExample example = new SmoothTextureExample(backend.getTextureStore());
        final SmoothPanel panel = new SmoothPanel(backend);
        final int size = SmoothTextureExample.SIZE;
        final int smooth = example.getSmooth();
        loop[0] = new GameLoop(LoopConfig.DEFAULT, new Log(), step ->
        {
            // Nothing to update: the frame is fixed.
        }, (alpha, delta) ->
        {
            commands.clear();
            commands.setViewport(new Viewport(0, 0, FLOOR_WIDTH, FLOOR_HEIGHT, 0.75F));
            commands.add(smooth, 0, 0, size, size).position(SmoothTextureExample.SPACING, 0.0F);
            commands.resetViewport();
            commands.add(smooth, 0, 0, size, size).position(230.0F, 0.0F).scale(1.75F, 1.75F);
            commands.add(smooth, 0, 0, size, size).position(10.0F, 110.0F).scale(0.5F, 0.5F);
            commands.add(smooth, 0, 0, size, size).position(90.0F, 110.0F).scale(0.25F, 0.25F).alpha(0.5F);
            commands.add(smooth, 32, 32, 64, 64).position(100.0F, 260.0F).rotation(30.0F).pivot(0.5F, 0.5F);
            commands.add(smooth, 32, 32, 64, 64).position(600.0F, 240.0F).scale(-3.0F, 1.5F).tint(0xFFFF8040);
            panel.render(commands, BARS, BARS);
            backend.present(commands);
            backend.capture(FrameSource.LOGICAL, frame);
            loop[0].stop();
        });
        platform.start(loop[0], loop[0].getInbox());
        return frame;
    }

    /**
     * A smooth texture looks the same on both renderers, each mixing and reducing with its own precision: within
     * {@value #SMOOTH_TOLERANCE} per channel but on the sides of a turned picture (ADR-0643, REQ-SPRITE-025).
     */
    @Test
    void testSmooth()
    {
        PlatformRequirement.require(!GraphicsEnvironment.isHeadless(), "No display: headless graphics environment");
        final DisplayRequest request = new DisplayRequest(ScreenMode.WINDOWED,
                                                          null,
                                                          new WindowSize(FLOOR_WIDTH, FLOOR_HEIGHT),
                                                          ScalingPolicy.INTEGER,
                                                          List.of());
        final AwtPlatform awtPlatform = new AwtPlatform(FLOOR_WIDTH, FLOOR_HEIGHT, request, new Log().getSink());
        final AwtRenderBackend awtBackend = new AwtRenderBackend(awtPlatform);
        awtPlatform.attach(awtBackend);
        final int[] awt = runSmooth(awtPlatform, awtBackend);
        final LwjglPlatform glPlatform;
        try
        {
            glPlatform = new LwjglPlatform(FLOOR_WIDTH, FLOOR_HEIGHT, request, new Log().getSink());
        }
        catch (final IllegalStateException exception)
        {
            Assumptions.abort("GLFW cannot start here: " + exception.getMessage());
            return;
        }
        final GlRenderBackend glBackend = new GlRenderBackend(glPlatform, new Resources(new MemoryProvider()));
        glPlatform.attach(glBackend);
        final int[] gl = runSmooth(glPlatform, glBackend);
        assertEquals("", SmoothPanel.check(awt, FLOOR_WIDTH, BARS, BARS));
        assertEquals("", SmoothPanel.check(gl, FLOOR_WIDTH, BARS, BARS));
        final List<String> mismatches = new ArrayList<>();
        for (int i = 0; i < awt.length; i++)
        {
            if (difference(awt[i], gl[i]) > SMOOTH_TOLERANCE)
            {
                mismatches.add(i % FLOOR_WIDTH + "," + i / FLOOR_WIDTH + ": awt " + Integer.toHexString(awt[i]) + " gl "
                               + Integer.toHexString(gl[i]));
            }
        }
        assertEquals(List.of(), mismatches);
    }

    /**
     * Tells whether every pixel of a capture is opaque black: a window not shown yet.
     *
     * @param image The capture.
     * @return {@code true} if black.
     */
    private static boolean isBlack(int[] image)
    {
        for (int i = 0; i < image.length; i++)
        {
            if (image[i] != 0xFF000000)
            {
                return false;
            }
        }
        return true;
    }

    /**
     * State of a run: a capture is kept once the surface has its size, {@value #PERIOD} frames after the request, and
     * when two consecutive captures are the same and not black (a request is applied at a frame boundary, and the
     * surface takes its size from the window once the window system reports it).
     */
    private static final class Session
    {
        /** Platform of the run. */
        private final Platform platform;
        /** Renderer of the run. */
        private final RenderBackend backend;
        /** Captures kept. */
        private final List<int[]> captures = new ArrayList<>();
        /** Loop of the run, stopped at the end. */
        private GameLoop loop;
        /** Previous capture of the current request, {@code null} if none. */
        private int[] previous;
        /** Frames since the current request. */
        private int frames;
        /** Frames of the run. */
        private int total;
        /** Last surface width seen. */
        private int lastWidth;
        /** Last surface height seen. */
        private int lastHeight;

        /**
         * Creates the state.
         *
         * @param platform The platform of the run.
         * @param backend The renderer of the run.
         */
        Session(Platform platform, RenderBackend backend)
        {
            this.platform = platform;
            this.backend = backend;
        }

        /**
         * Called after each present, on the runtime thread.
         */
        void onFrame()
        {
            frames++;
            total++;
            lastWidth = platform.getSurfaceWidth();
            lastHeight = platform.getSurfaceHeight();
            final int index = captures.size();
            final boolean sized = lastWidth == width(index) && lastHeight == height(index);
            if (sized && frames >= PERIOD)
            {
                final int[] image = new int[lastWidth * lastHeight];
                backend.capture(FrameSource.SURFACE, image);
                if (Arrays.equals(image, previous) && !isBlack(image))
                {
                    captures.add(image);
                    previous = null;
                    frames = 0;
                    if (captures.size() == TUNED_CAPTURE)
                    {
                        tune(backend);
                    }
                    else if (captures.size() < CAPTURES)
                    {
                        platform.apply(next(captures.size() - 1));
                    }
                }
                else
                {
                    previous = image;
                }
            }
            if (captures.size() == CAPTURES || total >= MAX_FRAMES)
            {
                loop.stop();
            }
        }
    }
}
