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
package com.b3dgs.lionengine.examples.ui;

import java.util.Collections;
import java.util.concurrent.atomic.AtomicReference;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.awt.AwtInput;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.awt.AwtPlatform;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.Clock;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.runtime.SceneManager;

/**
 * Plays the {@link MenuDemoScene} in a desktop window with the keyboard and the mouse: a title menu, an options page
 * with every kind of widget, a load page with a list of save slots and a pause dialog over the game, framed by
 * nine-slice images generated for the example (REQ-UI-001 to REQ-UI-006, REQ-DOC-001, ADR-0198, ADR-0222).
 *
 * <p>
 * The wiring of {@code InventoryDesktop}: the AWT platform and its renderer, the {@link AwtInput} of the platform
 * attached to the input state of the scene, the scene drawing into a command buffer that the render callback clears,
 * fills and presents each frame, and the quit button of the menus stopping the loop. Arrows: move and change a value;
 * enter or space: confirm; escape: back, or pause while playing; the mouse hovers, clicks and drags the sliders and the
 * list. A gamepad is read through the same bindings once its slot is attached ({@code GamepadDesktop}). Close the
 * window or choose quit to stop.
 * </p>
 *
 * @since 11.0.0
 */
public final class MenuDesktop
{
    /** Initial capacity of the command buffer. */
    private static final int COMMANDS = 512;

    /**
     * Private constructor.
     */
    private MenuDesktop()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the game in a desktop window, ready to run.
     *
     * @param log The log of the game.
     * @return The game.
     * @throws IllegalStateException If the environment has no display.
     */
    public static Game create(Log log)
    {
        final AwtPlatform platform = new AwtPlatform(MenuDemoScene.WIDTH,
                                                     MenuDemoScene.HEIGHT,
                                                     new DisplayRequest(ScreenMode.WINDOWED,
                                                                        null,
                                                                        null,
                                                                        ScalingPolicy.FIT,
                                                                        Collections.emptyList()),
                                                     log.getSink());
        final AwtRenderBackend backend = new AwtRenderBackend(platform);
        platform.attach(backend);
        return Game.wire(platform, backend, System::nanoTime, log);
    }

    /**
     * Opens the window and runs the game until the window is closed or quit is chosen. A Java 25 launch entry point,
     * without arguments.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main()
    {
        create(new Log()).run();
    }

    /**
     * A capture of the logical frame requested from another thread, taken by the render callback right after the next
     * present ({@link RenderBackend#capture(FrameSource, int[])}), for a screen capture of the example.
     *
     * @since 11.0.0
     */
    public static final class FrameCapture
    {
        /** The array of the requested capture, {@code null} for none. */
        private final AtomicReference<int[]> requested = new AtomicReference<>();
        /** The array of the last capture taken, {@code null} for none. */
        private final AtomicReference<int[]> taken = new AtomicReference<>();

        /**
         * Creates a capture without request.
         */
        FrameCapture()
        {
            super();
        }

        /**
         * Requests a capture of the logical frame after the next present; any thread.
         *
         * @param target The array of the pixels, of at least the width times the height of the frame, written on the
         *            runtime thread.
         */
        public void request(int[] target)
        {
            taken.set(null);
            requested.set(target);
        }

        /**
         * Tells whether the requested capture was taken; any thread.
         *
         * @param target The array given to {@link #request(int[])}.
         * @return {@code true} once its pixels are written.
         */
        public boolean isTaken(int[] target)
        {
            return taken.get() == target;
        }

        /**
         * Takes the requested capture, if any, right after a present; runtime thread.
         *
         * @param backend The render backend that presented the frame.
         */
        void afterPresent(RenderBackend backend)
        {
            final int[] target = requested.getAndSet(null);
            if (target != null)
            {
                backend.capture(FrameSource.LOGICAL, target);
                taken.set(target);
            }
        }
    }

    /**
     * The game of the example, ready to run.
     *
     * @param platform The platform, with the {@link AwtSurface} capability and the renderer attached.
     * @param loop The game loop.
     * @param scenes The scenes, the menus being active once the loop has started.
     * @param scene The scene of the menus.
     * @param input The keyboard and mouse, attached to the input state of the scene.
     * @param capture The capture of a frame, requested by a test for the screen capture of the example.
     * @since 11.0.0
     */
    public record Game(Platform platform,
                       GameLoop loop,
                       SceneManager scenes,
                       MenuDemoScene scene,
                       AwtInput input,
                       FrameCapture capture)
    {
        /**
         * Wires the game on a platform with the {@link AwtSurface} capability and its renderer: the input state of the
         * bindings of the menus, the keyboard and mouse attached to it, the scene drawing into a command buffer that
         * the render callback clears, fills, presents and captures on request, and the quit button stopping the loop.
         *
         * @param platform The platform, not started, with the renderer attached.
         * @param backend The renderer attached to the platform.
         * @param clock The clock of the loop.
         * @param log The log of the game.
         * @return The game.
         * @throws IllegalArgumentException If the platform has no {@link AwtSurface}.
         */
        static Game wire(Platform platform, RenderBackend backend, Clock clock, Log log)
        {
            final InputState state = new InputState(MenuDemoSetup.bindings());
            final CommandBuffer commands = new CommandBuffer(MenuDemoScene.WIDTH, MenuDemoScene.HEIGHT, COMMANDS);
            final Resources resources = MenuDemoSetup.createResources();
            final MenuDemoScene scene = new MenuDemoScene(state,
                                                          resources,
                                                          MenuDemoSetup.createCache(resources,
                                                                                    backend.getTextureStore()),
                                                          backend.getTextureStore(),
                                                          commands);
            final SceneManager scenes = new SceneManager();
            scenes.switchTo(scene);
            final FrameCapture capture = new FrameCapture();
            final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, clock, log, scenes, (alpha, delta) ->
            {
                commands.clear();
                scenes.render(alpha, delta);
                backend.present(commands);
                capture.afterPresent(backend);
            });
            scene.setQuit(loop::stop);
            final AwtInput input = new AwtInput(platform, loop.getInbox());
            input.attach(state);
            return new Game(platform, loop, scenes, scene, input, capture);
        }

        /**
         * Opens the window, runs the loop until the window is closed or quit is chosen, then exits the scene, which
         * releases its images. The scene is cleared on the calling thread once the runtime thread has ended
         * (ADR-0119).
         */
        public void run()
        {
            platform.start(loop, loop.getInbox());
            scenes.clear();
        }
    }
}
