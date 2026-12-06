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

import java.awt.BufferCapabilities;
import java.awt.Canvas;
import java.awt.Graphics;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsEnvironment;
import java.awt.image.BufferStrategy;
import java.awt.image.BufferedImage;
import java.awt.image.VolatileImage;
import java.io.IOException;
import java.io.OutputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.lwjgl.opengl.GL11C;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.WindowSize;
import com.b3dgs.lionengine.platform.awt.AwtPlatform;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.platform.lwjgl.LwjglPlatform;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.CpuFilter;
import com.b3dgs.lionengine.render.CustomFilter;
import com.b3dgs.lionengine.render.FilterKind;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.FilterPass;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.PassScale;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * The two desktop renderers draw the same pixels: the same commands presented by {@code render-awt} in an AWT window
 * and by {@code render-opengl} on the OpenGL 2.1 context of the LWJGL platform, compared pixel by pixel over the whole
 * window within 2 units per channel (platform test, REQ-FE-002, REQ-SPRITE-010, REQ-SPRITE-014, REQ-SPRITE-015,
 * REQ-FILTER-001, REQ-FILTER-002, REQ-FILTER-003, REQ-FILTER-004, REQ-FILTER-005, REQ-FILTER-007, ADR-0114, ADR-0124,
 * ADR-0127, ADR-0131, ADR-0135, ADR-0144, ADR-0169, ADR-0196, ADR-0197).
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
 * each, ADR-0169).
 * </p>
 *
 * <p>
 * Neither frame is read from the screen. {@code render-awt} presents on a {@link RecordingCanvas}, whose buffer
 * strategy, a {@link FrameRecorder}, draws into an accelerated image of the graphics configuration of the AWT window,
 * with the Java2D pipeline of the screen (XRender under Xvfb), and keeps each frame shown; the OpenGL frame is read
 * from its back buffer before it is shown. A screen capture depended on the window system: under Xvfb without a window
 * manager, AWT could report the canvas at the origin of the screen, every capture was then black, and each
 * {@code Robot.waitForIdle} took up to seconds, so a run made no capture, or ran for minutes.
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
    /** Bars around the frame at the scales 3 and 4, on each axis. */
    private static final int BARS = 8;
    /** Largest difference allowed per channel. */
    private static final int TOLERANCE = 2;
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
        return scale == 2 ? SURFACE_WIDTH : scale * WIDTH + BARS;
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
        return scale == 2 ? SURFACE_HEIGHT : scale * HEIGHT + BARS;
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
            public ResourceKey getFragmentShader()
            {
                return null;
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
        shapes.layer(1).color(0xC0FF00FF).fillRectangle(commands, 22.0F, 54.0F, 6.0F, 5.0F);
        shapes.color(0xFF00FFFF).width(1.5F).rectangle(commands, 30.25F, 53.4F, 9.5F, 9.2F);
        shapes.color(0xFFFFFF00).fillCircle(commands, 46.0F, 58.3F, 4.6F);
        shapes.color(0x8000FF80).circle(commands, 56.5F, 58.0F, 5.0F);
        shapes.color(0xFFFF4040).line(commands, 1.3F, 62.2F, 19.1F, 54.7F);
        shapes.width(1.0F).line(commands, 24.5F, 14.0F, 24.5F, 36.0F);
        shapes.line(commands, 60.6F, 20.2F, 90.1F, 26.7F);
    }

    /**
     * Runs a platform on the calling thread until the captures are made, or {@value #MAX_FRAMES} frames.
     *
     * @param platform The platform with the renderer attached.
     * @param backend The renderer.
     * @param capture The capture of the presented frame, called after each present.
     * @param diagnosis Receives the frames run and the last surface size seen, for the message of a failed assertion.
     * @return The captures, ARGB from the top-left corner.
     */
    private static List<int[]> run(Platform platform,
                                   RenderBackend backend,
                                   Capture capture,
                                   StringBuilder diagnosis)
    {
        try (Shapes shapes = new Shapes(backend.getTextureStore()))
        {
            final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 16);
            fill(backend.getTextureStore(), shapes, commands);
            final Session session = new Session(platform, backend, capture);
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
     * Presents with {@code render-awt} on the platform of an AWT window and reads each frame where the renderer draws it.
     *
     * @param diagnosis Receives the diagnosis of the run.
     * @return The captures.
     */
    private static List<int[]> runAwt(StringBuilder diagnosis)
    {
        final AwtPlatform platform = new AwtPlatform(WIDTH, HEIGHT, request(List.of()), new Log().getSink());
        final FrameRecorder recorder = new FrameRecorder(platform);
        final AwtRenderBackend backend = new AwtRenderBackend(withCanvas(platform, new RecordingCanvas(recorder)));
        backend.register(rows());
        backend.register(passes());
        platform.attach(backend);
        return run(platform, backend, recorder::read, diagnosis);
    }

    /**
     * Returns a view of a platform whose {@link AwtSurface} capability gives another canvas; every other call goes to
     * the platform.
     *
     * @param platform The platform.
     * @param canvas The canvas of the surface.
     * @return The view.
     */
    private static Platform withCanvas(Platform platform, Canvas canvas)
    {
        final AwtSurface surface = () -> canvas;
        return (Platform) Proxy.newProxyInstance(Platform.class.getClassLoader(), new Class<?>[]
        {
            Platform.class
        }, (proxy, method, arguments) ->
        {
            if ("getCapability".equals(method.getName()) && AwtSurface.class.equals(arguments[0]))
            {
                return surface;
            }
            try
            {
                return method.invoke(platform, arguments);
            }
            catch (final InvocationTargetException exception)
            {
                throw exception.getCause();
            }
        });
    }

    /**
     * Presents with {@code render-opengl} on the LWJGL platform and reads the back buffer before it is shown.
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
        backend.register(rows());
        backend.register(passes());
        platform.attach(backend);
        final ByteBuffer pixels = ByteBuffer.allocateDirect(width(CAPTURES - 1) * height(CAPTURES - 1) * 4)
                                            .order(ByteOrder.nativeOrder());
        return run(platform, backend, (width, height) ->
        {
            GL11C.glReadPixels(0, 0, width, height, GL11C.GL_RGBA, GL11C.GL_UNSIGNED_BYTE, pixels);
            final int[] argb = new int[width * height];
            for (int y = 0; y < height; y++)
            {
                for (int x = 0; x < width; x++)
                {
                    final int index = ((height - 1 - y) * width + x) * 4;
                    argb[y * width + x] = 0xFF000000
                                                  | (pixels.get(index) & 0xFF) << 16
                                                  | (pixels.get(index + 1) & 0xFF) << 8
                                                  | pixels.get(index + 2) & 0xFF;
                }
            }
            return argb;
        }, diagnosis);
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
        return capture == HQX_CAPTURE + 2 && ((x - BARS / 2) % 3 == 1 || (y - BARS / 2) % 3 == 1);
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
        /** Capture of the presented frame. */
        private final Capture capture;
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
         * @param capture The capture of the presented frame.
         */
        Session(Platform platform, RenderBackend backend, Capture capture)
        {
            this.platform = platform;
            this.backend = backend;
            this.capture = capture;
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
                final int[] image = capture.read(lastWidth, lastHeight);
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

    /**
     * Buffer strategy given to {@code render-awt} instead of the one of the AWT window: it draws into an accelerated
     * image of the graphics configuration of the window, of the surface size, the kind of image the buffer strategy of
     * the window draws into, and keeps a copy of each frame shown. Thread: the runtime thread, once the window is open.
     */
    private static final class FrameRecorder extends BufferStrategy
    {
        /** Platform of the window, for its canvas and its surface size. */
        private final Platform platform;
        /** Image drawn into, {@code null} before the first frame. */
        private VolatileImage buffer;
        /** Copy of the last frame shown, {@code null} before the first one. */
        private BufferedImage shown;

        /**
         * Creates the recorder.
         *
         * @param platform The platform of the window, with the {@link AwtSurface} capability.
         */
        FrameRecorder(Platform platform)
        {
            super();
            this.platform = platform;
        }

        /**
         * Reads the last frame shown.
         *
         * @param width The surface width.
         * @param height The surface height.
         * @return The pixels of the surface, ARGB from the top-left corner.
         */
        int[] read(int width, int height)
        {
            return shown.getRGB(0, 0, width, height, null, 0, width);
        }

        /**
         * Returns the graphics configuration of the window canvas.
         *
         * @return The configuration the window is drawn with.
         */
        private GraphicsConfiguration getConfiguration()
        {
            return platform.getCapability(AwtSurface.class).getCanvas().getGraphicsConfiguration();
        }

        @Override
        public BufferCapabilities getCapabilities()
        {
            return getConfiguration().getBufferCapabilities();
        }

        @Override
        public Graphics getDrawGraphics()
        {
            final GraphicsConfiguration configuration = getConfiguration();
            final int width = platform.getSurfaceWidth();
            final int height = platform.getSurfaceHeight();
            if (buffer == null
                || buffer.getWidth() != width
                || buffer.getHeight() != height
                || buffer.validate(configuration) == VolatileImage.IMAGE_INCOMPATIBLE)
            {
                buffer = configuration.createCompatibleVolatileImage(width, height);
            }
            return buffer.createGraphics();
        }

        @Override
        public boolean contentsLost()
        {
            return buffer.contentsLost();
        }

        @Override
        public boolean contentsRestored()
        {
            return false;
        }

        @Override
        public void show()
        {
            shown = buffer.getSnapshot();
        }
    }

    /**
     * Canvas handed to {@code render-awt}, never shown: its buffer strategy is a {@link FrameRecorder}. Not meant to be
     * serialized: no {@code serialVersionUID} is declared (Sonar S4926).
     */
    @SuppressWarnings("serial")
    private static final class RecordingCanvas extends Canvas
    {
        /** Buffer strategy of the canvas. */
        private final transient BufferStrategy strategy;

        /**
         * Creates the canvas.
         *
         * @param strategy The buffer strategy of the canvas.
         */
        RecordingCanvas(BufferStrategy strategy)
        {
            super();
            this.strategy = strategy;
        }

        @Override
        public BufferStrategy getBufferStrategy()
        {
            return strategy;
        }
    }

    /**
     * Capture of the presented frame.
     */
    @FunctionalInterface
    private interface Capture
    {
        /**
         * Reads the frame.
         *
         * @param width The surface width.
         * @param height The surface height.
         * @return The pixels, ARGB from the top-left corner, rows of the surface width.
         */
        int[] read(int width, int height);
    }
}
