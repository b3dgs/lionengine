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
package com.b3dgs.lionengine.audio.android;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.AudioBackendContract;

/**
 * Binding of the {@link AudioBackendContract} suite on the {@link AndroidAudioBackend} with its mixing thread, on a
 * {@link FakeDevice} at 48,000 Hz, the output rate of most devices, on the JVM: every sound of the suite is resampled
 * as it is mixed, and the test lets the output frames covering the time of the frames play (ADR-0045, ADR-0126,
 * REQ-AUDIO-002, REQ-AUDIO-009).
 */
final class AndroidAudioBackendResampledContractTest extends AudioBackendContract
{
    /** Sample rate of the device. */
    private static final int RATE = 48_000;

    /** The device of the backend of the running test. */
    private FakeDevice device;

    @Override
    protected AudioBackend createBackend(InboxSpy inbox)
    {
        device = new FakeDevice(RATE, AndroidAudioBackend.BUFFER_FRAMES);
        return new AndroidAudioBackend(inbox, AndroidAudioBackend.DEFAULT_MAX_VOICES, device);
    }

    @Override
    protected void advance(AudioBackend backend, int frames)
    {
        final long output = ((long) frames * RATE + FORMAT.sampleRate() - 1L) / FORMAT.sampleRate();
        device.getOutput().advanceFrames(Math.toIntExact(output));
    }
}
