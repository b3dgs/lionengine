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

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.LockSupport;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.audio.mixer.ManualOutput;

/**
 * Regression test of the start of the {@link ManualOutput} of the threaded backend tests: the harness waits for the
 * first write of the mixing thread, so that no control is posted while the first buffer is still mixed (REQ-AUDIO-002,
 * REQ-AUDIO-009).
 */
final class JavaSoundBackendStartTest
{
    /**
     * Test that the wait returns only once a delayed first write was entered.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testAwaitFirstWriteWaitsForDelayedWrite() throws InterruptedException
    {
        final ManualOutput output = new ManualOutput(JavaSoundBackend.BUFFER_FRAMES);
        final AtomicBoolean entered = new AtomicBoolean();
        final Thread thread = new Thread(() ->
        {
            LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(200L));
            entered.set(true);
            output.write(new byte[JavaSoundBackend.BUFFER_FRAMES], JavaSoundBackend.BUFFER_FRAMES);
        });
        thread.start();

        output.awaitFirstWrite();

        assertTrue(entered.get());
        output.close();
        thread.join();
    }
}
