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
package com.b3dgs.lionengine.examples.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmFormat;

/**
 * Test {@link MixdownExample}: two sounds mixed offline sum at their gain, a mono sound plays on both channels, the
 * mixdown has the frames asked, and the ends of both sounds, within the buffers mixed, are posted (REQ-AUDIO-002,
 * REQ-DOC-001, ADR-0126).
 */
final class MixdownExampleTest
{
    /** Frames of the mixdown. */
    private static final int FRAMES = 1_000;
    /** Frames of the short sound. */
    private static final int SHORT = 300;

    /**
     * Creates a sound of a constant value.
     *
     * @param channels The channels.
     * @param frames The frames.
     * @param value The value of every sample.
     * @return The sound.
     */
    private static PcmBuffer constant(int channels, int frames, int value)
    {
        final short[] samples = new short[frames * channels];
        Arrays.fill(samples, (short) value);
        return new PcmBuffer(new PcmFormat(MixdownExample.RATE, channels), samples);
    }

    /**
     * Reads a sample of the mixdown.
     *
     * @param bytes The mixdown.
     * @param frame The frame.
     * @param channel The channel, {@code 0} left, {@code 1} right.
     * @return The sample.
     */
    private static int sample(byte[] bytes, int frame, int channel)
    {
        final int index = frame * MixdownExample.FRAME_BYTES + channel * 2;
        return (short) (bytes[index] & 0xFF | bytes[index + 1] << 8);
    }

    /**
     * The sounds sum at their gain while both play, then the longer one alone; both ends are posted, the longer sound
     * ending in the last buffer mixed.
     */
    @Test
    void testMixdown()
    {
        final InboxSpy inbox = new InboxSpy();
        final PcmBuffer stereo = constant(PcmFormat.STEREO, FRAMES, 1_000);
        final PcmBuffer mono = constant(PcmFormat.MONO, SHORT, 3_000);

        final byte[] bytes = MixdownExample.mixdown(inbox, new PcmBuffer[]
        {
            stereo, mono
        }, 0.5, FRAMES);

        assertEquals(FRAMES * MixdownExample.FRAME_BYTES, bytes.length);
        assertEquals(2_000, sample(bytes, 0, 0));
        assertEquals(2_000, sample(bytes, SHORT - 1, 1));
        assertEquals(500, sample(bytes, SHORT, 0));
        assertEquals(500, sample(bytes, FRAMES - 1, 1));
        assertEquals(2, inbox.getPendingCount());
    }
}
