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
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.Test;
import org.junit.runner.RunWith;

import android.os.SystemClock;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.EffectiveResult;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.android.AndroidLogSink;
import com.b3dgs.lionengine.platform.android.AndroidPlatform;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.CpuFilter;
import com.b3dgs.lionengine.render.CustomFilter;
import com.b3dgs.lionengine.render.FilterKind;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.libretro.LibretroShaders;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * Shader filters of {@code render-opengl} on the OpenGL ES 2.0 context of a device (output-filtering batches 5 and 6,
 * REQ-FILTER-005 to REQ-FILTER-008, ADR-0131, ADR-0135): a custom post filter with its own vertex shader, compiled as
 * {@code #version 100} with the fragment precision in both stages, reading the frame count in the vertex stage and a
 * parameter the game changes while it runs; the standard CRT tuned by its parameters, its aperture grille read back
 * column by column; and a libretro preset of two passes loaded by {@code render-libretro}. The pixels are read from the
 * surface on the GL thread right after each present. The same shaders and checks ran on desktop OpenGL 2.1 (Mesa
 * llvmpipe) when each batch was written.
 */
@RunWith(AndroidJUnit4.class)
public final class AndroidFilterTest
{
    /** Logical frame width. */
    private static final int WIDTH = 64;
    /** Logical frame height. */
    private static final int HEIGHT = 48;
    /** Waiting limit in milliseconds. */
    private static final long TIMEOUT = 20_000L;
    /** Polling period in milliseconds. */
    private static final long POLL = 50L;
    /** Tolerance of a color channel read from the surface. */
    private static final int TOLERANCE = 2;
    /** Frames checked in each phase. */
    private static final int CHECKED = 4;
    /** Custom post filter of the test. */
    private static final OutputFilter FRAMES = new OutputFilter("test:frames", FilterKind.POST);
    /** Parameter of {@link #FRAMES}: the red of its output. */
    private static final FilterParameter LEVEL = new FilterParameter("level", 0.5F, 0.0F, 1.0F);
    /** Vertex shader of {@link #FRAMES}. */
    private static final ResourceKey VERTEX = new ResourceKey("shaders/frames.vert");
    /** Fragment shader of {@link #FRAMES}. */
    private static final ResourceKey FRAGMENT = new ResourceKey("shaders/frames.frag");
    /** Scaling filter of two libretro passes, loaded from {@link #PRESET}. */
    private static final OutputFilter PASSES = new OutputFilter("test:passes", FilterKind.SCALING);
    /** Preset of {@link #PASSES}. */
    private static final ResourceKey PRESET = new ResourceKey("shaders/passes.glslp");
    /** First pass of {@link #PRESET}. */
    private static final ResourceKey FIRST = new ResourceKey("shaders/first.glsl");
    /** Second pass of {@link #PRESET}. */
    private static final ResourceKey SECOND = new ResourceKey("shaders/second.glsl");
    /** Value the preset gives to the parameter of the second pass. */
    private static final float PRESET_LEVEL = 0.25F;
    /** Source of {@link #PRESET}: the first pass at the size of the frame, the second at the output size. */
    private static final String PRESET_SOURCE = """
                                                shaders = 2
                                                shader0 = first.glsl
                                                scale_type0 = source
                                                alias0 = Shade
                                                shader1 = second.glsl
                                                scale_type1 = viewport
                                                parameters = level
                                                level = 0.25
                                                """;
    /** Vertex stage of the libretro passes, with the version line and precision block of libretro files. */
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
    /** Source of {@link #FIRST}: red in the upper half of the image, from its top-left corner, blue the source. */
    private static final String FIRST_SOURCE = LIBRETRO_VERTEX + """
                                                                 uniform sampler2D Texture;
                                                                 void main()
                                                                 {
                                                                     float upper = step(TEX0.y, 0.5);
                                                                     float blue = texture2D(Texture, TEX0.xy).b;
                                                                     gl_FragColor = vec4(upper, 0.0, blue, 1.0);
                                                                 }
                                                                 #endif
                                                                 """;
    /** Source of {@link #SECOND}: red of the first pass, green the level, blue half the blue of the original. */
    private static final String SECOND_SOURCE = "#pragma parameter level \"Level\" 0.5 0.0 1.0 0.05\n"
                                                + LIBRETRO_VERTEX
                                                + """
                                                  uniform sampler2D ShadeTexture;
                                                  uniform sampler2D OrigTexture;
                                                  uniform float level;
                                                  void main()
                                                  {
                                                      float red = texture2D(ShadeTexture, TEX0.xy).r;
                                                      float blue = texture2D(OrigTexture, TEX0.xy).b * 0.5;
                                                      gl_FragColor = vec4(red, level, blue, 1.0);
                                                  }
                                                  #endif
                                                  """;
    /** Source of {@link #VERTEX}: the parity of the frame count passed to the fragment stage. */
    private static final String VERTEX_SOURCE = """
                                                attribute vec2 a_position;
                                                attribute vec2 a_texCoord;
                                                uniform int u_frameCount;
                                                varying vec2 v_texCoord;
                                                varying float v_parity;
                                                void main()
                                                {
                                                    v_texCoord = a_texCoord;
                                                    v_parity = mod(float(u_frameCount), 2.0);
                                                    gl_Position = vec4(a_position, 0.0, 1.0);
                                                }
                                                """;
    /** Source of {@link #FRAGMENT}: red the level, green the parity of the frame, blue the blue of the source. */
    private static final String FRAGMENT_SOURCE = """
                                                  uniform sampler2D u_source;
                                                  uniform float level;
                                                  varying vec2 v_texCoord;
                                                  varying float v_parity;
                                                  void main()
                                                  {
                                                      float blue = texture2D(u_source, v_texCoord).b;
                                                      gl_FragColor = vec4(level, v_parity, blue, 1.0);
                                                  }
                                                  """;

    /**
     * Waits until a condition holds.
     *
     * @param condition The condition.
     * @return {@code true} if it held before the limit.
     */
    private static boolean waitFor(Condition condition)
    {
        final long end = SystemClock.uptimeMillis() + TIMEOUT;
        while (!condition.holds() && SystemClock.uptimeMillis() < end)
        {
            SystemClock.sleep(POLL);
        }
        return condition.holds();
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
     * Creates the resources holding the shaders of {@link #FRAMES}.
     *
     * @return The resources.
     */
    private static Resources resources()
    {
        final MemoryProvider provider = new MemoryProvider();
        write(provider, VERTEX, VERTEX_SOURCE);
        write(provider, FRAGMENT, FRAGMENT_SOURCE);
        write(provider, PRESET, PRESET_SOURCE);
        write(provider, FIRST, FIRST_SOURCE);
        write(provider, SECOND, SECOND_SOURCE);
        return new Resources(provider);
    }

    /**
     * Writes a shader.
     *
     * @param provider The provider.
     * @param key The key of the shader.
     * @param source The source.
     */
    private static void write(MemoryProvider provider, ResourceKey key, String source)
    {
        try (OutputStream output = provider.openWrite(key))
        {
            output.write(source.getBytes(StandardCharsets.UTF_8));
        }
        catch (final IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
    }

    /**
     * Loads the preset of {@link #PASSES} and registers it.
     *
     * @param backend The backend, reading the shader files from the same resources.
     */
    private static void registerPasses(GlRenderBackend backend)
    {
        backend.register(LibretroShaders.loadPreset(resources(), PRESET, PASSES));
    }

    /**
     * Creates the test.
     */
    public AndroidFilterTest()
    {
        super();
    }

    /**
     * The custom filter runs with its own vertex shader: at each frame, the green read back is the parity of the frame
     * count of the backend (the presents before), and the red its parameter, first its default, then from the next
     * frame the value the game sets on the GL thread.
     */
    @Test
    public void testVertexStageAndParameter()
    {
        final Game game = new Game(List.of(OutputFilter.NONE, FRAMES));
        try (ActivityScenario<GameActivity> scenario = ActivityScenario.launch(GameActivity.class))
        {
            scenario.onActivity(activity -> game.start(activity, backend -> backend.register(new Frames())));
            assertTrue(waitFor(() -> game.frames.get() >= CHECKED));

            final EffectiveResult result = game.result;
            assertEquals(List.of(FRAMES), result.effective().filters());
            assertFalse(result.reason(), result.degraded());
            assertEquals(0, game.wrong.get());
            assertTrue(game.checked.get() >= CHECKED);

            game.level = 1.0F;
            final int changed = game.frames.get();
            assertTrue(waitFor(() -> game.frames.get() >= changed + CHECKED));
            assertEquals(0, game.wrong.get());
            assertTrue(game.levelSeen);
        }
    }

    /**
     * The standard CRT with the full aperture grille and no scanline, curvature nor vignette turns a white frame into
     * red, green and blue device columns from the left of the presented frame.
     */
    @Test
    public void testCrtGrille()
    {
        final Game game = new Game(List.of(OutputFilter.NONE, OutputFilter.CRT));
        try (ActivityScenario<GameActivity> scenario = ActivityScenario.launch(GameActivity.class))
        {
            scenario.onActivity(activity -> game.start(activity, backend ->
            {
                backend.setParameter(OutputFilter.CRT, FilterParameter.CRT_MASK.name(), 1.0F);
                backend.setParameter(OutputFilter.CRT, FilterParameter.CRT_SCANLINE.name(), 0.0F);
                backend.setParameter(OutputFilter.CRT, FilterParameter.CRT_CURVATURE.name(), 0.0F);
                backend.setParameter(OutputFilter.CRT, FilterParameter.CRT_VIGNETTE.name(), 0.0F);
            }));
            assertTrue(waitFor(() -> game.frames.get() >= CHECKED));

            assertEquals(List.of(OutputFilter.CRT), game.result.effective().filters());
            assertTrue(Integer.toHexString(game.columns[0]), isColor(0xFFFF0000, game.columns[0]));
            assertTrue(Integer.toHexString(game.columns[1]), isColor(0xFF00FF00, game.columns[1]));
            assertTrue(Integer.toHexString(game.columns[2]), isColor(0xFF0000FF, game.columns[2]));
            assertTrue(Integer.toHexString(game.columns[3]), isColor(0xFFFF0000, game.columns[3]));
        }
    }

    /**
     * A preset of two libretro passes loaded by {@code render-libretro} and compiled as {@code #version 100}: the upper
     * half of the presented frame is red and the lower half not, the first pass reading the image from its top-left
     * corner; the green is the parameter value of the preset, the blue half the blue of the original frame (ADR-0135,
     * REQ-FILTER-007, REQ-FILTER-008).
     */
    @Test
    public void testLibretroPasses()
    {
        final Game game = new Game(List.of(PASSES));
        try (ActivityScenario<GameActivity> scenario = ActivityScenario.launch(GameActivity.class))
        {
            scenario.onActivity(activity -> game.start(activity, AndroidFilterTest::registerPasses));
            assertTrue(waitFor(() -> game.frames.get() >= CHECKED));

            assertEquals(List.of(PASSES), game.result.effective().filters());
            final int green = Math.round(PRESET_LEVEL * 255.0F) << 8;
            assertTrue(Integer.toHexString(game.columns[0]), isColor(0xFFFF0080 | green, game.columns[0]));
            assertTrue(Integer.toHexString(game.columns[1]), isColor(0xFF000080 | green, game.columns[1]));
        }
    }

    /**
     * Condition to wait for.
     */
    @FunctionalInterface
    private interface Condition
    {
        /**
         * Tells whether the condition holds.
         *
         * @return {@code true} if it holds.
         */
        boolean holds();
    }

    /**
     * Setup of the backend, on the main thread before the start.
     */
    @FunctionalInterface
    private interface Setup
    {
        /**
         * Sets the backend up.
         *
         * @param backend The backend.
         */
        void apply(GlRenderBackend backend);
    }

    /**
     * The filter of the test, with its two shaders and its parameter, without CPU version.
     */
    private static final class Frames implements CustomFilter
    {
        /**
         * Creates the filter.
         */
        Frames()
        {
            super();
        }

        @Override
        public OutputFilter getFilter()
        {
            return FRAMES;
        }

        @Override
        public ResourceKey getFragmentShader()
        {
            return FRAGMENT;
        }

        @Override
        public ResourceKey getVertexShader()
        {
            return VERTEX;
        }

        @Override
        public List<FilterParameter> getParameters()
        {
            return List.of(LEVEL);
        }

        @Override
        public CpuFilter getCpuFilter()
        {
            return null;
        }
    }

    /**
     * Game of the test: a white frame presented through a filter chain, the surface read back after each frame.
     */
    private static final class Game
    {
        /** Frames rendered. */
        final AtomicInteger frames = new AtomicInteger();
        /** Frames whose pixel was checked against the frame count and the level. */
        final AtomicInteger checked = new AtomicInteger();
        /** Frames whose pixel was not the expected one. */
        final AtomicInteger wrong = new AtomicInteger();
        /**
         * Colors of the first four device columns of the presented frame, on its middle row; with {@link #PASSES}, the
         * colors at the center of its upper and lower quarters.
         */
        final int[] columns = new int[4];
        /** Requested chain. */
        private final List<OutputFilter> chain;
        /** Surface captured through the renderer, reallocated when the surface size changes. */
        private int[] surface = new int[0];
        /** Width of {@link #surface}. */
        private int surfaceWidth;
        /** Commands of the frame. */
        private final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        /** Level the game asks for, set by the test thread, applied on the GL thread. */
        volatile float level = LEVEL.defaultValue();
        /** Whether a frame showed the level set by the test. */
        volatile boolean levelSeen;
        /** Effective result seen by the render callback. */
        volatile EffectiveResult result;
        /** Loop of the game. */
        private GameLoop loop;
        /** Platform. */
        private AndroidPlatform platform;
        /** Renderer. */
        private GlRenderBackend backend;
        /** White texture. */
        private int texture;

        /**
         * Creates the game.
         *
         * @param chain The requested chain.
         */
        Game(List<OutputFilter> chain)
        {
            this.chain = chain;
        }

        /**
         * Creates the platform on an activity and starts the loop, on the main thread.
         *
         * @param activity The activity.
         * @param setup The setup of the backend before the start.
         */
        void start(GameActivity activity, Setup setup)
        {
            final AndroidLogSink sink = new AndroidLogSink();
            final DisplayRequest request = new DisplayRequest(ScreenMode.FULL_WINDOW,
                                                              null,
                                                              null,
                                                              ScalingPolicy.FIT,
                                                              chain);
            platform = new AndroidPlatform(activity, WIDTH, HEIGHT, request, sink);
            backend = new GlRenderBackend(platform, resources());
            setup.apply(backend);
            platform.attach(backend);
            texture = backend.getTextureStore().create(1, 1, new int[]
            {
                0xFFFFFFFF
            });
            loop = new GameLoop(LoopConfig.DEFAULT, new Log(sink), step ->
            {
                // Nothing moves.
            }, (alpha, delta) -> render());
            platform.start(loop, loop.getInbox());
        }

        /**
         * Applies the level, presents the frame and captures its surface, on the GL thread (ADR-0199).
         */
        private void render()
        {
            final float wanted = level;
            if (chain.contains(FRAMES) && Float.compare(wanted, backend.getParameter(FRAMES, LEVEL.name())) != 0)
            {
                backend.setParameter(FRAMES, LEVEL.name(), wanted);
            }
            final int count = frames.get();
            commands.clear();
            commands.add(texture, 0, 0, 1, 1).scale(WIDTH, HEIGHT);
            backend.present(commands);
            capture();
            result = platform.getEffectiveResult();
            final PresentationGeometry geometry = platform.getPresentationGeometry();
            final int middle = geometry.y() + geometry.height() / 2;
            if (chain.contains(FRAMES))
            {
                final int red = Math.round(wanted * 255.0F);
                final int green = count % 2 == 0 ? 0 : 0xFF;
                final int expected = 0xFF000000 | red << 16 | green << 8 | 0xFF;
                final boolean same = isColor(expected, read(geometry.x() + geometry.width() / 2, middle));
                wrong.addAndGet(same ? 0 : 1);
                levelSeen |= same && Float.compare(wanted, 1.0F) == 0;
                checked.incrementAndGet();
            }
            else if (chain.contains(PASSES))
            {
                final int center = geometry.x() + geometry.width() / 2;
                columns[0] = read(center, geometry.y() + geometry.height() / 4);
                columns[1] = read(center, geometry.y() + geometry.height() * 3 / 4);
            }
            else
            {
                for (int i = 0; i < columns.length; i++)
                {
                    columns[i] = read(geometry.x() + i, middle);
                }
            }
            frames.incrementAndGet();
        }

        /**
         * Captures the surface just presented through the renderer.
         */
        private void capture()
        {
            surfaceWidth = platform.getSurfaceWidth();
            final int size = surfaceWidth * platform.getSurfaceHeight();
            if (surface.length != size)
            {
                surface = new int[size];
            }
            backend.capture(FrameSource.SURFACE, surface);
        }

        /**
         * Reads a pixel of the last capture of the surface.
         *
         * @param x The x in device pixels from the left.
         * @param y The y in device pixels from the top.
         * @return The color, opaque ARGB.
         */
        private int read(int x, int y)
        {
            return surface[y * surfaceWidth + x];
        }
    }
}
