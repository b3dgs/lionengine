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
package com.b3dgs.lionengine.examples.input;

import java.util.Collections;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.awt.AwtInput;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.awt.AwtPlatform;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.runtime.Clock;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.runtime.SceneManager;

/**
 * Shows {@link TouchTargets} in a desktop window, played with the mouse and the keys (REQ-IN-002, REQ-IN-004,
 * REQ-DOC-001, ADR-0098, ADR-0122).
 *
 * <p>
 * The desktop twin of the Android example {@code TouchTargetsAndroid}: the same scene, with the {@link AwtPlatform},
 * the {@link AwtRenderBackend} and an {@link AwtInput} attached to the input state of the scene, where Android
 * attaches an {@code AndroidInput}. The mouse is pointer {@code 0}: a click hits at the mouse, where the cursor jumps;
 * the arrows or {@code W}, {@code A}, {@code S}, {@code D} move the cursor and {@code SPACE} hits at it. Close the
 * window to stop the game.
 * </p>
 *
 * @since 11.0.0
 */
public final class TouchTargetsDesktop
{
    /** Initial capacity of the command buffer. */
    private static final int COMMANDS = 64;

    /**
     * Private constructor.
     */
    private TouchTargetsDesktop()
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
        final AwtPlatform platform = new AwtPlatform(TouchTargets.WIDTH,
                                                     TouchTargets.HEIGHT,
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
     * Opens the window and runs the game until the window is closed. A Java 25 launch entry point, without arguments.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main()
    {
        create(new Log()).run();
    }

    /**
     * The game of the example, ready to run.
     *
     * @param platform The platform, with the {@link AwtSurface} capability and the renderer attached.
     * @param loop The game loop.
     * @param scenes The scenes, the targets being active once the loop has started.
     * @param targets The scene of the targets.
     * @param input The keyboard and mouse, attached to the input state of the scene.
     * @since 11.0.0
     */
    public record Game(Platform platform, GameLoop loop, SceneManager scenes, TouchTargets targets, AwtInput input)
    {
        /**
         * Wires the game on a platform with the {@link AwtSurface} capability and its renderer: the input state of the
         * bindings of the scene, the keyboard and mouse attached to it, the scene drawing into a command buffer that
         * the render callback clears, fills and presents each frame.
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
            final InputState state = new InputState(TouchTargets.bindings());
            final CommandBuffer commands = new CommandBuffer(TouchTargets.WIDTH, TouchTargets.HEIGHT, COMMANDS);
            final TouchTargets targets = new TouchTargets(state, backend.getTextureStore(), commands);
            final SceneManager scenes = new SceneManager();
            scenes.switchTo(targets);
            final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, clock, log, scenes, (alpha, delta) ->
            {
                commands.clear();
                scenes.render(alpha, delta);
                backend.present(commands);
            });
            final AwtInput input = new AwtInput(platform, loop.getInbox());
            input.attach(state);
            return new Game(platform, loop, scenes, targets, input);
        }

        /**
         * Opens the window, runs the loop until the window is closed, then exits the scene, which releases its
         * textures.
         */
        public void run()
        {
            platform.start(loop, loop.getInbox());
            scenes.clear();
        }
    }
}
