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
package com.b3dgs.lionengine.audio.codec.sc68;

import com.b3dgs.sc68.Sc68;

/**
 * The settings both decoders share (ADR-0358).
 */
final class Sc68Decoding
{
    /** Kind of sound, starting the message of a music above the frame limit. */
    static final String MUSIC = "Music";

    /**
     * Checks the sample rate and frame limit of a decoder.
     *
     * @param sampleRate The output rate in Hz.
     * @param maxFrames The frame limit.
     * @throws IllegalArgumentException If the rate is outside the range of sc68, or the limit is not positive.
     */
    static void checkSettings(int sampleRate, int maxFrames)
    {
        if (sampleRate < Sc68.RATE_MIN || sampleRate > Sc68.RATE_MAX)
        {
            throw new IllegalArgumentException("Sample rate out of [" + Sc68.RATE_MIN + ", " + Sc68.RATE_MAX + "]: "
                                               + sampleRate);
        }
        if (maxFrames <= 0)
        {
            throw new IllegalArgumentException("Frame limit not positive: " + maxFrames);
        }
    }

    /**
     * Private constructor.
     */
    private Sc68Decoding()
    {
        throw new UnsupportedOperationException();
    }
}
