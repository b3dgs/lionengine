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
package com.b3dgs.lionengine.audio;

/**
 * Audio backend of a machine without sound device: it plays nothing, so that a game keeps one {@link Audio}, never
 * {@code null}, and no test of it at each sound (ADR-0070, ADR-0464, REQ-AUDIO-001).
 *
 * <p>
 * The desktop and Android backends give it with their {@code openOrSilent} method when no device can be opened; a
 * headless tool or test may create it.
 * </p>
 *
 * <p>
 * Behavior: every play checks its arguments as another backend does, then finds no voice free, as if each were busy,
 * and returns {@link #NO_VOICE}; no stream is read, and no end of voice or of fade is ever reported. Through {@link
 * Audio}:
 * </p>
 * <ul>
 * <li>a short sound or a variant set returns {@link #NO_VOICE}, whatever the {@link VoicePolicy}, once its sounds are
 * decoded, so that a missing or broken file fails here too;</li>
 * <li>a long sound is prepared, for the same reason, returns {@link #NO_VOICE}, and is not playing; it stays prepared
 * until its release, and its {@link LongSoundListener} is not called;</li>
 * <li>a {@link Playlist} does not start: {@link Playlist#play()} leaves it stopped, reads no track and reports no
 * failure.</li>
 * </ul>
 *
 * <p>
 * Threads: runtime thread only, as every backend. Holds no thread, no device and no memory.
 * </p>
 *
 * @since 11.0.0
 */
public final class SilentAudioBackend implements AudioBackend
{
    /** The voice limit, the one of the backends that play. */
    private static final int MAX_VOICES = 32;

    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates the backend, open.
     */
    public SilentAudioBackend()
    {
        super();
    }

    /**
     * Returns the voice limit, so that an {@link Audio} is created as on another backend, although no voice is ever
     * free.
     *
     * @return 32, the default voice limit of the backends that play.
     */
    @Override
    public int getMaxVoices()
    {
        return MAX_VOICES;
    }

    @Override
    public void setVoiceListener(VoiceListener listener)
    {
        // No voice plays, so none ends.
    }

    @Override
    public void setFadeListener(FadeListener listener)
    {
        // No voice plays, so none fades.
    }

    @Override
    public int play(PcmBuffer buffer, double gain, double pan, double pitch, double lowPass, boolean looping)
    {
        return refuse(buffer, gain, pan, pitch, lowPass);
    }

    @Override
    public int play(PcmStream stream, double gain, double pan, double pitch, double lowPass)
    {
        return refuse(stream, gain, pan, pitch, lowPass);
    }

    @Override
    public void setGain(int voice, double gain)
    {
        VoiceChecks.checkGain(gain);
    }

    @Override
    public void setPan(int voice, double pan)
    {
        VoiceChecks.checkPan(pan);
    }

    @Override
    public void setPitch(int voice, double pitch)
    {
        VoiceChecks.checkPitch(pitch);
    }

    @Override
    public void setLowPass(int voice, double cutoff)
    {
        VoiceChecks.checkLowPass(cutoff);
    }

    @Override
    public void fade(int voice, double gain, double seconds)
    {
        VoiceChecks.checkGain(gain);
        VoiceChecks.checkSeconds(seconds);
    }

    @Override
    public void pause(int voice)
    {
        // No voice plays.
    }

    @Override
    public void resume(int voice)
    {
        // No voice plays.
    }

    @Override
    public void pauseOutput()
    {
        // No output to pause.
    }

    @Override
    public void resumeOutput()
    {
        // No output to resume.
    }

    @Override
    public void stop(int voice)
    {
        // No voice plays.
    }

    /**
     * Tells whether a voice is playing.
     *
     * @param voice The voice.
     * @return {@code false}: no voice plays.
     */
    @Override
    public boolean isPlaying(int voice)
    {
        return false;
    }

    @Override
    public void close()
    {
        closed = true;
    }

    /**
     * Checks a play and refuses it.
     *
     * @param sound The buffer or the stream.
     * @param gain The gain.
     * @param pan The pan.
     * @param pitch The pitch.
     * @param lowPass The cutoff.
     * @return {@link #NO_VOICE}.
     * @throws IllegalArgumentException If an argument is invalid.
     * @throws IllegalStateException If closed.
     */
    private int refuse(Object sound, double gain, double pan, double pitch, double lowPass)
    {
        VoiceChecks.checkPlay(sound, gain, pan, pitch, lowPass);
        if (closed)
        {
            throw new IllegalStateException("Silent audio backend closed");
        }
        return NO_VOICE;
    }
}
