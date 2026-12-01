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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;

/**
 * Tests of the {@link MixLoop}: it mixes and writes buffers until the mixer is closed or the output refuses a buffer
 * (ADR-0070, ADR-0126).
 */
final class MixLoopTest
{
    /** Sample rate of the output. */
    private static final int RATE = 44_100;
    /** Frames of a buffer. */
    private static final int FRAMES = 64;
    /** Buffers the refusing output accepts before it refuses. */
    private static final int ACCEPTED = 3;

    /** The inbox. */
    private final InboxSpy inbox = new InboxSpy();
    /** The mixer. */
    private final SoftwareMixer mixer = new SoftwareMixer(inbox, 2, RATE, FRAMES);

    /**
     * The loop ends once the output refuses a buffer, without mixing another one.
     */
    @Test
    void testOutputRefusal()
    {
        final RefusingOutput output = new RefusingOutput();

        new MixLoop(mixer, output).run();

        assertEquals(ACCEPTED + 1, output.getWrites());
        assertEquals((long) (ACCEPTED + 1) * FRAMES, mixer.getMixedFrames());
        assertEquals(4 * FRAMES, output.getLength());
    }

    /**
     * The loop of a closed mixer ends at once, writing nothing.
     */
    @Test
    void testClosedMixer()
    {
        final RefusingOutput output = new RefusingOutput();
        mixer.close();

        new MixLoop(mixer, output).run();

        assertEquals(0, output.getWrites());
        assertEquals(0L, mixer.getMixedFrames());
    }

    /**
     * The mixer and the output are required.
     */
    @Test
    void testArguments()
    {
        final RefusingOutput output = new RefusingOutput();

        assertThrows(IllegalArgumentException.class, () -> new MixLoop(null, output));
        assertThrows(IllegalArgumentException.class, () -> new MixLoop(mixer, null));
    }

    /**
     * Output of the tests accepting {@link MixLoopTest#ACCEPTED} buffers, then refusing the next one.
     */
    private static final class RefusingOutput implements MixOutput
    {
        /** The writes. */
        private int writes;
        /** The length of the last write. */
        private int length;

        /**
         * Creates the output.
         */
        RefusingOutput()
        {
            super();
        }

        /**
         * Returns the writes.
         *
         * @return The calls of {@link #write(byte[], int)}.
         */
        int getWrites()
        {
            return writes;
        }

        /**
         * Returns the length of the last write.
         *
         * @return The bytes.
         */
        int getLength()
        {
            return length;
        }

        @Override
        public boolean write(byte[] data, int bytes)
        {
            writes++;
            length = bytes;
            return writes <= ACCEPTED;
        }

        @Override
        public long getPlayedFrames()
        {
            return (long) writes * FRAMES;
        }

        @Override
        public void close()
        {
            // Nothing to release.
        }
    }
}
