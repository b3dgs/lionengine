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

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.composition.GameWiring;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.lwjgl.LwjglPlatform;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;

/**
 * Shows {@link MovingRectangle} through the filters of {@link CrtExample} in a desktop window drawn with OpenGL: the
 * standard CRT tuned by the game and its interlace filter with a vertex stage, on the LWJGL platform and the OpenGL
 * renderer (REQ-FILTER-005, REQ-FILTER-006, REQ-DOC-001, ADR-0124, ADR-0131).
 *
 * <p>
 * The game of {@link MovingRectangleDesktop}, with the interlace registered and the CRT tuned before the platform
 * starts, and the chain {@link CrtExample#CHAIN} in the first display request. The shaders of the interlace are read
 * from the classes through {@link CrtExample#createResources()}: the renderer needs them at its creation, so the game
 * writes its launch itself, with {@link GameWiring}. Launch it as {@link MovingRectangleLwjgl}: on the main thread, and
 * on macOS with the JVM option {@code -XstartOnFirstThread}.
 * </p>
 *
 * @since 11.0.0
 */
public final class CrtLwjgl
{
    /**
     * Private constructor.
     */
    private CrtLwjgl()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the game on the calling thread, which must be the main thread: a platform requesting the chain of the
     * example, the renderer with the filters registered and attached, the scene and the loop, ready to run on that
     * thread.
     *
     * @param log The log of the game.
     * @return The game.
     * @throws IllegalStateException If GLFW cannot start (no display, natives missing, on macOS a JVM without
     *             {@code -XstartOnFirstThread}).
     */
    public static Game create(Log log)
    {
        final LwjglPlatform platform = new LwjglPlatform(MovingRectangleDesktop.WIDTH,
                                                         MovingRectangleDesktop.HEIGHT,
                                                         DisplayRequest.of(ScreenMode.WINDOWED)
                                                                       .withFilters(CrtExample.CHAIN),
                                                         log.getSink());
        final GlRenderBackend renderer = new GlRenderBackend(platform, CrtExample.createResources());
        CrtExample.register(renderer);
        return Game.wire(platform, renderer, log);
    }

    /**
     * Opens the window and runs the game until the window is closed.
     *
     * @param args Unused.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        create(new Log()).run();
    }

    /**
     * The square through filters in a window drawn with OpenGL, ready to run on the main thread.
     *
     * @param platform The LWJGL platform, with the renderer attached.
     * @param wiring The loop wiring, which runs the scene.
     * @param square The scene of the square.
     * @since 11.0.0
     */
    public record Game(LwjglPlatform platform, GameWiring wiring, MovingRectangle square)
    {
        /** Initial capacity of the command buffer. */
        private static final int COMMANDS = 16;

        /**
         * Wires the game on the platform and its renderer, for this example and {@link LibretroLwjgl}: the scene draws
         * into the command buffer of the loop wiring.
         *
         * @param platform The LWJGL platform, not started.
         * @param renderer The renderer of the platform, its filters registered.
         * @param log The log of the game.
         * @return The game.
         */
        static Game wire(LwjglPlatform platform, GlRenderBackend renderer, Log log)
        {
            final GameWiring wiring = new GameWiring(platform, renderer, COMMANDS, log);
            final MovingRectangle square = new MovingRectangle(renderer.getTextureStore(),
                                                               wiring.getCommands(),
                                                               MovingRectangleDesktop.WIDTH,
                                                               MovingRectangleDesktop.HEIGHT);
            return new Game(platform, wiring, square);
        }

        /**
         * Opens the window and runs the loop on the calling thread until the window is closed, then exits the scene,
         * which releases its texture.
         */
        public void run()
        {
            wiring.start(square);
            wiring.close();
        }
    }
}
