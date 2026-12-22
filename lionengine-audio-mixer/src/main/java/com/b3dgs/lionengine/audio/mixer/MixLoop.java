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
 * Mixing loop of the mixing thread of a backend (ADR-0070, ADR-0126): mixes a buffer, then writes it to the output,
 * until the mixer is closed or the output refuses a buffer.
 *
 * <p>
 * The output blocks the loop at its pace, so that its buffer stays full and the latency bounded. Neither the write nor
 * the reading of a sound holds the lock of the mixer: a control waits for a read only in the cases {@link
 * SoftwareMixer} states (ADR-0160). The backend runs the loop on a thread of its own, starts it once, and stops it by
 * closing the mixer and the output.
 * </p>
 *
 * @since 11.0.0
 */
public final class MixLoop implements Runnable
{
    /** The mixer. */
    private final SoftwareMixer mixer;
    /** The output. */
    private final MixOutput output;
    /** The mixed bytes, reused for every buffer. */
    private final byte[] bytes;

    /**
     * Creates the loop.
     *
     * @param mixer The mixer, mixed by {@link #run()} (never {@code null}).
     * @param output The output, written by {@link #run()} (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public MixLoop(SoftwareMixer mixer, MixOutput output)
    {
        if (mixer == null || output == null)
        {
            throw new IllegalArgumentException("Mixer and output must not be null");
        }
        this.mixer = mixer;
        this.output = output;
        bytes = new byte[mixer.getBufferBytes()];
    }

    /**
     * Mixes and writes buffers until the mixer is closed or the output refuses a buffer; allocates nothing.
     */
    @Override
    public void run()
    {
        boolean mixing = mixer.mix(bytes);
        while (mixing)
        {
            mixing = output.write(bytes, bytes.length) && mixer.mix(bytes);
        }
    }
}
