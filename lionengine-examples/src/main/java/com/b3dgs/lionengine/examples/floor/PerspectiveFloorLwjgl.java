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
package com.b3dgs.lionengine.examples.floor;

import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.glfw.GlfwInput;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.lwjgl.LwjglPlatform;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.Clock;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * Shows the scene of {@link PerspectiveFloorExample} in a desktop window drawn with OpenGL, with the LWJGL platform,
 * the OpenGL renderer and the GLFW keyboard (REQ-FLOOR-002, REQ-FLOOR-003, REQ-DOC-001, ADR-0124, ADR-0256,
 * ADR-0289).
 *
 * <p>
 * The wiring of {@link PerspectiveFloorDesktop} on other desktop modules: the {@link LwjglPlatform} owns a GLFW window
 * with an OpenGL 2.1 context and runs the loop on the thread that starts it, which must be the main thread. The font,
 * the image cache and the scene are created before the start: the renderer keeps the pixels of each texture and
 * uploads them at their first use, once the context is current. Close the window to stop; the context is gone when
 * the scene is closed, so the release of its images only forgets them.
 * </p>
 *
 * @since 11.0.0
 */
public final class PerspectiveFloorLwjgl
{
    /**
     * Private constructor.
     */
    private PerspectiveFloorLwjgl()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the game on the calling thread, which must be the main thread: a platform with its renderer attached,
     * the scene and the loop, ready to run on that thread.
     *
     * @param log The log of the game.
     * @return The game.
     * @throws IllegalStateException If GLFW cannot start (no display, natives missing, on macOS a JVM without
     *             {@code -XstartOnFirstThread}).
     */
    public static Game create(Log log)
    {
        final LwjglPlatform platform = new LwjglPlatform(PerspectiveFloorExample.WIDTH,
                                                         PerspectiveFloorExample.HEIGHT,
                                                         new DisplayRequest(ScreenMode.WINDOWED,
                                                                            null,
                                                                            null,
                                                                            ScalingPolicy.FIT,
                                                                            List.of()),
                                                         log.getSink());
        final GlRenderBackend backend = new GlRenderBackend(platform, new Resources());
        platform.attach(backend);
        return Game.wire(platform, backend, System::nanoTime, log);
    }

    /**
     * Opens the window and runs the game on the calling thread until the window is closed. A Java 25 launch entry
     * point, without arguments.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main()
    {
        create(new Log()).run();
    }

    /**
     * The scene in a window drawn with OpenGL, ready to run on the main thread.
     *
     * @param platform The LWJGL platform, with the renderer attached.
     * @param loop The game loop.
     * @param scene The scene.
     * @param input The state of the keyboard, advanced once per step.
     * @param font The font of the game, released by {@link #close()}.
     * @since 11.0.0
     */
    public record Game(LwjglPlatform platform,
                       GameLoop loop,
                       PerspectiveFloorExample scene,
                       InputState input,
                       FloorFont font)
    {
        /**
         * Wires the game on the platform and its renderer: the font, the image cache and the scene on the texture
         * store of the renderer, the GLFW keyboard attached to the input state, and the loop.
         *
         * @param platform The LWJGL platform, not started.
         * @param backend The renderer attached to the platform.
         * @param clock The clock of the loop.
         * @param log The log of the game.
         * @return The game.
         */
        static Game wire(LwjglPlatform platform, GlRenderBackend backend, Clock clock, Log log)
        {
            final TextureStore textures = backend.getTextureStore();
            final FloorFont font = FloorFont.load(textures);
            final PerspectiveFloorExample scene = new PerspectiveFloorExample(FloorArt.createCache(textures),
                                                                              font.font());
            final InputState input = new InputState(FloorKeys.createBindings());
            final CommandBuffer commands = new CommandBuffer(PerspectiveFloorExample.WIDTH,
                                                             PerspectiveFloorExample.HEIGHT,
                                                             PerspectiveFloorDesktop.COMMANDS);
            final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, clock, log, step ->
            {
                input.advance();
                scene.update(input, step);
            }, (alpha, delta) ->
            {
                commands.clear();
                scene.render(commands, alpha);
                backend.present(commands);
            });
            new GlfwInput(platform, loop.getInbox()).attach(input);
            return new Game(platform, loop, scene, input, font);
        }

        /**
         * Opens the window and runs the loop on the calling thread until the window is closed, then closes the scene
         * and releases the font.
         */
        public void run()
        {
            platform.start(loop, loop.getInbox());
            close();
        }

        /**
         * Closes the scene, which releases its images, then releases the font.
         */
        public void close()
        {
            scene.close();
            font.release();
        }
    }
}
