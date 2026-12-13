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

import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.lwjgl.LwjglPlatform;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.runtime.SceneManager;

/**
 * Shows {@link MovingRectangle} in a desktop window drawn with OpenGL, with the LWJGL platform and the OpenGL renderer
 * (REQ-PLATFORM-001, REQ-FE-002, REQ-DOC-001, ADR-0124).
 *
 * <p>
 * The scene of {@code MovingRectangleDesktop} unchanged, on other desktop modules: the {@link LwjglPlatform} owns a
 * GLFW window with an OpenGL 2.1 context and runs the loop on the thread that starts it, and the
 * {@link GlRenderBackend} presents the logical frame of 320 by 240 pixels, scaled to the window with {@code FIT}
 * scaling. Resize the window to see the scaling; close it to stop the game.
 * </p>
 *
 * <p>
 * Launch it on the main thread, and on macOS with the JVM option {@code -XstartOnFirstThread}, without which GLFW
 * refuses to start. LWJGL needs no other option on a Java 21 runtime; on a later one, launch with
 * {@code -Djdk.util.jar.version=21}, which keeps the JNI bindings of LWJGL (they allocate nothing), and with
 * {@code --enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow}, which silence the JDK warnings
 * (ADR-0393).
 * </p>
 *
 * @since 11.0.0
 */
public final class MovingRectangleLwjgl
{
    /** Logical frame width in pixels. */
    public static final int WIDTH = 320;
    /** Logical frame height in pixels. */
    public static final int HEIGHT = 240;

    /** Initial capacity of the command buffer. */
    private static final int COMMANDS = 16;

    /**
     * Private constructor.
     */
    private MovingRectangleLwjgl()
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
        final LwjglPlatform platform = new LwjglPlatform(WIDTH,
                                                         HEIGHT,
                                                         new DisplayRequest(ScreenMode.WINDOWED,
                                                                            null,
                                                                            null,
                                                                            ScalingPolicy.FIT,
                                                                            List.of()),
                                                         log.getSink());
        final GlRenderBackend renderer = new GlRenderBackend(platform, new Resources());
        platform.attach(renderer);
        ExampleWindow.apply(platform);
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
     * The game of the example, ready to run.
     *
     * @param platform The LWJGL platform, with the renderer attached.
     * @param loop The game loop.
     * @param scenes The scenes, the square being active once the loop has started.
     * @param square The scene of the square.
     * @since 11.0.0
     */
    public record Game(LwjglPlatform platform, GameLoop loop, SceneManager scenes, MovingRectangle square)
    {
        /**
         * Wires the game on the platform and its renderer: the scene draws into a command buffer that the render
         * callback clears, fills and presents each frame.
         *
         * @param platform The LWJGL platform.
         * @param renderer The renderer attached to the platform.
         * @param log The log of the game.
         * @return The game.
         */
        static Game wire(LwjglPlatform platform, GlRenderBackend renderer, Log log)
        {
            final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, COMMANDS);
            final SceneManager scenes = new SceneManager();
            final MovingRectangle square = new MovingRectangle(renderer.getTextureStore(), commands, WIDTH, HEIGHT);
            scenes.switchTo(square);
            final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, log, scenes, (alpha, delta) ->
            {
                commands.clear();
                scenes.render(alpha, delta);
                renderer.present(commands);
            });
            return new Game(platform, loop, scenes, square);
        }

        /**
         * Opens the window and runs the loop on the calling thread until the window is closed, then exits the scene,
         * which releases its texture; the context is gone by then, so the release only forgets it.
         */
        public void run()
        {
            platform.start(loop, loop.getInbox());
            scenes.clear();
        }
    }
}
