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
package com.b3dgs.lionengine.audio.javasound;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.AudioBackendContract;

/**
 * Binding of the {@link AudioBackendContract} suite on the {@link JavaSoundBackend} with the default line: a test that
 * needs a sound device, outside CI (tag {@value JavaSoundDevice#TAG}, ADR-0045, ADR-0070, REQ-AUDIO-002).
 *
 * <p>
 * The clock is the device: the suite waits until the mixing thread, which the line holds at the pace of the device, has
 * mixed as many frames. A closed backend mixes no more: the wait then ends after the time of the frames and a margin.
 * </p>
 */
@Tag(JavaSoundDevice.TAG)
final class JavaSoundBackendDeviceContractTest extends AudioBackendContract
{
    /** Margin added to the time of the frames for the longest wait, in nanoseconds. */
    private static final long MARGIN_NANOS = TimeUnit.MILLISECONDS.toNanos(500L);
    /** Pause between two checks of the frames mixed, in nanoseconds. */
    private static final long PAUSE_NANOS = TimeUnit.MILLISECONDS.toNanos(1L);

    /**
     * Skips the suite without a sound device.
     */
    @BeforeAll
    static void requireLine()
    {
        JavaSoundDevice.requireLine();
    }

    @Override
    protected AudioBackend createBackend(InboxSpy inbox)
    {
        return new JavaSoundBackend(inbox);
    }

    @Override
    protected void advance(AudioBackend backend, int frames)
    {
        final JavaSoundBackend device = (JavaSoundBackend) backend;
        final long buffers = (frames + JavaSoundBackend.BUFFER_FRAMES - 1) / JavaSoundBackend.BUFFER_FRAMES;
        final long target = device.getMixedFrames() + buffers * JavaSoundBackend.BUFFER_FRAMES;
        final long deadline = System.nanoTime()
                              + TimeUnit.SECONDS.toNanos(frames) / JavaSoundBackend.SAMPLE_RATE
                              + MARGIN_NANOS;
        while (device.getMixedFrames() < target && System.nanoTime() < deadline)
        {
            LockSupport.parkNanos(PAUSE_NANOS);
        }
    }
}
