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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.composition.GameWiring;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.sdl.SdlGamepads;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.lwjgl.LwjglPlatform;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.runtime.Clock;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * Plays {@link GamepadSquare} with gamepads in a window drawn with OpenGL: the SDL gamepads beside the LWJGL platform
 * (REQ-IN-002, REQ-IN-005, REQ-PLATFORM-001, REQ-DOC-001, ADR-0121, ADR-0124).
 *
 * <p>
 * The scene of {@code GamepadDesktop}, played here with the four gamepad slots of {@link SdlGamepads} only: the
 * keyboard of the LWJGL platform comes with its own input adapter. {@code SdlGamepads} reads the gamepads on its own
 * thread with SDL3, beside the GLFW window, and releases them when the window loses the focus, which the
 * {@link LwjglPlatform} tells its focus listeners. Launch it as {@code MovingRectangleLwjgl}: the main thread, and on
 * macOS the JVM option {@code -XstartOnFirstThread}.
 * </p>
 *
 * @since 11.0.0
 */
public final class GamepadLwjgl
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
    private GamepadLwjgl()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the game on the main thread: the LWJGL platform with the OpenGL renderer attached, the gamepads, the
     * scene and the loop, ready to run on that thread.
     *
     * @param log The log of the game, which tells the gamepads plugged in and out at the information level.
     * @return The game, to close once it ran.
     * @throws IllegalStateException If GLFW cannot start.
     */
    public static Game create(Log log)
    {
        final LwjglPlatform platform = new LwjglPlatform(WIDTH,
                                                         HEIGHT,
                                                         DisplayRequest.of(ScreenMode.WINDOWED),
                                                         log.getSink());
        final GlRenderBackend backend = new GlRenderBackend(platform);
        return Game.wire(platform, backend, System::nanoTime, log);
    }

    /**
     * Opens the window and runs the game until the window is closed, then closes the gamepads.
     *
     * @param args Unused.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        try (Game game = create(new Log()))
        {
            game.run();
        }
    }

    /**
     * Attaches the slots of the gamepads to the input state of the game.
     *
     * @param state The input state.
     * @param gamepads The gamepads.
     * @return The slots, in order.
     */
    static List<InputDevice> attach(InputState state, SdlGamepads gamepads)
    {
        final List<InputDevice> slots = new ArrayList<>();
        for (int i = 0; i < gamepads.getGamepadCount(); i++)
        {
            final InputDevice slot = gamepads.getGamepad(i);
            slot.attach(state);
            slots.add(slot);
        }
        return slots;
    }

    /**
     * The game of the example, ready to run.
     *
     * @param platform The platform, with the renderer attached.
     * @param wiring The loop wiring, which runs the scene.
     * @param gamepads The gamepads, their slots attached to the input state.
     * @param square The scene of the square.
     * @since 11.0.0
     */
    public record Game(Platform platform,
                       GameWiring wiring,
                       SdlGamepads gamepads,
                       GamepadSquare square)
        implements AutoCloseable
    {
        /**
         * Wires the game on a platform and its renderer, as {@code GamepadDesktop} does with the slots of the gamepads
         * as the only devices.
         *
         * @param platform The platform, not started.
         * @param backend The renderer attached to the platform.
         * @param clock The clock of the loop.
         * @param log The log of the game.
         * @return The game.
         */
        static Game wire(Platform platform, RenderBackend backend, Clock clock, Log log)
        {
            final InputState state = new InputState(GamepadSquare.BINDINGS);
            final GameWiring wiring = new GameWiring(platform, backend, COMMANDS, LoopConfig.DEFAULT, clock, log);
            wiring.addInput(state);
            final SdlGamepads gamepads = SdlGamepads.openOrNone(platform, wiring.getInbox(), log);
            final GamepadSquare square = new GamepadSquare(backend.getTextureStore(),
                                                           wiring.getCommands(),
                                                           state,
                                                           attach(state, gamepads),
                                                           log,
                                                           WIDTH,
                                                           HEIGHT);
            return new Game(platform, wiring, gamepads, square);
        }

        /**
         * Opens the window and runs the loop on the calling thread until the window is closed, then exits the scene.
         */
        public void run()
        {
            wiring.start(square);
            wiring.close();
        }

        /**
         * Closes the gamepads, once the loop stopped.
         */
        @Override
        public void close()
        {
            gamepads.close();
        }
    }
}
