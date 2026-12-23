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
import com.b3dgs.lionengine.input.awt.AwtInput;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.awt.AwtPlatform;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.runtime.Clock;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * Plays the {@link Hero} of {@link InputExample} with the keyboard and mouse of a desktop window (REQ-IN-002,
 * REQ-IN-003, REQ-IN-004, REQ-DOC-001, ADR-0097, ADR-0098).
 *
 * <p>
 * The wiring of an input adapter: create the {@link AwtPlatform}, its renderer and the {@link GameWiring}, then the
 * {@link AwtInput} of the platform with the loop's inbox, before the start, and attach it to the game's {@link
 * InputState}. AWT calls the adapter on its event thread; the adapter maps the keys and buttons to engine codes and
 * posts them to the inbox, whose delivery applies them to the state at the start of each iteration. The scene advances
 * the state, then runs the hero ({@link Hero#update(double)}), and logs each jump and shot, the aim of each shot (the
 * mouse position in logical-frame pixels, converted by the adapter from the window with the inverse of the {@code FIT}
 * scaling), and the position where the hero stops. The game reads actions only: the bindings file of {@link
 * InputExample} decides which keys and buttons play it ({@code SPACE} or {@code UP} jumps, the left {@code CONTROL} or
 * the left mouse button fires, {@code LEFT}/{@code A} and {@code RIGHT}/{@code D} walk, through the analog "move").
 * Nothing is drawn; close the window to stop.
 * </p>
 *
 * @since 11.0.0
 */
public final class InputDesktop
{
    /** Logical frame width in pixels. */
    public static final int WIDTH = 320;
    /** Logical frame height in pixels. */
    public static final int HEIGHT = 240;

    /** Initial capacity of the command buffer: no command is drawn. */
    static final int COMMANDS = 1;

    /**
     * Private constructor.
     */
    private InputDesktop()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the game in a desktop window, ready to run.
     *
     * @param log The log of the game, at level {@link LogLevel#INFO} or finer to see the hero.
     * @return The game.
     * @throws IllegalStateException If the environment has no display.
     */
    public static Game create(Log log)
    {
        final AwtPlatform platform = new AwtPlatform(WIDTH,
                                                     HEIGHT,
                                                     DisplayRequest.of(ScreenMode.WINDOWED),
                                                     log.getSink());
        return Game.wire(platform, new AwtRenderBackend(platform), System::nanoTime, log);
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
     * @param platform The platform, with the {@link AwtSurface} capability.
     * @param wiring The loop wiring, which runs the scene.
     * @param input The keyboard and mouse, attached to the hero's input state.
     * @param hero The hero.
     * @param scene The scene that runs the hero.
     * @since 11.0.0
     */
    public record Game(Platform platform, GameWiring wiring, AwtInput input, Hero hero, Scene scene)
    {
        /**
         * Wires the game on a platform with the {@link AwtSurface} capability: the input state of the bindings of
         * {@link InputExample}, the hero, the loop wiring and the keyboard and mouse attached to the state.
         *
         * @param platform The platform, not started.
         * @param backend The render backend of the platform.
         * @param clock The clock of the loop.
         * @param log The log of the game.
         * @return The game.
         * @throws IllegalArgumentException If the platform has no {@link AwtSurface}.
         */
        static Game wire(Platform platform, RenderBackend backend, Clock clock, Log log)
        {
            final byte[] bindings = InputExample.BINDINGS.getBytes(StandardCharsets.UTF_8);
            final InputState state = new InputState(InputExample.load(bindings, "bindings.json"));
            final Hero hero = new Hero(state);
            final GameWiring wiring = new GameWiring(platform, backend, COMMANDS, LoopConfig.DEFAULT, clock, log);
            final AwtInput input = new AwtInput(platform, wiring.getInbox());
            input.attach(state);
            return new Game(platform, wiring, input, hero, new Reporter(hero, log));
        }

        /**
         * Opens the window and runs the loop until the window is closed.
         */
        public void run()
        {
            wiring.start(scene);
            wiring.close();
        }
    }

    /**
     * Scene that runs the hero, which advances its input state, then logs what changed; shared with
     * {@link InputLwjgl}. It draws nothing.
     */
    static final class Reporter implements Scene
    {
        /** Centimeters per meter, for the log. */
        private static final double CENTIMETERS_PER_METER = 100.0;

        /** The hero. */
        private final Hero hero;
        /** The log. */
        private final Log log;
        /** Jumps at the last step. */
        private int jumps;
        /** Shots at the last step. */
        private int shots;
        /** Position at the last step, in meters. */
        private double x;
        /** Whether the hero moved at the last step. */
        private boolean walking;

        /**
         * Creates the reporter.
         *
         * @param hero The hero.
         * @param log The log.
         */
        Reporter(Hero hero, Log log)
        {
            this.hero = hero;
            this.log = log;
        }

        @Override
        public void enter()
        {
            // Nothing to load.
        }

        @Override
        public void render(double alpha, double unscaledDeltaSeconds)
        {
            // Nothing drawn: the example logs the hero.
        }

        @Override
        public void exit()
        {
            // Nothing to release.
        }

        @Override
        public void update(double stepSeconds)
        {
            hero.update(stepSeconds);
            if (hero.getJumps() != jumps)
            {
                jumps = hero.getJumps();
                log.log(LogLevel.INFO, "Hero jumps:", jumps);
            }
            if (hero.getShots() != shots)
            {
                shots = hero.getShots();
                log.log(LogLevel.INFO, "Hero shots:", shots);
                log.log(LogLevel.INFO, "Hero aim in pixels:", Math.round(hero.getAimX()), Math.round(hero.getAimY()));
            }
            final boolean moved = Double.compare(x, hero.getX()) != 0;
            x = hero.getX();
            if (walking && !moved)
            {
                log.log(LogLevel.INFO, "Hero x in centimeters:", Math.round(x * CENTIMETERS_PER_METER));
            }
            walking = moved;
        }
    }
}
