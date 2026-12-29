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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.MixerGroup;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmFormat;
import com.b3dgs.lionengine.audio.Reverb;
import com.b3dgs.lionengine.audio.ShortSound;
import com.b3dgs.lionengine.audio.ShortSoundCache;
import com.b3dgs.lionengine.audio.VoicePolicy;
import com.b3dgs.lionengine.audio.WavWriter;
import com.b3dgs.lionengine.audio.mixer.SoftwareMixer;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Runs {@link ReverbExample} on the mixer of the backends, headless, the test mixing the buffers (REQ-DOC-001,
 * REQ-AUDIO-018, ADR-0597).
 */
final class ReverbExampleTest
{
    /** Output rate. */
    private static final int RATE = 44_100;
    /** Frames of a buffer, and of the step: 10 ms. */
    private static final int FRAMES = 441;
    /** Buffers of a second. */
    private static final int SECOND = RATE / FRAMES;
    /** Key of the step. */
    private static final ResourceKey STEP = new ResourceKey("step.wav");

    /** The mixer, as in a backend. */
    private final SoftwareMixer mixer = new SoftwareMixer(new InboxSpy(), 4, RATE, FRAMES);
    /** The audio system. */
    private final Audio audio = new Audio(mixer, 4, VoicePolicy.STEAL);

    /**
     * Mixes buffers.
     *
     * @param buffers The buffers.
     * @return {@code true} if something was heard.
     */
    private boolean isHeard(int buffers)
    {
        final byte[] bytes = new byte[mixer.getBufferBytes()];
        final byte[] silence = new byte[bytes.length];
        boolean heard = false;
        for (int i = 0; i < buffers; i++)
        {
            assertTrue(mixer.mix(bytes));
            heard |= !Arrays.equals(silence, bytes);
        }
        return heard;
    }

    /**
     * Outside, a step leaves silence; in the cave it echoes, still after the player left, until its echoes are over.
     *
     * @throws IOException If the sound cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final short[] samples = new short[FRAMES];
        Arrays.fill(samples, (short) 8_000);
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(STEP))
        {
            output.write(WavWriter.write(new PcmBuffer(new PcmFormat(RATE, PcmFormat.MONO), samples), 16));
        }
        final ShortSound step = new ShortSoundCache(new Resources(memory)).load(STEP);

        assertNotEquals(AudioBackend.NO_VOICE, ReverbExample.walk(audio, step));
        assertTrue(isHeard(1));
        assertFalse(isHeard(SECOND));

        ReverbExample.enter(audio, Reverb.CAVE);
        assertSame(Reverb.CAVE, audio.getReverb());
        assertEquals(0.0, audio.getGroup(MixerGroup.MUSIC).getReverbSend());
        ReverbExample.walk(audio, step);
        isHeard(1);
        ReverbExample.leave(audio);
        isHeard(SECOND);
        assertTrue(isHeard(SECOND / 2));
        isHeard(7 * SECOND);
        assertFalse(isHeard(SECOND));

        ReverbExample.enter(audio, ReverbExample.CORRIDOR);
        ReverbExample.walk(audio, step);
        isHeard(SECOND / 2);
        assertTrue(isHeard(1));
        step.release();
        mixer.close();
    }
}
