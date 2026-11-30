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
package com.b3dgs.lionengine.showcase.rally;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.audio.javasound.JavaSoundBackend;
import com.b3dgs.lionengine.input.awt.AwtInput;
import com.b3dgs.lionengine.platform.awt.AwtPlatform;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;

/**
 * Neon Rally on the desktop: a window, the keyboard and the mouse, and Java Sound (REQ-DOC-001).
 *
 * <p>
 * The wiring of a desktop game: create the {@link AwtPlatform} with the logical frame size and the first display
 * request (a window twice the frame), attach the {@link AwtRenderBackend}, create the {@link Game}, attach the
 * {@link AwtInput} of the platform to the game's input state, and open Java Sound on the loop's inbox; without a sound
 * device the game plays silently. {@link #main()} then runs the game until the window is closed or the player quits.
 * </p>
 *
 * @since 11.0.0
 */
public final class NeonRally
{
    /** Message logged without a sound device. */
    private static final String NO_SOUND = "No sound device, the game plays silently:";

    /**
     * Private constructor.
     */
    private NeonRally()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Opens the window and runs the game. A Java 25 launch entry point, without arguments.
     *
     * @throws IllegalStateException If the environment has no display.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main()
    {
        final Log log = new Log();
        final AwtPlatform platform = new AwtPlatform(Game.WIDTH, Game.HEIGHT, Display.initialRequest(), log.getSink());
        final AwtRenderBackend renderer = new AwtRenderBackend(platform);
        platform.attach(renderer);
        final Game game = Game.create(platform, renderer, System::nanoTime, log, System.nanoTime());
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
}
