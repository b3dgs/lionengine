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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.WindowSize;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.CpuFilter;
import com.b3dgs.lionengine.render.CustomFilter;
import com.b3dgs.lionengine.render.FilterKind;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.FilterPass;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.PassScale;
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
 * REQ-SPRITE-004, REQ-FILTER-002, REQ-FILTER-003, REQ-FILTER-005, REQ-FILTER-007, REQ-FILTER-008, ADR-0124, ADR-0127,
 * ADR-0131, ADR-0135).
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
    /** Scaling filter of two engine passes. */
    private static final OutputFilter ENGINE_PASSES = new OutputFilter("test:engine-passes", FilterKind.SCALING);
    /** Scaling filter of two libretro passes. */
    private static final OutputFilter LIBRETRO_PASSES = new OutputFilter("test:libretro-passes", FilterKind.SCALING);
    /** First engine pass: red the texture coordinate from the bottom, green the blue of the source. */
    private static final ResourceKey ENGINE_FIRST = new ResourceKey("shaders/first.frag");
    /** Second engine pass: red and green of the first pass, blue half the blue of the original frame. */
    private static final ResourceKey ENGINE_SECOND = new ResourceKey("shaders/second.frag");
    /** First libretro pass: red and green the texture coordinate from the top-left, blue the blue of the source. */
    private static final ResourceKey LIBRETRO_FIRST = new ResourceKey("shaders/first.glsl");
    /** Second libretro pass: the first one by its alias, the original frame and the parameter. */
    private static final ResourceKey LIBRETRO_SECOND = new ResourceKey("shaders/second.glsl");
    /** Parameter of the second libretro pass. */
    private static final FilterParameter STRENGTH = new FilterParameter("strength", 0.5F, 0.0F, 1.0F);
    /** Value of {@link #STRENGTH} set by the test. */
    private static final float STRENGTH_VALUE = 0.75F;
    /** Source of {@link #ENGINE_FIRST}. */
    private static final String ENGINE_FIRST_SOURCE = """
        uniform sampler2D u_source;
        varying vec2 v_texCoord;
        void main()
        {
            gl_FragColor = vec4(v_texCoord.y, texture2D(u_source, v_texCoord).b, 0.0, 1.0);
        }
        """;
    /** Source of {@link #ENGINE_SECOND}. */
    private static final String ENGINE_SECOND_SOURCE = """
        uniform sampler2D u_source;
        uniform sampler2D u_original;
        varying vec2 v_texCoord;
        void main()
        {
            vec4 first = texture2D(u_source, v_texCoord);
            gl_FragColor = vec4(first.rg, texture2D(u_original, v_texCoord).b * 0.5, 1.0);
        }
        """;
    /** Vertex stage of the libretro passes, with a version line as libretro files have. */
    private static final String LIBRETRO_VERTEX = """
        #version 130
        #if defined(VERTEX)
        #if __VERSION__ >= 130
        #define COMPAT_ATTRIBUTE in
        #define COMPAT_VARYING out
        #else
        #define COMPAT_ATTRIBUTE attribute
        #define COMPAT_VARYING varying
        #endif
        COMPAT_ATTRIBUTE vec4 VertexCoord;
        COMPAT_ATTRIBUTE vec4 TexCoord;
        COMPAT_VARYING vec4 TEX0;
        uniform mat4 MVPMatrix;
        void main()
        {
            gl_Position = MVPMatrix * VertexCoord;
            TEX0 = TexCoord;
        }
        #elif defined(FRAGMENT)
        #ifdef GL_ES
        precision mediump float;
        #endif
        varying vec4 TEX0;
        """;
    /** Source of {@link #LIBRETRO_FIRST}. */
    private static final String LIBRETRO_FIRST_SOURCE = LIBRETRO_VERTEX + """
        uniform sampler2D Texture;
        void main()
        {
            gl_FragColor = vec4(TEX0.y, TEX0.x, texture2D(Texture, TEX0.xy).b, 1.0);
        }
        #endif
        """;
    /** Source of {@link #LIBRETRO_SECOND}. */
    private static final String LIBRETRO_SECOND_SOURCE = "#pragma parameter strength \"Strength\" 0.5 0.0 1.0 0.1\n"
                                                         + LIBRETRO_VERTEX
                                                         + """
        uniform sampler2D ShadeTexture;
        uniform sampler2D OrigTexture;
        #ifdef PARAMETER_UNIFORM
        uniform float strength;
        #endif
        void main()
        {
            vec4 shade = texture2D(ShadeTexture, TEX0.xy);
            float blue = texture2D(OrigTexture, TEX0.xy).b * 0.5 + shade.b * 0.5;
            gl_FragColor = vec4(shade.r, shade.g * strength, blue, 1.0);
        }
        #endif
        """;

    /**
     * Skips the test where GLFW cannot start.
     */
    @BeforeAll
    static void requireDisplay()
    {
        final String failure = LwjglFixtures.getDisplayFailure();
        PlatformRequirement.require(failure.isEmpty(), failure);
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
     * Creates the resources holding the shader of {@link #INVERT} and the shaders of the passes.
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
        provider.put(ENGINE_FIRST, ENGINE_FIRST_SOURCE.getBytes(StandardCharsets.UTF_8));
        provider.put(ENGINE_SECOND, ENGINE_SECOND_SOURCE.getBytes(StandardCharsets.UTF_8));
        provider.put(LIBRETRO_FIRST, LIBRETRO_FIRST_SOURCE.getBytes(StandardCharsets.UTF_8));
        provider.put(LIBRETRO_SECOND, LIBRETRO_SECOND_SOURCE.getBytes(StandardCharsets.UTF_8));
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
     * Bakes a tint and an alpha into a pixel, with the CPU formula of {@code graphics} (ADR-0056).
     *
     * @param argb The pixel.
     * @param tint The tint.
     * @param alpha The alpha.
     * @return The baked pixel.
     */
    private static int baked(int argb, int tint, float alpha)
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
     * The tint and the alpha applied per frame by the GPU give the colors of the CPU bake of {@code graphics}, the
     * fallback of a backend without these capabilities (REQ-SPRITE-004, ADR-0056): each color drawn tinted and faded
     * matches the same color baked on the CPU and drawn plain, both blended over the black frame.
     */
    @Test
    void testColorParity()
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
            platform.attach(backend);
            final int[] colors =
            {
                0xFFC08040, 0xFF20E0A0, 0x80FFFFFF, 0xC0102030
            };
            final int tint = 0xC0FF8040;
            final float alpha = 0.75F;
            final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 2 * colors.length);
            for (int i = 0; i < colors.length; i++)
            {
                final int plain = backend.getTextureStore().create(1, 1, new int[]
                {
                    colors[i]
                });
                final int bake = backend.getTextureStore().create(1, 1, new int[]
                {
                    baked(colors[i], tint, alpha)
                });
                final float x = 8.0F * i;
                commands.add(plain, 0, 0, 1, 1).position(x, 0.0F).scale(8.0F, 8.0F).tint(tint).alpha(alpha);
                commands.add(bake, 0, 0, 1, 1).position(x, 8.0F).scale(8.0F, 8.0F);
            }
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

            for (int i = 0; i < colors.length; i++)
            {
                final int x = 16 * i + 8;
                assertColor(color(pixels, x, 24), pixels, x, 8);
                assertNotEquals(BLACK, color(pixels, x, 24), () -> "Nothing drawn at " + x);
            }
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
     * Presents a frame whose upper half is blue and lower half black through a filter, and reads it back.
     *
     * @param filter The filter of the chain, registered.
     * @param setup The setup of the backend before the frame.
     * @return The pixels, rows from the bottom.
     */
    private static ByteBuffer presentHalves(CustomFilter filter, BackendSetup setup)
    {
        final LwjglPlatform platform = new LwjglPlatform(WIDTH,
                                                         HEIGHT,
                                                         request(List.of(filter.getFilter())),
                                                         LwjglFixtures.SINK,
                                                         new LwjglGlfw(),
                                                         true);
        try
        {
            final GlRenderBackend backend = new GlRenderBackend(platform, resources());
            backend.register(filter);
            setup.apply(backend);
            platform.attach(backend);
            assertEquals(List.of(filter.getFilter()), platform.getEffectiveResult().effective().filters());
            final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
            final int blue = backend.getTextureStore().create(1, 1, new int[]
            {
                BLUE
            });
            commands.add(blue, 0, 0, 1, 1).scale(WIDTH, HEIGHT / 2);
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
            return pixels;
        }
        finally
        {
            platform.close();
        }
    }

    /**
     * Returns a value of 8 bits of a fraction, as a render target stores it.
     *
     * @param fraction The fraction, from {@code 0} to {@code 1}.
     * @return The value, from {@code 0} to {@code 255}.
     */
    private static int byteOf(double fraction)
    {
        return (int) Math.round(fraction * 255.0);
    }

    /**
     * Two passes of the engine format on the real context: the first draws the logical frame at its size, red its
     * texture coordinate from the bottom and green its blue; the second draws it at the output size with half the blue
     * of the original frame. Every pixel read back is the golden image computed from the formulas (ADR-0135,
     * REQ-FILTER-007).
     */
    @Test
    void testEnginePasses()
    {
        final List<FilterPass> passes = List.of(new FilterPass(FilterPass.Format.ENGINE,
                                                               ENGINE_FIRST,
                                                               null,
                                                               PassScale.SOURCE_SIZE,
                                                               false,
                                                               0,
                                                               null),
                                                new FilterPass(FilterPass.Format.ENGINE,
                                                               ENGINE_SECOND,
                                                               null,
                                                               PassScale.OUTPUT_SIZE,
                                                               false,
                                                               0,
                                                               null));
        final ByteBuffer pixels = presentHalves(new PassFilter(ENGINE_PASSES, passes, List.of()), backend ->
        {
            // Nothing to set.
        });

        for (int y = 0; y < SURFACE_HEIGHT; y++)
        {
            for (int x = 0; x < SURFACE_WIDTH; x++)
            {
                final int row = y / 2;
                final boolean upper = row < HEIGHT / 2;
                final int red = byteOf((HEIGHT - row - 0.5) / HEIGHT);
                final int golden = BLACK | red << 16 | (upper ? 0xFF00 : 0) | (upper ? 0x80 : 0);
                assertColor(golden, pixels, x, y);
            }
        }
    }

    /**
     * Two passes of the libretro format on the real context, with a version line and a precision statement in their
     * files: the first draws the logical frame at its size, red and green its texture coordinate from the top-left and
     * blue its blue; the second reads it by its alias with the original frame and the parameter the game set. Every
     * pixel read back is the golden image computed from the formulas, which shows the images upright with
     * {@code (0, 0)} at their top-left corner, as in libretro (ADR-0135, REQ-FILTER-007, REQ-FILTER-008).
     */
    @Test
    void testLibretroPasses()
    {
        final List<FilterPass> passes = List.of(new FilterPass(FilterPass.Format.LIBRETRO,
                                                               LIBRETRO_FIRST,
                                                               null,
                                                               PassScale.SOURCE_SIZE,
                                                               false,
                                                               0,
                                                               "Shade"),
                                                new FilterPass(FilterPass.Format.LIBRETRO,
                                                               LIBRETRO_SECOND,
                                                               null,
                                                               PassScale.OUTPUT_SIZE,
                                                               false,
                                                               0,
                                                               null));
        final PassFilter filter = new PassFilter(LIBRETRO_PASSES, passes, List.of(STRENGTH));
        final ByteBuffer pixels = presentHalves(filter,
                                                backend -> backend.setParameter(LIBRETRO_PASSES,
                                                                                STRENGTH.name(),
                                                                                STRENGTH_VALUE));

        for (int y = 0; y < SURFACE_HEIGHT; y++)
        {
            for (int x = 0; x < SURFACE_WIDTH; x++)
            {
                final int row = y / 2;
                final int column = x / 2;
                final int red = byteOf((row + 0.5) / HEIGHT);
                final int green = (int) Math.round(byteOf((column + 0.5) / WIDTH) * (double) STRENGTH_VALUE);
                final int golden = BLACK | red << 16 | green << 8 | (row < HEIGHT / 2 ? 0xFF : 0);
                assertColor(golden, pixels, x, y);
            }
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
     * Setup of a backend before a frame.
     */
    @FunctionalInterface
    private interface BackendSetup
    {
        /**
         * Sets the backend up.
         *
         * @param backend The backend.
         */
        void apply(GlRenderBackend backend);
    }

    /**
     * Filter of passes of the tests, without CPU implementation.
     *
     * @param filter The identifier.
     * @param passes The passes.
     * @param parameters The parameters.
     */
    private record PassFilter(OutputFilter filter, List<FilterPass> passes, List<FilterParameter> parameters)
        implements CustomFilter
    {
        @Override
        public OutputFilter getFilter()
        {
            return filter;
        }

        @Override
        public ResourceKey getFragmentShader()
        {
            return null;
        }

        @Override
        public List<FilterPass> getPasses()
        {
            return passes;
        }

        @Override
        public List<FilterParameter> getParameters()
        {
            return parameters;
        }

        @Override
        public CpuFilter getCpuFilter()
        {
            return null;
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
