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
package com.b3dgs.lionengine.testsupport.take;

/**
 * Format of a take: the size of its frames, their rate, and the rate of its sound, which is 16-bit signed little-endian
 * interleaved stereo, as a software mixer gives it.
 *
 * @param width The width of a frame, in pixels (at least 1).
 * @param height The height of a frame, in pixels (at least 1).
 * @param frameRate The frames per second (at least 1): the steps of the game recorded per second.
 * @param soundRate The sound frames per second (a multiple of {@code frameRate}, so that each frame has the same count
 *            of them).
 * @since 11.0.0
 */
public record TakeFormat(int width, int height, int frameRate, int soundRate)
{
    /** Bytes of a pixel given to the encoder: blue, green, red, alpha. */
    public static final int PIXEL_BYTES = 4;
    /** Bytes of a sound frame: two channels of 16 bits. */
    public static final int SOUND_FRAME_BYTES = 4;

    /**
     * Creates the format.
     *
     * @throws IllegalArgumentException If a value is under 1, or {@code soundRate} is not a multiple of
     *             {@code frameRate}.
     */
    public TakeFormat
    {
        if (width < 1 || height < 1)
        {
            throw new IllegalArgumentException("Frame size under 1: " + width + "x" + height);
        }
        if (frameRate < 1 || soundRate < 1)
        {
            throw new IllegalArgumentException("Rate under 1: " + frameRate + ", " + soundRate);
        }
        if (soundRate % frameRate != 0)
        {
            throw new IllegalArgumentException("Sound rate " + soundRate + " not a multiple of " + frameRate);
        }
    }

    /**
     * Gets the pixels of a frame.
     *
     * @return The count of pixels, {@code width} times {@code height}.
     */
    public int getPixels()
    {
        return width * height;
    }

    /**
     * Gets the sound frames of one frame of the take: the buffer size to give a software mixer so that one mix is the
     * sound of one step.
     *
     * @return The sound frames per frame.
     */
    public int getSoundFrames()
    {
        return soundRate / frameRate;
    }
}
