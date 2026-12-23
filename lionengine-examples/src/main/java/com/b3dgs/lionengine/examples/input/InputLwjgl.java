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

import java.nio.charset.StandardCharsets;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.composition.GameWiring;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.glfw.GlfwInput;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.lwjgl.LwjglPlatform;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.runtime.Clock;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * Plays the {@link Hero} of {@link InputExample} with the keyboard and mouse of a window drawn with OpenGL: the GLFW
 * adapter on the LWJGL platform (REQ-IN-002, REQ-IN-003, REQ-IN-004, REQ-DOC-001, ADR-0124, ADR-0129).
 *
 * <p>
 * The game of {@link InputDesktop}, its bindings, hero and log unchanged, wired on the {@link LwjglPlatform} instead
 * of the AWT one: create the platform and its renderer, create the {@link GameWiring}, then the {@link GlfwInput} of
 * the platform with the loop's inbox, before the start, and attach it to the game's {@link InputState}. GLFW calls
 * the adapter on the loop thread while the platform handles the window events, at the start of each frame; the adapter
 * maps the keys (by position) and the mouse buttons to engine codes and posts them, with the mouse position in device
 * pixels, to the inbox, whose delivery applies them to the state at the start of the iteration of that frame. The
 * bindings file of {@link InputExample} decides which keys and buttons play it ({@code SPACE} or {@code UP} jumps, the
 * left {@code CONTROL} or the left mouse button fires at the mouse position, {@code LEFT}/{@code A} and
 * {@code RIGHT}/{@code D} walk). Nothing but an empty frame is drawn; the hero is logged. Close the window to stop.
 * Launch it as {@code MovingRectangleLwjgl}: the main thread, and on macOS the JVM option
 * {@code -XstartOnFirstThread}.
 * </p>
 *
 * @since 11.0.0
 */
public final class InputLwjgl
{
    /** Logical frame width in pixels. */
    public static final int WIDTH = InputDesktop.WIDTH;
    /** Logical frame height in pixels. */
    public static final int HEIGHT = InputDesktop.HEIGHT;

    /**
     * Private constructor.
     */
    private InputLwjgl()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the game on the main thread: the LWJGL platform with the OpenGL renderer attached, the hero, the loop and
     * the keyboard and mouse, ready to run on that thread.
     *
     * @param log The log of the game, at level {@link LogLevel#INFO} or finer to see the hero.
     * @return The game.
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
     * @param platform The platform, with the renderer attached.
     * @param wiring The loop wiring, which runs the scene.
     * @param input The keyboard and mouse, attached to the hero's input state.
     * @param hero The hero.
     * @param scene The scene that runs the hero.
     * @since 11.0.0
     */
    public record Game(LwjglPlatform platform, GameWiring wiring, GlfwInput input, Hero hero, Scene scene)
    {
        /**
         * Wires the game on the platform: the input state of the bindings of {@link InputExample}, the hero, the loop
         * wiring presenting an empty frame, and the keyboard and mouse attached to the state.
         *
         * @param platform The platform, not started.
         * @param backend The renderer attached to the platform.
         * @param clock The clock of the loop.
         * @param log The log of the game.
         * @return The game.
         */
        static Game wire(LwjglPlatform platform, GlRenderBackend backend, Clock clock, Log log)
        {
            final byte[] bindings = InputExample.BINDINGS.getBytes(StandardCharsets.UTF_8);
            final InputState state = new InputState(InputExample.load(bindings, "bindings.json"));
            final Hero hero = new Hero(state);
            final GameWiring wiring = new GameWiring(platform,
                                                     backend,
                                                     InputDesktop.COMMANDS,
                                                     LoopConfig.DEFAULT,
                                                     clock,
                                                     log);
            final GlfwInput input = new GlfwInput(platform, wiring.getInbox());
            input.attach(state);
            return new Game(platform, wiring, input, hero, new InputDesktop.Reporter(hero, log));
        }

        /**
         * Opens the window and runs the loop on the calling thread until the window is closed.
         */
        public void run()
        {
            wiring.start(scene);
            wiring.close();
        }
    }
}
