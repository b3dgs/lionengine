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
package com.b3dgs.lionengine.platform.lwjgl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11C;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.LoopDriver;
import com.b3dgs.lionengine.ManualLoopDriver;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.WindowSize;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.CpuFilter;
import com.b3dgs.lionengine.render.CustomFilter;
import com.b3dgs.lionengine.render.FilterKind;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.render.opengl.GlContext;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The {@code render-opengl} renderer on the OpenGL 2.1 context of a real GLFW window, through the desktop binding: the
 * pixels of the presented frame are read back from the back buffer before it is shown (platform test, REQ-FE-002,
 * REQ-FILTER-002, REQ-FILTER-003, REQ-FILTER-005, ADR-0124, ADR-0127, ADR-0131).
 */
@Tag(LwjglFixtures.PLATFORM)
final class LwjglRenderWindowTest
{
    /** Logical frame width. */
    private static final int WIDTH = 64;
    /** Logical frame height. */
    private static final int HEIGHT = 48;
    /** Surface width: the logical frame at a scale of 2. */
    private static final int SURFACE_WIDTH = WIDTH * 2;
    /** Surface height: the logical frame at a scale of 2. */
    private static final int SURFACE_HEIGHT = HEIGHT * 2;
    /** Bytes per pixel read back. */
    private static final int RGBA = 4;
    /** Opaque red. */
    private static final int RED = 0xFFFF0000;
    /** Opaque green. */
    private static final int GREEN = 0xFF00FF00;
    /** Opaque blue. */
    private static final int BLUE = 0xFF0000FF;
    /** Opaque white. */
    private static final int WHITE = 0xFFFFFFFF;
    /** Opaque black. */
    private static final int BLACK = 0xFF000000;
    /** Largest difference allowed per channel between the driver and the expected color. */
    private static final int TOLERANCE = 2;
    /** Filter inverting the colors. */
    private static final OutputFilter INVERT = new OutputFilter("test:invert", FilterKind.POST);
    /** Shader of {@link #INVERT}, in the subset of GLSL ES 1.00 and GLSL 1.20. */
    private static final ResourceKey INVERT_SHADER = new ResourceKey("shaders/invert.frag");

    /**
     * Skips the test where GLFW cannot start.
     */
    @BeforeAll
    static void requireDisplay()
    {
        final String failure = LwjglFixtures.getDisplayFailure();
        assumeTrue(failure.isEmpty(), failure);
    }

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
     * Creates the resources holding the shader of {@link #INVERT}.
     *
     * @return The resources.
     */
    private static Resources resources()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(INVERT_SHADER, """
                                    uniform sampler2D u_source;
                                    varying vec2 v_texCoord;
                                    void main()
                                    {
                                        gl_FragColor = vec4(1.0 - texture2D(u_source, v_texCoord).rgb, 1.0);
                                    }
                                    """.getBytes(StandardCharsets.UTF_8));
        return new Resources(provider);
    }

    /**
     * Creates the filter inverting the colors, with a fragment shader only.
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
                return null;
            }
        };
    }

    /**
     * Returns the color of a pixel read back.
     *
     * @param pixels The pixels, rows from the bottom.
     * @param x The x in device pixels from the left.
     * @param y The y in device pixels from the top.
     * @return The color, opaque ARGB.
     */
    private static int color(ByteBuffer pixels, int x, int y)
    {
        final int index = ((SURFACE_HEIGHT - 1 - y) * SURFACE_WIDTH + x) * RGBA;
        return 0xFF000000
               | (pixels.get(index) & 0xFF) << 16
               | (pixels.get(index + 1) & 0xFF) << 8
               | pixels.get(index + 2) & 0xFF;
    }

    /**
     * Checks that a pixel has a color within the tolerance on each channel.
     *
     * @param expected The expected color.
     * @param pixels The pixels.
     * @param x The x in device pixels.
     * @param y The y in device pixels.
     */
    private static void assertColor(int expected, ByteBuffer pixels, int x, int y)
    {
        final int actual = color(pixels, x, y);
        for (int shift = 0; shift < 24; shift += 8)
        {
            final int difference = Math.abs((expected >> shift & 0xFF) - (actual >> shift & 0xFF));
            assertTrue(difference <= TOLERANCE,
                       () -> Integer.toHexString(actual) + " instead of " + Integer.toHexString(expected) + " at " + x
                             + "," + y);
        }
    }

    /**
     * The entries are drawn as by the AWT renderer, scaled by 2 into the window: the four texels of a texture, a tinted
     * and faded square over the black frame, a clipped entry; then bilinear filtering and a custom post filter with a
     * shader compiled as GLSL 1.20.
     */
    @Test
    void testPixels()
    {
        final LwjglPlatform platform = new LwjglPlatform(WIDTH,
                                                         HEIGHT,
                                                         request(List.of()),
                                                         LwjglFixtures.SINK,
                                                         new LwjglGlfw(),
                                                         true);
        try
        {
            final GlRenderBackend backend = new GlRenderBackend(platform, resources());
            backend.register(invert());
            platform.attach(backend);
            final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 4);
            final int quad = backend.getTextureStore().create(2, 2, new int[]
            {
                RED, GREEN, BLUE, WHITE
            });
            final int white = backend.getTextureStore().create(1, 1, new int[]
            {
                WHITE
            });
            commands.add(quad, 0, 0, 2, 2).position(10.0F, 10.0F);
            commands.add(white, 0, 0, 1, 1).position(30.0F, 10.0F).scale(4.0F, 4.0F).tint(GREEN).alpha(0.5F);
            commands.setViewport(new Viewport(0, 30, 8, 8));
            commands.add(white, 0, 0, 1, 1).position(6.0F, 6.0F).scale(4.0F, 4.0F);
            final ByteBuffer pixels = ByteBuffer.allocateDirect(SURFACE_WIDTH * SURFACE_HEIGHT * RGBA)
                                                .order(ByteOrder.nativeOrder());
            final GlContext context = platform.getCapability(GlContext.class);
            final RenderDriver driver = new RenderDriver(() ->
            {
                backend.present(commands);
                GL11C.glReadPixels(0,
                                   0,
                                   SURFACE_WIDTH,
                                   SURFACE_HEIGHT,
                                   GL11C.GL_RGBA,
                                   GL11C.GL_UNSIGNED_BYTE,
                                   pixels);
            });
            platform.start(driver, driver.inbox);

            assertEquals(LwjglContext.GENERATION, context.getGeneration());
            assertEquals(LwjglContext.SHADING_LANGUAGE, context.getShadingLanguageVersion());
            platform.iterate();
            assertEquals(SURFACE_WIDTH, platform.getSurfaceWidth());
            assertEquals(SURFACE_HEIGHT, platform.getSurfaceHeight());
            assertColor(RED, pixels, 20, 20);
            assertColor(GREEN, pixels, 23, 21);
            assertColor(BLUE, pixels, 21, 23);
            assertColor(WHITE, pixels, 22, 22);
            assertColor(BLACK, pixels, 19, 20);
            assertColor(BLACK, pixels, 24, 20);
            assertColor(0xFF008000, pixels, 61, 21);
            assertColor(WHITE, pixels, 14, 74);
            assertColor(BLACK, pixels, 16, 74);
            assertColor(BLACK, pixels, 14, 76);

            platform.apply(request(List.of(OutputFilter.BILINEAR)));
            platform.iterate();
            final int edge = color(pixels, 19, 21) >> 16 & 0xFF;
            assertTrue(edge > 0x20 && edge < 0xA0, () -> Integer.toHexString(edge));

            platform.apply(request(List.of(OutputFilter.NONE, INVERT)));
            platform.iterate();
            assertEquals(List.of(INVERT), platform.getEffectiveResult().effective().filters());
            assertColor(WHITE, pixels, 0, 0);
            assertColor(0xFF00FFFF, pixels, 20, 20);
        }
        finally
        {
            platform.close();
        }
    }

    /**
     * The standard CRT compiled as GLSL 1.20 on the real context: on a white frame presented at a scale of 2, the upper
     * device row of a logical row is bright and the lower one darker by the scanline, the corners are black (curvature)
     * and darkened toward the edges (vignette) (ADR-0127).
     */
    @Test
    void testCrt()
    {
        final LwjglPlatform platform = new LwjglPlatform(WIDTH,
                                                         HEIGHT,
                                                         request(List.of(OutputFilter.CRT)),
                                                         LwjglFixtures.SINK,
                                                         new LwjglGlfw(),
                                                         true);
        try
        {
            final GlRenderBackend backend = new GlRenderBackend(platform, resources());
            platform.attach(backend);
            assertEquals(List.of(OutputFilter.CRT), platform.getEffectiveResult().effective().filters());
            final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
            final int white = backend.getTextureStore().create(1, 1, new int[]
            {
                WHITE
            });
            commands.add(white, 0, 0, 1, 1).scale(WIDTH, HEIGHT);
            final ByteBuffer pixels = ByteBuffer.allocateDirect(SURFACE_WIDTH * SURFACE_HEIGHT * RGBA)
                                                .order(ByteOrder.nativeOrder());
            final RenderDriver driver = new RenderDriver(() ->
            {
                backend.present(commands);
                GL11C.glReadPixels(0,
                                   0,
                                   SURFACE_WIDTH,
                                   SURFACE_HEIGHT,
                                   GL11C.GL_RGBA,
                                   GL11C.GL_UNSIGNED_BYTE,
                                   pixels);
            });
            platform.start(driver, driver.inbox);
            platform.iterate();

            assertColor(WHITE, pixels, SURFACE_WIDTH / 2, SURFACE_HEIGHT / 2);
            assertColor(0xFFB2B2B2, pixels, SURFACE_WIDTH / 2, SURFACE_HEIGHT / 2 + 1);
            assertColor(BLACK, pixels, 0, 0);
            assertColor(BLACK, pixels, SURFACE_WIDTH - 1, SURFACE_HEIGHT - 1);
            final int edge = color(pixels, 0, SURFACE_HEIGHT / 2) & 0xFF;
            assertTrue(edge > 0xD0 && edge < 0xF8, () -> Integer.toHexString(edge));
        }
        finally
        {
            platform.close();
        }
    }

    /**
     * Computes the golden pixel of the tuned CRT on a uniform color, in double precision from the formulas of ADR-0127
     * and ADR-0131, the surface being the presented frame at a scale of 2.
     *
     * @param color The uniform color of the logical frame.
     * @param x The x in device pixels from the left.
     * @param y The y in device pixels from the top.
     * @param parameters The scanline, mask, curvature and vignette.
     * @return The color, opaque ARGB; {@code 0} for a pixel whose curved coordinate is within {@code 1e-4} of the edge
     *         of the screen, which float and double may put on either side.
     */
    private static int golden(int color, int x, int y, float[] parameters)
    {
        final double cx = (x + 0.5) / SURFACE_WIDTH * 2.0 - 1.0;
        final double cy = (SURFACE_HEIGHT - y - 0.5) / SURFACE_HEIGHT * 2.0 - 1.0;
        final double curvedX = cx * (1.0 + parameters[2] * cy * cy);
        final double curvedY = cy * (1.0 + parameters[2] * cx * cx);
        final double u = curvedX * 0.5 + 0.5;
        final double v = curvedY * 0.5 + 0.5;
        final double marginU = Math.min(Math.abs(u), Math.abs(1.0 - u));
        final double marginV = Math.min(Math.abs(v), Math.abs(1.0 - v));
        if (Math.min(marginU, marginV) < 1.0E-4)
        {
            return 0;
        }
        if (u < 0.0 || u > 1.0 || v < 0.0 || v > 1.0)
        {
            return BLACK;
        }
        final double position = (1.0 - v) * HEIGHT;
        final double row = position - Math.floor(position);
        final double scan = 1.0 - parameters[0] * (0.5 - 0.5 * Math.sin(2.0 * Math.PI * row));
        final double shade = 1.0 - parameters[3] * 0.5 * (curvedX * curvedX + curvedY * curvedY);
        int golden = BLACK;
        for (int channel = 0; channel < 3; channel++)
        {
            final int shift = 16 - 8 * channel;
            final double grille = x % 3 == channel ? 1.0 : 1.0 - parameters[1];
            golden |= (int) Math.round((color >> shift & 0xFF) * scan * shade * grille) << shift;
        }
        return golden;
    }

    /**
     * The standard CRT tuned by its parameters, compiled as GLSL 1.20 on the real context: every pixel read back from a
     * uniform frame presented at a scale of 2 is the golden image computed from the formulas, within the tolerance,
     * the aperture grille and the stronger curvature included (ADR-0131, REQ-FILTER-005).
     */
    @Test
    void testCrtParameters()
    {
        final float[] parameters =
        {
            0.6F, 0.5F, 0.12F, 0.4F
        };
        final int color = 0xFFE0A060;
        final LwjglPlatform platform = new LwjglPlatform(WIDTH,
                                                         HEIGHT,
                                                         request(List.of(OutputFilter.CRT)),
                                                         LwjglFixtures.SINK,
                                                         new LwjglGlfw(),
                                                         true);
        try
        {
            final GlRenderBackend backend = new GlRenderBackend(platform, resources());
            platform.attach(backend);
            final List<FilterParameter> crt = backend.getParameters(OutputFilter.CRT);
            for (int i = 0; i < parameters.length; i++)
            {
                backend.setParameter(OutputFilter.CRT, crt.get(i).name(), parameters[i]);
            }
            final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
            final int texture = backend.getTextureStore().create(1, 1, new int[]
            {
                color
            });
            commands.add(texture, 0, 0, 1, 1).scale(WIDTH, HEIGHT);
            final ByteBuffer pixels = ByteBuffer.allocateDirect(SURFACE_WIDTH * SURFACE_HEIGHT * RGBA)
                                                .order(ByteOrder.nativeOrder());
            final RenderDriver driver = new RenderDriver(() ->
            {
                backend.present(commands);
                GL11C.glReadPixels(0,
                                   0,
                                   SURFACE_WIDTH,
                                   SURFACE_HEIGHT,
                                   GL11C.GL_RGBA,
                                   GL11C.GL_UNSIGNED_BYTE,
                                   pixels);
            });
            platform.start(driver, driver.inbox);
            platform.iterate();

            int checked = 0;
            for (int y = 0; y < SURFACE_HEIGHT; y++)
            {
                for (int x = 0; x < SURFACE_WIDTH; x++)
                {
                    final int golden = golden(color, x, y, parameters);
                    if (golden != 0)
                    {
                        assertColor(golden, pixels, x, y);
                        checked++;
                    }
                }
            }
            final int count = checked;
            assertTrue(count > SURFACE_WIDTH * SURFACE_HEIGHT - SURFACE_WIDTH, () -> "Pixels checked: " + count);
        }
        finally
        {
            platform.close();
        }
    }

    /**
     * The loop runs on the starting thread, paced, until the window is closed; the window, its context and GLFW are
     * closed when {@code start} returns, so a new platform can start.
     */
    @Test
    void testRunUntilClosed()
    {
        final LwjglPlatform platform = new LwjglPlatform(WIDTH,
                                                         HEIGHT,
                                                         request(List.of()),
                                                         LwjglFixtures.SINK,
                                                         new LwjglGlfw(),
                                                         false);
        final GlContext context = platform.getCapability(GlContext.class);
        final AtomicInteger frames = new AtomicInteger();
        final AtomicInteger generation = new AtomicInteger();
        final RenderDriver driver = new RenderDriver(() ->
        {
            generation.set(context.getGeneration());
            if (frames.incrementAndGet() == 3)
            {
                GLFW.glfwSetWindowShouldClose(platform.getWindow().getHandle(), true);
            }
        });

        platform.start(driver, driver.inbox);

        assertEquals(4, frames.get());
        assertEquals(LwjglContext.GENERATION, generation.get());
        assertEquals(0, context.getGeneration());
        assertEquals(0L, platform.getWindow().getHandle());
        assertEquals("", LwjglFixtures.getDisplayFailure());
    }

    /**
     * One LWJGL platform runs at a time: GLFW is a library of the process.
     */
    @Test
    void testOnePlatformAtATime()
    {
        final LwjglPlatform platform = new LwjglPlatform(WIDTH,
                                                         HEIGHT,
                                                         request(List.of()),
                                                         LwjglFixtures.SINK,
                                                         new LwjglGlfw(),
                                                         true);
        try
        {
            final RenderDriver driver = new RenderDriver(() ->
            {
                // Nothing drawn.
            });
            platform.start(driver, driver.inbox);
            final DisplayRequest request = request(List.of());

            final IllegalStateException exception = assertThrows(IllegalStateException.class,
                                                                 () -> new LwjglPlatform(WIDTH,
                                                                                         HEIGHT,
                                                                                         request,
                                                                                         LwjglFixtures.SINK));
            assertTrue(exception.getMessage().contains("one LWJGL platform at a time"), exception::getMessage);
            assertSame(platform.getCapability(GlContext.class), platform.getCapability(GlContext.class));
        }
        finally
        {
            platform.close();
        }
    }

    /**
     * Loop driver that delivers the inbox, then runs the frame action, as the game loop renders.
     */
    private static final class RenderDriver implements LoopDriver
    {
        /** Inbox handed to the platform. */
        private final InboxSpy inbox = new InboxSpy();
        /** Recorded control requests. */
        private final ManualLoopDriver manual = new ManualLoopDriver();
        /** Action of each frame. */
        private final Runnable render;

        /**
         * Creates the driver.
         *
         * @param render The action of each frame.
         */
        RenderDriver(Runnable render)
        {
            this.render = render;
        }

        @Override
        public void iterate()
        {
            inbox.deliverAll();
            manual.iterate();
            render.run();
        }

        @Override
        public boolean isRunning()
        {
            return manual.isRunning();
        }

        @Override
        public void pause()
        {
            manual.pause();
        }

        @Override
        public void resume()
        {
            manual.resume();
        }

        @Override
        public void stop()
        {
            manual.stop();
        }

        @Override
        public void setTimeScale(double scale)
        {
            manual.setTimeScale(scale);
        }
    }
}
