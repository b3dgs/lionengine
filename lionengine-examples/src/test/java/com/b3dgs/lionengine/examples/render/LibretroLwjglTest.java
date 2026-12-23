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

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.EffectiveResult;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.lwjgl.LwjglPlatform;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.CustomFilter;
import com.b3dgs.lionengine.render.FilterKind;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.runtime.LoopState;

/**
 * Runs {@link LibretroLwjgl} in a real GLFW window on the test thread until the square has moved, then stops the loop
 * from another thread: the two libretro passes of the glow preset compile and run on the OpenGL 2.1 context (platform
 * test, REQ-DOC-001, REQ-FILTER-007, REQ-FILTER-008, ADR-0135); and the driver tells whether it compiles a filter
 * before a game requests it (ADR-0479).
 */
@Tag("platform")
@Tag("lwjgl")
final class LibretroLwjglTest
{
    /** Distance the square moves before the loop is stopped, in pixels. */
    private static final double DISTANCE = 30.0;
    /** Longest run of the game, in nanoseconds. */
    private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(10L);
    /** Wait between two reads of the square, in nanoseconds. */
    private static final long RETRY_NANOS = TimeUnit.MILLISECONDS.toNanos(20L);
    /** Filter whose shader no driver compiles. */
    private static final OutputFilter BROKEN = new OutputFilter("game:broken", FilterKind.POST);
    /** Shader of {@link #BROKEN}. */
    private static final ResourceKey BROKEN_SHADER = new ResourceKey("shaders/broken.frag");

    /**
     * Creates the game, or skips the test where GLFW cannot start.
     *
     * @return The game.
     */
    private static CrtLwjgl.Game create()
    {
        try
        {
            return LibretroLwjgl.create(new Log());
        }
        catch (final IllegalStateException exception)
        {
            return Assumptions.abort("GLFW cannot start here: " + exception.getMessage());
        }
    }

    /**
     * The game runs with the glow in the effective chain, not degraded, until it is stopped.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testRun() throws InterruptedException
    {
        final CrtLwjgl.Game game = create();
        final Thread watcher = new Thread(() ->
        {
            final long end = System.nanoTime() + TIMEOUT;
            while (game.square().getX() < DISTANCE && System.nanoTime() < end)
            {
                LockSupport.parkNanos(RETRY_NANOS);
            }
            game.wiring().getLoop().stop();
        });
        watcher.start();

        game.run();
        watcher.join();

        final EffectiveResult result = game.platform().getEffectiveResult();
        assertEquals(LoopState.STOPPED, game.wiring().getLoop().getState());
        assertTrue(game.square().getX() >= DISTANCE);
        assertEquals(LibretroExample.CHAIN, result.effective().filters());
        assertFalse(result.degraded(), result::reason);
    }

    /**
     * Opens a platform, or skips the test where GLFW cannot start.
     *
     * @return The platform, not started.
     */
    private static LwjglPlatform open()
    {
        try
        {
            return new LwjglPlatform(MovingRectangleDesktop.WIDTH,
                                     MovingRectangleDesktop.HEIGHT,
                                     DisplayRequest.of(ScreenMode.WINDOWED),
                                     new Log().getSink());
        }
        catch (final IllegalStateException exception)
        {
            return Assumptions.abort("GLFW cannot start here: " + exception.getMessage());
        }
    }

    /**
     * Creates the renderer of a platform with {@link #BROKEN} registered.
     *
     * @param platform The platform.
     * @return The renderer.
     * @throws IOException If the shader cannot be written in memory.
     */
    private static GlRenderBackend createBroken(LwjglPlatform platform) throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(BROKEN_SHADER))
        {
            output.write("void main() { gl_FragColor = undeclared; }".getBytes(StandardCharsets.UTF_8));
        }
        final GlRenderBackend renderer = new GlRenderBackend(platform, new Resources(memory));
        renderer.register(new CustomFilter()
        {
            @Override
            public OutputFilter getFilter()
            {
                return BROKEN;
            }

            @Override
            public ResourceKey getFragmentShader()
            {
                return BROKEN_SHADER;
            }
        });
        return renderer;
    }

    /**
     * On the driver of the desktop, a shader that does not compile is told by the preparation, after which the frames
     * go on; the two passes of the glow are accepted.
     *
     * @throws IOException If the shader cannot be written in memory.
     */
    @Test
    void testPrepare() throws IOException
    {
        final LwjglPlatform platform = open();
        final GlRenderBackend renderer = createBroken(platform);
        platform.attach(renderer);
        final Resources resources = LibretroExample.createResources();
        final GlRenderBackend glowing = new GlRenderBackend(platform, resources);
        LibretroExample.register(glowing, resources);
        final CommandBuffer commands = new CommandBuffer(MovingRectangleDesktop.WIDTH, MovingRectangleDesktop.HEIGHT, 1);
        final List<Boolean> answers = new ArrayList<>();
        final GameLoop[] loop = new GameLoop[1];
        loop[0] = new GameLoop(LoopConfig.DEFAULT, new Log(), step ->
        {
            // Nothing to update: the renderers are asked between two frames.
        }, (alpha, delta) ->
        {
            answers.add(Boolean.valueOf(renderer.prepare(BROKEN)));
            answers.add(Boolean.valueOf(glowing.prepare(LibretroExample.GLOW)));
            renderer.present(commands);
            if (answers.size() > 2)
            {
                loop[0].stop();
            }
        });

        platform.start(loop[0], loop[0].getInbox());

        assertEquals(List.of(Boolean.FALSE, Boolean.TRUE, Boolean.FALSE, Boolean.TRUE), answers);
        assertTrue(renderer.isSupported(BROKEN));
    }
}
