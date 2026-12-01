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
package com.b3dgs.lionengine.showcase;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.audio.javasound.JavaSoundBackend;
import com.b3dgs.lionengine.input.awt.AwtInput;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.awt.AwtPlatform;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;

/**
 * Runs a game of the showcase on the desktop: a window, the keyboard and the mouse, and Java Sound (REQ-DOC-001,
 * ADR-0104, ADR-0112).
 *
 * <p>
 * The wiring of a desktop game: create the {@link AwtPlatform} with the logical frame size and the first display
 * request (a window twice the frame, {@link DisplayOptions#initialRequest(int, int)}), attach the
 * {@link AwtRenderBackend}, create the game, attach the {@link AwtInput} of the platform to its input state, and open
 * Java Sound on the loop's inbox; without a sound device the game plays silently. The game then runs until the window
 * is closed or the player quits.
 * </p>
 *
 * @since 11.0.0
 */
public final class DesktopLauncher
{

    /** Message logged without a sound device. */
    private static final String NO_SOUND = "No sound device, the game plays silently:";

    /**
     * Opens the window and runs a game.
     *
     * @param width The logical frame width, in pixels.
     * @param height The logical frame height, in pixels.
     * @param factory The creation of the game.
     * @throws IllegalStateException If the environment has no display.
     */
    public static void launch(int width, int height, Factory factory)
    {
        final Log log = new Log();
        final AwtPlatform platform = new AwtPlatform(width,
                                                     height,
                                                     DisplayOptions.initialRequest(width, height),
                                                     log.getSink());
        final AwtRenderBackend renderer = new AwtRenderBackend(platform);
        platform.attach(renderer);
        final Showcase game = factory.create(platform, renderer, log);
        final AwtInput input = new AwtInput(platform, game.getInbox());
        input.attach(game.getInput());
        final JavaSoundBackend audio = openAudio(game.getInbox(), log);
        game.attach(audio);
        try
        {
            game.run();
        }
        finally
        {
            if (audio != null)
            {
                audio.close();
            }
        }
    }

    /**
     * Opens the default sound output.
     *
     * @param inbox The inbox of the loop.
     * @param log The log of the game.
     * @return The audio backend, {@code null} without a sound device.
     */
    private static JavaSoundBackend openAudio(Inbox inbox, Log log)
    {
        JavaSoundBackend audio = null;
        try
        {
            audio = new JavaSoundBackend(inbox);
        }
        catch (final IllegalStateException exception)
        {
            log.log(LogLevel.WARNING, NO_SOUND, exception);
        }
        return audio;
    }

    /**
     * Private constructor.
     */
    private DesktopLauncher()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates a game on a platform.
     *
     * @since 11.0.0
     */
    @FunctionalInterface
    public interface Factory
    {
        /**
         * Creates the game.
         *
         * @param platform The platform, with the render backend attached, not started.
         * @param renderer The render backend.
         * @param log The log of the game.
         * @return The game.
         */
        Showcase create(Platform platform, RenderBackend renderer, Log log);
    }
}
