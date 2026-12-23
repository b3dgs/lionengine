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
package com.b3dgs.lionengine.examples.depth;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.composition.GameWiring;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.glfw.GlfwInput;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.lwjgl.LwjglPlatform;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.runtime.Clock;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * Runs a scene of the depth examples in a desktop window drawn with OpenGL, with the LWJGL platform, the OpenGL
 * renderer and the GLFW keyboard (REQ-DOC-001, ADR-0124, ADR-0250, ADR-0254).
 *
 * <p>
 * The wiring of {@link DepthDesktop} on other desktop modules, shared by {@link DepthSceneLwjgl},
 * {@link DepthCorridorLwjgl} and {@link DepthFlightLwjgl}: the {@link LwjglPlatform} owns a GLFW window with an OpenGL
 * 2.1 context and runs the loop on the thread that starts it, which must be the main thread. The font, the image cache
 * and the scene are created before the start: the renderer keeps the pixels of each texture and uploads them at their
 * first use, once the context is current. Close the window to stop; the context is gone when the scene is closed, so
 * the release of its images only forgets them.
 * </p>
 *
 * @since 11.0.0
 */
public final class DepthLwjgl
{
    /**
     * Private constructor.
     */
    private DepthLwjgl()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the game on the calling thread, which must be the main thread: a platform with its renderer attached, the
     * scene and the loop, ready to run on that thread.
     *
     * @param log The log of the game.
     * @param factory The creation of the scene.
     * @return The game.
     * @throws IllegalStateException If GLFW cannot start (no display, natives missing, on macOS a JVM without
     *             {@code -XstartOnFirstThread}).
     */
    public static Game create(Log log, DepthPlayFactory factory)
    {
        final LwjglPlatform platform = new LwjglPlatform(DepthDesktop.WIDTH,
                                                         DepthDesktop.HEIGHT,
                                                         DisplayRequest.of(ScreenMode.WINDOWED),
                                                         log.getSink());
        final GlRenderBackend backend = new GlRenderBackend(platform);
        return Game.wire(platform, backend, System::nanoTime, log, factory);
    }

    /**
     * A depth scene in a window drawn with OpenGL, ready to run on the main thread.
     *
     * @param platform The LWJGL platform, with the renderer attached.
     * @param wiring The loop wiring, which runs the scene.
     * @param play The scene.
     * @param input The state of the keyboard, advanced once per step.
     * @param font The font of the game, released by {@link #close()}.
     * @since 11.0.0
     */
    public record Game(LwjglPlatform platform, GameWiring wiring, DepthPlay play, InputState input, DepthFont font)
    {
        /**
         * Wires the game on the platform and its renderer: the font, the image cache and the scene on the texture
         * store of the renderer, the GLFW keyboard attached to the input state, and the loop wiring.
         *
         * @param platform The LWJGL platform, not started.
         * @param backend The renderer attached to the platform.
         * @param clock The clock of the loop.
         * @param log The log of the game.
         * @param factory The creation of the scene.
         * @return The game.
         */
        static Game wire(LwjglPlatform platform,
                         GlRenderBackend backend,
                         Clock clock,
                         Log log,
                         DepthPlayFactory factory)
        {
            final GameWiring wiring = new GameWiring(platform,
                                                     backend,
                                                     DepthDesktop.COMMANDS,
                                                     LoopConfig.DEFAULT,
                                                     clock,
                                                     log);
            final DepthFont font = DepthFont.load(backend.getTextureStore());
            final DepthPlay play = factory.create(DepthArt.createCache(backend.getTextureStore()),
                                                  backend.getTextureStore(),
                                                  font.font());
            final InputState input = new InputState(DepthKeys.createBindings());
            wiring.addInput(input);
            new GlfwInput(platform, wiring.getInbox()).attach(input);
            return new Game(platform, wiring, play, input, font);
        }

        /**
         * Opens the window and runs the loop on the calling thread until the window is closed, then closes the scene
         * and releases the font.
         */
        public void run()
        {
            wiring.start(new DepthPlayScene(play, input, wiring.getCommands()));
            close();
        }

        /**
         * Leaves the wiring and closes the scene, which releases its images, then releases the font.
         */
        public void close()
        {
            wiring.close();
            play.close();
            font.release();
        }
    }
}
