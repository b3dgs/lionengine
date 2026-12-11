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
 * Argument checks shared by {@link Audio}, the sound handles, {@link MixerGroup} and the tracks of the decoders
 * (ADR-0066, ADR-0069, ADR-0071, ADR-0359).
 */
final class AudioChecks
{
    /** The only track of a sound of one track. */
    static final int FIRST_TRACK = 1;

    /**
     * Checks a track for a sound of one track.
     *
     * @param track The track.
     * @throws IllegalArgumentException If the track is below 1.
     * @throws AudioDecodingException If the track is above 1.
     */
    static void checkSingleTrack(int track)
    {
        checkTrack(track);
        if (track != FIRST_TRACK)
        {
            throw new AudioDecodingException("Track " + track + " not in the sound, which has one track");
        }
    }

    /**
     * Checks that a track is a track number.
     *
     * @param track The track.
     * @throws IllegalArgumentException If the track is below 1.
     */
    static void checkTrack(int track)
    {
        if (track < FIRST_TRACK)
        {
            throw new IllegalArgumentException("Track below 1: " + track);
        }
    }

    /**
     * Checks a gain.
     *
     * @param gain The gain.
     * @throws IllegalArgumentException If it is NaN or outside {@link Audio#MIN_GAIN} to {@link Audio#MAX_GAIN}.
     */
    static void checkGain(double gain)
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
    static void checkSeconds(double seconds)
    {
        if (!(seconds >= 0.0 && seconds < Double.POSITIVE_INFINITY))
        {
            throw new IllegalArgumentException("Fade duration not finite and not negative: " + seconds);
        }
    }

    /**
     * Checks a priority.
     *
     * @param priority The priority.
     * @throws IllegalArgumentException If it is outside {@link Audio#MIN_PRIORITY} to {@link Audio#MAX_PRIORITY}.
     */
    static void checkPriority(int priority)
    {
        if (priority < Audio.MIN_PRIORITY || priority > Audio.MAX_PRIORITY)
        {
            throw new IllegalArgumentException("Priority outside 0 to 100: " + priority);
        }
    }

    /**
     * Checks a pan (ADR-0213).
     *
     * @param pan The pan.
     * @throws IllegalArgumentException If it is NaN or outside {@link Audio#MIN_PAN} to {@link Audio#MAX_PAN}.
     */
    static void checkPan(double pan)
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
    static void checkPitch(double pitch)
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
    static void checkLowPass(double cutoff)
    {
        if (Double.isNaN(cutoff) || cutoff <= 0.0)
        {
            throw new IllegalArgumentException("Low-pass cutoff not positive: " + cutoff);
        }
    }

    /**
     * Checks a coordinate of the world.
     *
     * @param meters The coordinate, in meters.
     * @throws IllegalArgumentException If it is NaN or infinite.
     */
    static void checkCoordinate(double meters)
    {
        if (!Double.isFinite(meters))
        {
            throw new IllegalArgumentException("Coordinate not finite: " + meters);
        }
    }

    /**
     * Private constructor.
     */
    private AudioChecks()
    {
        throw new UnsupportedOperationException();
    }
}
