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
package com.b3dgs.lionengine.audio.ios;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.audio.mixer.SoftwareMixer;

/**
 * Test the hold of the output on the JVM: the pause of the game combined with the interruption of the system
 * (REQ-AUDIO-003, ADR-0543).
 */
final class IosOutputTest
{
    /**
     * Device that counts the calls.
     */
    private static final class Device implements IosAudioDevice
    {
        /** Number of pauses. */
        private int pauses;
        /** Number of starts asked. */
        private int plays;
        /** Whether the system accepts a start. */
        private boolean accepting = true;

        /**
         * Creates the device.
         */
        Device()
        {
            super();
        }

        @Override
        public boolean write(byte[] data, int length)
        {
            return false;
        }

        @Override
        public long getPlayedFrames()
        {
            return 0L;
        }

        @Override
        public void close()
        {
            // Nothing held.
        }

        @Override
        public void pause()
        {
            pauses++;
        }

        @Override
        public boolean play()
        {
            plays++;
            return accepting;
        }

        @Override
        public void release()
        {
            // Nothing held.
        }
    }

    /** Device. */
    private final Device device = new Device();
    /** State under test. */
    private final IosOutput output = new IosOutput(new SoftwareMixer(new InboxSpy(), 1, 44_100, 512), device);

    /**
     * The output comes back only when both the pause and the interruption ended.
     */
    @Test
    void testPauseAndInterruption()
    {
        output.setPaused(true);
        output.setInterrupted(true);
        assertTrue(output.isHeld());
        assertEquals(1, device.pauses);

        output.setPaused(false);
        assertTrue(output.isHeld());
        assertEquals(0, device.plays);

        output.setInterrupted(false);
        assertFalse(output.isHeld());
        assertEquals(1, device.plays);
    }

    /**
     * An output that plays is not started again, and a start the system refuses is tried again at the next change.
     */
    @Test
    void testStartRefused()
    {
        output.setPaused(false);
        assertEquals(0, device.plays);

        device.accepting = false;
        output.setInterrupted(true);
        output.setInterrupted(false);
        assertTrue(output.isHeld());

        device.accepting = true;
        output.setPaused(false);
        assertFalse(output.isHeld());
        assertEquals(1, device.pauses);
        assertEquals(2, device.plays);
    }
}
