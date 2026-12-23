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
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.composition.GameWiring;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.awt.AwtInput;
import com.b3dgs.lionengine.input.sdl.SdlGamepads;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.awt.AwtPlatform;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.runtime.Clock;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * Moves a square with the keyboard or any gamepad in a desktop window, showing the gamepad slots and their hot-plug
 * (REQ-IN-002, REQ-IN-004, REQ-IN-005, REQ-DOC-001, ADR-0099, ADR-0121).
 *
 * <p>
 * The wiring of the gamepads: create the {@link AwtPlatform}, its renderer and the {@link GameWiring}, then, before the
 * start, the {@link AwtInput} of the platform and the {@link SdlGamepads} with the loop's inbox, and attach the
 * keyboard and every gamepad slot to the game's {@link InputState}: one player, any device. The gamepad adapter reads
 * SDL on a thread of its own and posts to the inbox; the wiring advances the state, then the scene
 * ({@link GamepadSquare}), which moves the square and logs each gamepad plugged in or out. Plug a gamepad in or out
 * while it runs: the marks at the top light up for the connected devices, keyboard first, then slots {@code 1} to
 * {@code 4}. Close the window to stop; the gamepads are closed after.
 * Where SDL cannot start, the square is played with the keyboard alone ({@link SdlGamepads#openOrNone}).
 * </p>
 *
 * @since 11.0.0
 */
public final class GamepadDesktop
{
    /** Logical frame width in pixels. */
    public static final int WIDTH = 320;
    /** Logical frame height in pixels. */
    public static final int HEIGHT = 240;

    /** Commands of one frame: the square and the marks. */
    private static final int COMMANDS = 16;

    /**
     * Private constructor.
     */
    private GamepadDesktop()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the game in a desktop window, ready to run.
     *
     * @param log The log of the game, at level {@link LogLevel#INFO} or finer to see the hot-plug.
     * @return The game.
     * @throws IllegalStateException If the environment has no display.
     */
    public static Game create(Log log)
    {
        final AwtPlatform platform = new AwtPlatform(WIDTH,
                                                     HEIGHT,
                                                     DisplayRequest.of(ScreenMode.WINDOWED),
                                                     log.getSink());
        final AwtRenderBackend backend = new AwtRenderBackend(platform);
        return Game.wire(platform, backend, System::nanoTime, log);
    }

    /**
     * Opens the window and runs the game until the window is closed.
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
     * Attaches the keyboard and every gamepad slot to the state of the square.
     *
     * @param state The state.
     * @param keyboard The keyboard and mouse.
     * @param gamepads The gamepad slots.
     * @return The devices, keyboard first, then the slots in index order.
     */
    static List<InputDevice> attach(InputState state, AwtInput keyboard, SdlGamepads gamepads)
    {
        final List<InputDevice> devices = new ArrayList<>();
        devices.add(keyboard);
        for (int slot = 0; slot < gamepads.getGamepadCount(); slot++)
        {
            devices.add(gamepads.getGamepad(slot));
        }
        for (int i = 0; i < devices.size(); i++)
        {
            devices.get(i).attach(state);
        }
        return devices;
    }

    /**
     * The game of the example, ready to run.
     *
     * @param platform The platform, with the {@link AwtSurface} capability.
     * @param wiring The loop wiring, which runs the scene.
     * @param keyboard The keyboard and mouse, attached to the state of the square.
     * @param gamepads The gamepad slots, attached to the state of the square.
     * @param square The scene of the square.
     * @since 11.0.0
     */
    public record Game(Platform platform,
                       GameWiring wiring,
                       AwtInput keyboard,
                       SdlGamepads gamepads,
                       GamepadSquare square)
        implements AutoCloseable
    {
        /**
         * Wires the game on a platform with the {@link AwtSurface} capability and its renderer: the input state of
         * {@link GamepadSquare#BINDINGS}, the keyboard and the gamepad slots attached to it, the scene and the loop
         * wiring.
         *
         * @param platform The platform, not started.
         * @param backend The renderer attached to the platform.
         * @param clock The clock of the loop.
         * @param log The log of the game.
         * @return The game.
         * @throws IllegalArgumentException If the platform has no {@link AwtSurface}.
         */
        static Game wire(Platform platform, RenderBackend backend, Clock clock, Log log)
        {
            final InputState state = new InputState(GamepadSquare.BINDINGS);
            final GameWiring wiring = new GameWiring(platform, backend, COMMANDS, LoopConfig.DEFAULT, clock, log);
            wiring.addInput(state);
            final AwtInput keyboard = new AwtInput(platform, wiring.getInbox());
            final SdlGamepads gamepads = SdlGamepads.openOrNone(platform, wiring.getInbox(), log);
            final GamepadSquare square = new GamepadSquare(backend.getTextureStore(),
                                                           wiring.getCommands(),
                                                           state,
                                                           attach(state, keyboard, gamepads),
                                                           log,
                                                           WIDTH,
                                                           HEIGHT);
            return new Game(platform, wiring, keyboard, gamepads, square);
        }

        /**
         * Opens the window, runs the loop until the window is closed, then exits the scene, which releases its
         * textures. The scene is left on the calling thread once the runtime thread has ended.
         */
        public void run()
        {
            wiring.start(square);
            wiring.close();
        }

        /**
         * Closes the gamepads: their thread stops and SDL quits.
         */
        @Override
        public void close()
        {
            gamepads.close();
        }
    }
}
