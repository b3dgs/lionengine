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
package com.b3dgs.lionengine.composition;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.platform.LifecycleListener;
import com.b3dgs.lionengine.platform.Platform;

/**
 * Pauses the audio of a game while the application is in the background: a lifecycle listener of the
 * {@link Platform} over the game's {@link Audio} (ADR-0117 decision 3, ADR-0146 decision 2, ADR-0147, REQ-AUDIO-011,
 * REQ-PLATFORM-002).
 *
 * <p>
 * When the application goes to the background, it records whether the master pause was already on, then sets it
 * ({@link Audio#setMasterPaused(boolean)}): every voice holds where it is and the backend lets the device go (on
 * Android, the audio focus too). When the application comes back, it ends the master pause only if the master pause
 * was off before the background, so that audio the game paused itself (a pause menu) stays paused on return. A
 * foreground that follows no background, and a second background before the foreground, change nothing.
 * </p>
 *
 * <p>
 * Usage: {@link #attach(Platform, Audio)} once the audio system exists; {@link #detach()} when the game releases the
 * audio system while the platform goes on (once the loop has stopped, nothing more is told). The game keeps the
 * ownership of the platform and of the audio system; this listener holds references only.
 * </p>
 *
 * <p>
 * Threads: told on the runtime thread, the thread of the audio system (ADR-0018); attached and detached on the thread
 * that creates the platform, before the loop starts, or on the runtime thread. It allocates nothing per event.
 * </p>
 *
 * @since 11.0.0
 */
public final class BackgroundAudioPause implements LifecycleListener
{
    /**
     * Creates the background audio pause of a game and adds it to the lifecycle listeners of its platform.
     *
     * @param platform The platform of the game (never {@code null}).
     * @param audio The audio system of the game (never {@code null}).
     * @return The listener, added to the platform.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public static BackgroundAudioPause attach(Platform platform, Audio audio)
    {
        if (platform == null || audio == null)
        {
            throw new IllegalArgumentException("Platform and audio must not be null");
        }
        final BackgroundAudioPause pause = new BackgroundAudioPause(platform, audio);
        platform.addLifecycleListener(pause);
        return pause;
    }

    /** Platform the listener is added to. */
    private final Platform platform;
    /** Audio system paused in the background. */
    private final Audio audio;
    /** {@code true} from a background until the next foreground. */
    private boolean background;
    /** {@code true} if the master pause was on when the application went to the background. */
    private boolean pausedBefore;

    /**
     * Creates the listener; {@link #attach(Platform, Audio)} adds it to the platform.
     *
     * @param platform The platform of the game.
     * @param audio The audio system of the game.
     */
    private BackgroundAudioPause(Platform platform, Audio audio)
    {
        this.platform = platform;
        this.audio = audio;
    }

    /**
     * Removes this listener from the lifecycle listeners of the platform; the master pause stays as it is. No effect
     * if already detached.
     */
    public void detach()
    {
        platform.removeLifecycleListener(this);
    }

    /**
     * Sets the master pause on the background, after recording whether it was on; ends it on the foreground if it was
     * off before the background.
     *
     * @param foreground {@code false} when the application went to the background, {@code true} when it came back.
     */
    @Override
    public void onForegroundChanged(boolean foreground)
    {
        if (foreground)
        {
            enterForeground();
        }
        else
        {
            enterBackground();
        }
    }

    /**
     * Records whether the master pause is on, then sets it, unless already in the background.
     */
    private void enterBackground()
    {
        if (!background)
        {
            background = true;
            pausedBefore = audio.isMasterPaused();
            audio.setMasterPaused(true);
        }
    }

    /**
     * Ends the master pause if it was off before the background; nothing without a background before.
     */
    private void enterForeground()
    {
        if (background)
        {
            background = false;
            if (!pausedBefore)
            {
                audio.setMasterPaused(false);
            }
        }
    }
}
