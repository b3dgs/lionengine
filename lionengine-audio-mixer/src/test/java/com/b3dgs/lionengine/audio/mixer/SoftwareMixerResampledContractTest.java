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

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.AudioBackendContract;

/**
 * Binding of the {@link AudioBackendContract} suite on the {@link SoftwareMixer} alone, headless, at an output rate
 * other than the rate of the sounds of the suite, as on most Android devices (48,000 Hz, buffers of 240 frames): every
 * sound of the suite is resampled as it is mixed, and the test mixes the buffers covering the time of the frames as
 * the clock (ADR-0045, ADR-0070, ADR-0126, REQ-AUDIO-002, REQ-AUDIO-009).
 */
final class SoftwareMixerResampledContractTest extends AudioBackendContract
{
    /** Voice limit of the backends. */
    private static final int MAX_VOICES = 32;
    /** Sample rate of the output. */
    private static final int RATE = 48_000;
    /** Frames of a buffer: 5 ms. */
    private static final int BUFFER_FRAMES = 240;

    @Override
    protected AudioBackend createBackend(InboxSpy inbox)
    {
        return new SoftwareMixer(inbox, MAX_VOICES, RATE, BUFFER_FRAMES);
    }

    @Override
    protected void advance(AudioBackend backend, int frames)
    {
        final SoftwareMixer mixer = (SoftwareMixer) backend;
        final byte[] bytes = new byte[mixer.getBufferBytes()];
        final long output = ((long) frames * RATE + FORMAT.sampleRate() - 1L) / FORMAT.sampleRate();
        final long buffers = (output + BUFFER_FRAMES - 1L) / BUFFER_FRAMES;
        for (long i = 0L; i < buffers; i++)
        {
            mixer.mix(bytes);
        }
    }
}
