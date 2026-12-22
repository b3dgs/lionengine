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
package com.b3dgs.lionengine.audio.mixer;

/**
 * Destination of the mixed audio buffers of a {@link MixLoop}: the Java Sound line, the Android audio track, or a test
 * double (ADR-0070, ADR-0126).
 *
 * <p>
 * Called by the mixing thread only, except {@link #getPlayedFrames()}, called by any thread, and {@link #close()},
 * called on the runtime thread while the mixing thread may be blocked in {@link #write(byte[], int)}. The backend that
 * opens the output owns it and closes it.
 * </p>
 *
 * @since 11.0.0
 */
public interface MixOutput
{
    /**
     * Writes a mixed buffer, blocking until the output accepted it, so that the output paces the mixing thread. An
     * output whose device refuses frames without failing blocks for their duration all the same, or the mixing thread
     * would spin and every sound race to its end (ADR-0464).
     *
     * @param data The samples: 16-bit signed little-endian, interleaved stereo (never {@code null}).
     * @param length The number of bytes to write from the start of {@code data}, a whole number of frames.
     * @return {@code true} to go on mixing, {@code false} once the output is closed or has failed: the mixing loop
     *         ends then.
     */
    boolean write(byte[] data, int length);

    /**
     * Returns the number of frames played by the output since it was opened.
     *
     * @return The frames played, as far as the output knows.
     */
    long getPlayedFrames();

    /**
     * Releases the output; a blocked {@link #write(byte[], int)} returns.
     */
    void close();
}
