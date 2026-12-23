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
 * Argument checks shared by the public types of the package (ADR-0066, ADR-0213, ADR-0359, ADR-0464); those of the
 * parameters of a voice, which every backend needs, are in {@link VoiceChecks}.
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
     * Private constructor.
     */
    private AudioChecks()
    {
        throw new UnsupportedOperationException();
    }
}
