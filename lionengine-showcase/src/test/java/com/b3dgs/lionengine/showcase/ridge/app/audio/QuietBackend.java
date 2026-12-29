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
package com.b3dgs.lionengine.showcase.ridge.app.audio;

import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.FadeListener;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmStream;
import com.b3dgs.lionengine.audio.VoiceListener;

/**
 * An audio backend that plays nothing and allocates nothing, unlike the one that records: a sound that does not loop
 * ends after a while.
 */
public final class QuietBackend implements AudioBackend
{
    /** Voices it says it has. */
    private static final int VOICES = 32;
    /** Steps a sound lasts. */
    private static final int LENGTH = 30;

    /** Number of the voices that go on, {@code 0} in a free place. */
    private final int[] voices = new int[VOICES];
    /** Steps left to each. */
    private final int[] left = new int[VOICES];
    /** Told of the end of a voice. */
    private VoiceListener listener;
    /** Voices started. */
    private int started;

    /**
     * Creates the backend.
     */
    public QuietBackend()
    {
        super();
    }

    /**
     * Lets a step pass, and ends the sounds that lasted.
     */
    public void advance()
    {
        for (int i = 0; i < VOICES; i++)
        {
            if (voices[i] != 0)
            {
                left[i]--;
                if (left[i] == 0)
                {
                    final int voice = voices[i];
                    voices[i] = 0;
                    listener.onVoiceEnded(voice);
                }
            }
        }
    }

    /**
     * Returns the number of voices started.
     *
     * @return The number.
     */
    public int getStarted()
    {
        return started;
    }

    @Override
    public int getMaxVoices()
    {
        return VOICES;
    }

    @Override
    public void setVoiceListener(VoiceListener listener)
    {
        this.listener = listener;
    }

    @Override
    public void setFadeListener(FadeListener listener)
    {
        // No fade ends.
    }

    @Override
    public int play(PcmBuffer buffer, double gain, double pan, double pitch, double lowPass, boolean looping)
    {
        started++;
        for (int i = 0; !looping && i < VOICES; i++)
        {
            if (voices[i] == 0)
            {
                voices[i] = started;
                left[i] = LENGTH;
                break;
            }
        }
        return started;
    }

    @Override
    public int play(PcmStream stream, double gain, double pan, double pitch, double lowPass)
    {
        started++;
        return started;
    }

    @Override
    public void setPan(int voice, double pan)
    {
        // Plays nothing, so no pan to apply.
    }

    @Override
    public void setPitch(int voice, double pitch)
    {
        // Plays nothing, so no pitch to apply.
    }

    @Override
    public void setLowPass(int voice, double cutoff)
    {
        // Plays nothing, so nothing to filter.
    }

    @Override
    public void setGain(int voice, double gain)
    {
        // Plays nothing, so no gain to apply.
    }

    @Override
    public void fade(int voice, double gain, double seconds)
    {
        // Plays nothing, so no gain to ramp.
    }

    @Override
    public void pause(int voice)
    {
        // Plays nothing, so nothing to pause.
    }

    @Override
    public void resume(int voice)
    {
        // Plays nothing, so nothing to resume.
    }

    @Override
    public void pauseOutput()
    {
        // Has no output to pause.
    }

    @Override
    public void resumeOutput()
    {
        // Has no output to resume.
    }

    @Override
    public void stop(int voice)
    {
        // Plays nothing, so nothing to stop.
    }

    @Override
    public boolean isPlaying(int voice)
    {
        return false;
    }

    @Override
    public void close()
    {
        // Holds nothing to release.
    }
}
