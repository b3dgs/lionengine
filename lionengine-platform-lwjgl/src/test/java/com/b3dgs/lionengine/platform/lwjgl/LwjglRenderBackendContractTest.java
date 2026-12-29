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

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.concurrent.locks.LockSupport;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestInfo;
import org.lwjgl.opengl.GL11C;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.ManualLoopDriver;
import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.WindowSize;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.RenderBackendContract;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Binding of the {@link RenderBackendContract} suite on the OpenGL renderer over the OpenGL 2.1 context of a real GLFW
 * window, through the desktop binding: the pixels of the blend modes and of the capture are those the driver drew,
 * read through the capture before the platform swaps the buffers (platform test, REQ-SPRITE-010, REQ-SPRITE-014,
 * REQ-FE-004, ADR-0124, ADR-0196, ADR-0199). Each backend has its own platform, started with frames run by the test,
 * which presents and captures on its own thread, where the context is current; the platform is closed before the next
 * one opens, GLFW running one platform at a time, and the next one is opened again until the window system answers.
 */
@Tag(LwjglFixtures.PLATFORM)
final class LwjglRenderBackendContractTest extends RenderBackendContract
{
    /** Libretro file of the suite, holding both stages, in the subset of GLSL 1.20. */
    private static final String LIBRETRO = """
        #pragma parameter strength "Strength" 0.5 0.0 1.0 0.1
        #if defined(VERTEX)
        attribute vec4 VertexCoord;
        attribute vec4 TexCoord;
        varying vec4 TEX0;
        uniform mat4 MVPMatrix;
        void main()
        {
            gl_Position = MVPMatrix * VertexCoord;
            TEX0 = TexCoord;
        }
        #elif defined(FRAGMENT)
        uniform sampler2D Texture;
        varying vec4 TEX0;
        void main()
        {
            gl_FragColor = texture2D(Texture, TEX0.xy);
        }
        #endif
        """;
    /** Software renderer of macOS, the only one of a hosted Mac. */
    private static final String APPLE_SOFTWARE = "Apple Software Renderer";
    /**
     * Tests drawing a target into another one inside a small scissor rectangle at the left edge, a draw that renderer
     * loses on Apple silicon, never on Intel (ADR-0572).
     */
    private static final Set<String> APPLE_UNRELIABLE = Set.of("testEffectViewport", "testLightingViewport");
    /** Time given to the window system to accept GLFW again, in nanoseconds. */
    private static final long OPEN_NANOS = 2_000_000_000L;
    /** Pause between two attempts to open a platform, in nanoseconds. */
    private static final long RETRY_NANOS = 50_000_000L;

    /**
     * Skips the suite where GLFW cannot start.
     */
    @BeforeAll
    static void requireDisplay()
    {
        final String failure = LwjglFixtures.getDisplayFailure();
        PlatformRequirement.require(failure.isEmpty(), failure);
    }

    /**
     * Creates the resources holding the shaders of the suite.
     *
     * @return The resources.
     */
    private static Resources resources()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(FRAGMENT_SHADER, "void main() { gl_FragColor = vec4(1.0); }".getBytes(StandardCharsets.UTF_8));
        provider.put(INVERT_SHADER,
                     """
                     uniform sampler2D u_source;
                     varying vec2 v_texCoord;
                     void main() { gl_FragColor = vec4(vec3(1.0) - texture2D(u_source, v_texCoord).rgb, 1.0); }
                     """.getBytes(StandardCharsets.UTF_8));
        provider.put(VERTEX_SHADER,
                     """
                     attribute vec2 a_position;
                     void main() { gl_Position = vec4(a_position, 0.0, 1.0); }
                     """.getBytes(StandardCharsets.UTF_8));
        provider.put(LIBRETRO_SHADER, LIBRETRO.getBytes(StandardCharsets.UTF_8));
        return new Resources(provider);
    }

    /**
     * Opens the platform of a backend, trying until the window system answers, for at most {@link #OPEN_NANOS}: under
     * {@code xvfb-run} the X server resets when its last client leaves, which closing the previous platform is, and
     * accepts no connection meanwhile, so a single attempt can fail on a working display.
     *
     * @param request The display request.
     * @return The platform, not started.
     */
    static LwjglPlatform open(DisplayRequest request)
    {
        final long start = System.nanoTime();
        LwjglPlatform opened = null;
        while (opened == null)
        {
            try
            {
                opened = new LwjglPlatform(WIDTH, HEIGHT, request, LwjglFixtures.SINK, new LwjglGlfw(), true);
            }
            catch (final IllegalStateException exception)
            {
                if (System.nanoTime() - start > OPEN_NANOS)
                {
                    throw exception;
                }
                LockSupport.parkNanos(RETRY_NANOS);
            }
        }
        return opened;
    }

    /** Platform of the last backend, {@code null} once closed. */
    private LwjglPlatform platform;
    /** Name of the test. */
    private String test;

    /**
     * Keeps the name of the test.
     *
     * @param info The test.
     */
    @BeforeEach
    void setTest(TestInfo info)
    {
        test = info.getTestMethod().orElseThrow().getName();
    }

    /**
     * Closes the platform of the last backend.
     */
    @AfterEach
    void close()
    {
        if (platform != null)
        {
            platform.close();
            platform = null;
        }
    }

    @Override
    protected RenderBackend createBackend()
    {
        close();
        final DisplayRequest request = new DisplayRequest(ScreenMode.WINDOWED,
                                                          null,
                                                          new WindowSize(WIDTH, HEIGHT),
                                                          ScalingPolicy.FIT,
                                                          List.of());
        platform = open(request);
        final GlRenderBackend backend = new GlRenderBackend(platform, resources());
        platform.attach(backend);
        platform.start(new ManualLoopDriver(), new InboxSpy());
        Assumptions.assumeFalse(APPLE_UNRELIABLE.contains(test)
                                && "aarch64".equals(System.getProperty("os.arch"))
                                && APPLE_SOFTWARE.equals(GL11C.glGetString(GL11C.GL_RENDERER)),
                                "The software renderer of macOS loses draws on Apple silicon (ADR-0572)");
        return backend;
    }

    @Override
    protected boolean isGpu()
    {
        return true;
    }
}
