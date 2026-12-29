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

import com.b3dgs.lionengine.Checks;

/**
 * Checks of the parameters of a voice that every {@link AudioBackend} refuses the same way, for the implementations of
 * the SPI and the handles of the sounds (ADR-0069, ADR-0071, ADR-0213, ADR-0464, ADR-0597). Thread-safe, stateless; a
 * check that passes allocates nothing.
 *
 * @since 11.0.0
 */
public final class VoiceChecks
{
    /**
     * Checks the arguments of the start of a voice, as {@link AudioBackend} documents them.
     *
     * @param sound The buffer or the stream to play.
     * @param gain The gain.
     * @param pan The pan.
     * @param pitch The pitch.
     * @param lowPass The cutoff of the low-pass filter, in Hz.
     * @throws IllegalArgumentException If the sound is {@code null}, or a value is NaN or outside its range.
     */
    public static void checkPlay(Object sound, double gain, double pan, double pitch, double lowPass)
    {
        Checks.notNull(sound, "Sound");
        checkGain(gain);
        checkPan(pan);
        checkPitch(pitch);
        checkLowPass(lowPass);
    }

    /**
     * Checks a gain.
     *
     * @param gain The gain.
     * @throws IllegalArgumentException If it is NaN or outside {@link Audio#MIN_GAIN} to {@link Audio#MAX_GAIN}.
     */
    public static void checkGain(double gain)
    {
        if (!(gain >= Audio.MIN_GAIN && gain <= Audio.MAX_GAIN))
        {
            throw new IllegalArgumentException("Gain outside 0 to 1: " + gain);
        }
    }

    /**
     * Checks a fade duration.
     *
     * @param seconds The duration.
     * @throws IllegalArgumentException If it is NaN, infinite or negative.
     */
    public static void checkSeconds(double seconds)
    {
        Checks.notNegative(seconds, "Fade duration");
    }

    /**
     * Checks a pan (ADR-0213).
     *
     * @param pan The pan.
     * @throws IllegalArgumentException If it is NaN or outside {@link Audio#MIN_PAN} to {@link Audio#MAX_PAN}.
     */
    public static void checkPan(double pan)
    {
        if (!(pan >= Audio.MIN_PAN && pan <= Audio.MAX_PAN))
        {
            throw new IllegalArgumentException("Pan outside -1 to 1: " + pan);
        }
    }

    /**
     * Checks a pitch (ADR-0213).
     *
     * @param pitch The pitch.
     * @throws IllegalArgumentException If it is NaN or outside {@link Audio#MIN_PITCH} to {@link Audio#MAX_PITCH}.
     */
    public static void checkPitch(double pitch)
    {
        if (!(pitch >= Audio.MIN_PITCH && pitch <= Audio.MAX_PITCH))
        {
            throw new IllegalArgumentException("Pitch outside 0.5 to 2: " + pitch);
        }
    }

    /**
     * Checks the cutoff frequency of a low-pass filter (ADR-0213).
     *
     * @param cutoff The cutoff, in Hz.
     * @throws IllegalArgumentException If it is NaN, zero or negative; {@link Audio#NO_LOW_PASS} is accepted.
     */
    public static void checkLowPass(double cutoff)
    {
        if (Double.isNaN(cutoff) || cutoff <= 0.0)
        {
            throw new IllegalArgumentException("Low-pass cutoff not positive: " + cutoff);
        }
    }

    /**
     * Checks the part of a voice sent to the reverberation (ADR-0597).
     *
     * @param send The send.
     * @throws IllegalArgumentException If it is NaN or outside {@link Audio#MIN_REVERB_SEND} to
     *             {@link Audio#MAX_REVERB_SEND}.
     */
    public static void checkReverbSend(double send)
    {
        if (!(send >= Audio.MIN_REVERB_SEND && send <= Audio.MAX_REVERB_SEND))
        {
            throw new IllegalArgumentException("Reverb send outside 0 to 1: " + send);
        }
    }

    /**
     * Private constructor.
     */
    private VoiceChecks()
    {
        throw new UnsupportedOperationException();
    }
}
