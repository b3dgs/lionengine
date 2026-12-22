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
package com.b3dgs.lionengine.examples.tutorial.platformer;

import java.util.Collections;
import java.util.function.Function;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.javasound.JavaSoundBackend;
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
 * Plays the {@link Platformer} in a desktop window: the AWT platform and renderer, the keyboard of the window, and the
 * Java Sound backend (REQ-DOC-001, ADR-0350).
 *
 * <p>
 * The game is drawn in a logical frame of {@link Platformer#WIDTH} by {@link Platformer#HEIGHT} pixels, and the window
 * shows it {@link #ZOOM} times larger, scaled to fit. Keys: the arrows or A and D to run, the space bar, up or W to
 * jump. Close the window to stop the game.
 * </p>
 *
 * @since 11.0.0
 */
public final class PlatformerDesktop
{
    /** Size of a pixel of the logical frame in the window, in screen pixels. */
    public static final int ZOOM = 2;

    /**
     * Private constructor.
     */
    private PlatformerDesktop()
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
        final AwtPlatform platform = new AwtPlatform(Platformer.WIDTH,
                                                     Platformer.HEIGHT,
                                                     new DisplayRequest(ScreenMode.WINDOWED,
                                                                        null,
                                                                        new WindowSize(Platformer.WIDTH * ZOOM,
                                                                                       Platformer.HEIGHT * ZOOM),
                                                                        ScalingPolicy.FIT,
                                                                        Collections.emptyList()),
                                                     log.getSink());
        return Game.wire(platform,
                         new AwtRenderBackend(platform),
                         System::nanoTime,
                         log,
                         inbox -> JavaSoundBackend.openOrSilent(inbox, log));
    }
    // #endregion desktop-main

    /**
     * The game, ready to run.
     *
     * @param platformer The game, on a platform with the {@link AwtSurface} capability.
     * @param audio The audio backend, closed by {@link #run()}.
     * @since 11.0.0
     */
    public record Game(Platformer platformer, AudioBackend audio)
    {
        // #region desktop-wire
        /**
         * Wires the game: the platform and its renderer, the keyboard of the window feeding the input state of the
         * player through the inbox of the loop, and the audio backend opened on the same inbox.
         *
         * @param platform The platform, with the {@link AwtSurface} capability, not started.
         * @param backend The renderer of the platform, attached by the wiring of the game.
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
            final Platformer platformer = Platformer.create(platform,
                                                            backend,
                                                            Platformer.createResources(),
                                                            LoopConfig.DEFAULT,
                                                            clock,
                                                            log);
            new AwtInput(platform, platformer.getInbox()).attach(platformer.getInput());
            final AudioBackend audio = opener.apply(platformer.getInbox());
            platformer.attachAudio(audio);
            return new Game(platformer, audio);
        }
        // #endregion desktop-wire

        /**
         * Opens the window and runs the loop until the window is closed, then leaves the scene, releases the level,
         * the images and the sounds, and closes the audio backend, on the calling thread once the runtime thread has
         * ended.
         */
        public void run()
        {
            platformer.start();
            platformer.close();
            audio.close();
        }
    }
}
