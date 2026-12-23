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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.AudioDecoders;
import com.b3dgs.lionengine.audio.AudioStreamDecoder;
import com.b3dgs.lionengine.audio.LongSound;
import com.b3dgs.lionengine.audio.LongSoundLoader;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmFormat;
import com.b3dgs.lionengine.audio.PcmSource;
import com.b3dgs.lionengine.audio.VoicePolicy;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Integration test of a streamed music in the {@link SoftwareMixer} while its decoding is blocked, as on a slow disk:
 * the mixing goes on with the other sounds, the music is silent, does not end, and comes back once decoded (ADR-0473,
 * REQ-AUDIO-006). The test thread mixes; no result depends on the speed of the decoder thread.
 */
@Timeout(value = 60L, unit = TimeUnit.SECONDS)
final class SoftwareMixerSlowDecoderTest
{
    /** Sample rate of the output and of the sounds. */
    private static final int RATE = 8_000;
    /** Frames of a mixed buffer. */
    private static final int FRAMES = 128;
    /** Frames of a chunk of the music. */
    private static final int CHUNK_FRAMES = 2_048;
    /** Chunks of the music. */
    private static final int CHUNKS = 2;
    /** Samples of the music. */
    private static final short MUSIC_SAMPLE = 1_000;
    /** Samples of the effect. */
    private static final short EFFECT_SAMPLE = 2_000;
    /** Key of the music. */
    private static final ResourceKey MUSIC = new ResourceKey("music/theme.slow");

    /** Opened to let the decoding go on behind the first buffer. */
    private final CountDownLatch gate = new CountDownLatch(1);
    /** The mixer. */
    private final SoftwareMixer mixer = new SoftwareMixer(new InboxSpy(), 2, RATE, FRAMES);
    /** The bytes of a buffer. */
    private final byte[] bytes = new byte[mixer.getBufferBytes()];

    /**
     * Decoder of an endless constant sound, blocked behind the first buffer until the gate opens.
     */
    private final class SlowDecoder implements AudioStreamDecoder
    {
        @Override
        public PcmBuffer decode(InputStream input)
        {
            throw new UnsupportedOperationException();
        }

        @Override
        public PcmSource open(InputStream input)
        {
            return new SlowSource();
        }
    }

    /**
     * Source of the slow decoder.
     */
    private final class SlowSource implements PcmSource
    {
        /** The frames decoded. */
        private int decoded;

        @Override
        public PcmFormat getFormat()
        {
            return new PcmFormat(RATE, PcmFormat.MONO);
        }

        @Override
        public int read(short[] target, int offset, int frames) throws IOException
        {
            if (decoded >= CHUNKS * CHUNK_FRAMES)
            {
                try
                {
                    gate.await();
                }
                catch (final InterruptedException exception)
                {
                    Thread.currentThread().interrupt();
                    throw new IOException(exception);
                }
            }
            Arrays.fill(target, offset, offset + frames, MUSIC_SAMPLE);
            decoded += frames;
            return frames;
        }
    }

    /**
     * Mixes a buffer.
     *
     * @return The last left sample of the buffer.
     */
    private int mix()
    {
        assertTrue(mixer.mix(bytes));
        final int last = bytes.length - 2 * Short.BYTES;
        return (short) (bytes[last] & 0xFF | bytes[last + 1] << Byte.SIZE);
    }

    /**
     * A blocked decoding silences its music only, which goes on afterwards.
     *
     * @throws IOException If the music cannot be written.
     */
    @Test
    void testBlockedDecoding() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(MUSIC))
        {
            output.write(1);
        }
        final AudioDecoders decoders = new AudioDecoders();
        decoders.set("slow", new SlowDecoder());
        final LongSoundLoader loader = new LongSoundLoader(new Resources(memory), decoders);
        loader.setStreamBuffer(CHUNKS, CHUNK_FRAMES);
        final Audio audio = new Audio(mixer, 1, VoicePolicy.STEAL);
        final LongSound music = loader.stream(MUSIC);
        final short[] effect = new short[RATE];
        Arrays.fill(effect, EFFECT_SAMPLE);

        audio.play(music);
        final int alone = mix();
        mixer.play(new PcmBuffer(new PcmFormat(RATE, PcmFormat.MONO), effect), 1.0, true);
        final int both = mix();
        assertTrue(alone > 0);
        final int three = 3 * alone;
        final int without = both - alone;
        assertEquals((float) three, (float) both, 2.0F);
        int last = both;
        for (int frames = 0; frames <= CHUNKS * CHUNK_FRAMES; frames += FRAMES)
        {
            last = mix();
        }
        assertEquals((float) without, (float) last, 1.0F);
        assertTrue(music.isPlaying());
        assertTrue(mixer.isPlaying(1));

        gate.countDown();
        while (last != both)
        {
            last = mix();
        }
        music.release();
        assertFalse(mixer.isPlaying(1));
        assertEquals((float) without, (float) mix(), 1.0F);
        mixer.close();
    }
}
