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
package com.b3dgs.lionengine.examples.tutorial.tictactoe;

import java.util.Collections;
import java.util.function.Function;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.javasound.JavaSoundBackend;
import com.b3dgs.lionengine.composition.GameWiring;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.awt.AwtInput;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.WindowSize;
import com.b3dgs.lionengine.platform.awt.AwtPlatform;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.runtime.Clock;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * Plays {@link TicTacToeScene} in a desktop window: the AWT platform and renderer, the keyboard and mouse of the
 * window, and the Java Sound backend (REQ-DOC-001, ADR-0350).
 *
 * <p>
 * The game is drawn in a logical frame of {@link BoardView#WIDTH} by {@link BoardView#HEIGHT} pixels, and the window
 * shows it {@link #ZOOM} times larger, scaled to fit. The images and the sounds are packaged next to the classes
 * ({@link TicTacToeScene#createResources()}). Close the window to stop the game.
 * </p>
 *
 * @since 11.0.0
 */
public final class TicTacToeDesktop
{
    /** Size of a pixel of the logical frame in the window, in screen pixels. */
    public static final int ZOOM = 4;

    /** Initial capacity of the command buffer: the background, the pieces and the letters. */
    private static final int COMMANDS = 64;

    /**
     * Private constructor.
     */
    private TicTacToeDesktop()
    {
        throw new UnsupportedOperationException();
    }

    // #region desktop-main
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
     * Creates the game in a desktop window, with the Java Sound backend, ready to run.
     *
     * @param log The log of the game.
     * @return The game.
     * @throws IllegalStateException If the environment has no display; without sound line the game is silent.
     */
    public static Game create(Log log)
    {
        return create(log, inbox -> JavaSoundBackend.openOrSilent(inbox, log));
    }

    /**
     * Creates the game in a desktop window on an audio backend, for the tests.
     *
     * @param log The log of the game.
     * @param audio Opens the audio backend on the inbox of the loop.
     * @return The game.
     * @throws IllegalStateException If the environment has no display.
     */
    static Game create(Log log, Function<Inbox, AudioBackend> audio)
    {
        final AwtPlatform platform = new AwtPlatform(BoardView.WIDTH,
                                                     BoardView.HEIGHT,
                                                     new DisplayRequest(ScreenMode.WINDOWED,
                                                                        null,
                                                                        new WindowSize(BoardView.WIDTH * ZOOM,
                                                                                       BoardView.HEIGHT * ZOOM),
                                                                        ScalingPolicy.FIT,
                                                                        Collections.emptyList()),
                                                     log.getSink());
        final AwtRenderBackend backend = new AwtRenderBackend(platform);
        return Game.wire(platform, backend, System::nanoTime, log, audio);
    }
    // #endregion desktop-main

    /**
     * The game, ready to run.
     *
     * @param platform The platform, with the {@link AwtSurface} capability and the renderer attached.
     * @param wiring The loop wiring, which runs the scene.
     * @param scene The scene of the game.
     * @param audio The audio backend, closed by {@link #run()}.
     * @since 11.0.0
     */
    public record Game(Platform platform, GameWiring wiring, TicTacToeScene scene, AudioBackend audio)
    {
        // #region desktop-wire
        /**
         * Wires the game: the wiring runs the loop, whose render callback clears the command buffer, lets the scene
         * fill it and presents it; the keyboard and mouse of the window feed the input state of the scene through the
         * inbox of the loop; the audio backend is opened on the same inbox, and the wiring pauses its sounds while the
         * application is in the background.
         *
         * @param platform The platform, with the {@link AwtSurface} capability, not started.
         * @param backend The renderer attached to the platform.
         * @param clock The clock of the loop.
         * @param log The log of the game.
         * @param opener Opens the audio backend on the inbox of the loop.
         * @return The game.
         * @throws IllegalArgumentException If the platform has no {@link AwtSurface}.
         */
        static Game wire(Platform platform,
                         RenderBackend backend,
                         Clock clock,
                         Log log,
                         Function<Inbox, AudioBackend> opener)
        {
            final GameWiring wiring = new GameWiring(platform, backend, COMMANDS, LoopConfig.DEFAULT, clock, log);
            final InputState input = new InputState(BoardInput.bindings());
            new AwtInput(platform, wiring.getInbox()).attach(input);
            final AudioBackend audio = opener.apply(wiring.getInbox());
            final Audio sounds = new Audio(audio);
            wiring.attachAudio(sounds);
            final TicTacToeScene scene = new TicTacToeScene(TicTacToeScene.createResources(),
                                                            backend.getTextureStore(),
                                                            wiring.getCommands(),
                                                            sounds,
                                                            input);
            return new Game(platform, wiring, scene, audio);
        }
        // #endregion desktop-wire

        /**
         * Opens the window, runs the loop until the window is closed, then leaves the scene, which releases the images
         * and the sounds, and closes the audio backend. The scene is left on the calling thread once the runtime
         * thread has ended.
         */
        public void run()
        {
            wiring.start(scene);
            wiring.close();
            audio.close();
        }
    }
}
