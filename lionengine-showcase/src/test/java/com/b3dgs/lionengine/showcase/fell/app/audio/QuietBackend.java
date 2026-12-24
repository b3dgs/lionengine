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
package com.b3dgs.lionengine.showcase.fell.app.audio;

import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.FadeListener;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmStream;
import com.b3dgs.lionengine.audio.VoiceListener;

/**
 * An audio backend that gives a voice to every sound, plays nothing and allocates nothing, for the allocation test.
 */
final class QuietBackend implements AudioBackend
{
    /** Voices. */
    private static final int VOICES = 32;
    /** Voices left playing by {@link #endOldest()}. */
    private static final int KEPT = 4;

    /** The listener. */
    private VoiceListener listener;
    /** Last voice started. */
    private int started;
    /** Last voice ended. */
    private int ended;

    /**
     * Creates the backend.
     */
    QuietBackend()
    {
        super();
    }

    /**
     * Ends the oldest voice of a short sound, unless few of them play.
     */
    void endOldest()
    {
        if (started - ended > KEPT)
        {
            ended++;
            listener.onVoiceEnded(ended);
        }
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
        return started;
    }

    @Override
    public int play(PcmStream stream, double gain, double pan, double pitch, double lowPass)
    {
        // A loop never ends; the loops start before anything else.
        ended = started + 1;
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
