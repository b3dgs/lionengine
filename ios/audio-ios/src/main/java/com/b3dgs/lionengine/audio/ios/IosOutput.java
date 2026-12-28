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
package com.b3dgs.lionengine.audio.ios;

import com.b3dgs.lionengine.audio.mixer.SoftwareMixer;

/**
 * Holds the output while the game pauses it or while the system interrupts it, for a call or an alarm (REQ-AUDIO-003,
 * ADR-0543): both must end for the sound to come back. Plain Java, main thread.
 */
final class IosOutput
{
    /** Mixer. */
    private final SoftwareMixer mixer;
    /** Device. */
    private final IosAudioDevice device;
    /** Whether the game paused the output. */
    private boolean paused;
    /** Whether the system interrupted the output. */
    private boolean interrupted;
    /** Whether the output is held. */
    private boolean held;

    /**
     * Creates the state of an output that plays.
     *
     * @param mixer The mixer.
     * @param device The device.
     */
    IosOutput(SoftwareMixer mixer, IosAudioDevice device)
    {
        super();
        this.mixer = mixer;
        this.device = device;
    }

    /**
     * Sets whether the game pauses the output.
     *
     * @param pause {@code true} to pause.
     */
    void setPaused(boolean pause)
    {
        paused = pause;
        apply();
    }

    /**
     * Sets whether the system interrupts the output.
     *
     * @param interruption {@code true} from the start of the interruption to its end.
     */
    void setInterrupted(boolean interruption)
    {
        interrupted = interruption;
        apply();
    }

    /**
     * Tells whether the output is held.
     *
     * @return {@code true} if held.
     */
    boolean isHeld()
    {
        return held;
    }

    /**
     * Holds or starts the device when the state changed; a start the system refuses is tried again at the next change.
     */
    private void apply()
    {
        final boolean hold = paused || interrupted;
        if (hold && !held)
        {
            held = true;
            mixer.pauseOutput();
            device.pause();
        }
        else if (!hold && held && device.play())
        {
            held = false;
            mixer.resumeOutput();
        }
    }
}
