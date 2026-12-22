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
package com.b3dgs.lionengine.audio.codec.sc68;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.Arrays;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.AudioDecoders;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.audio.LongSound;
import com.b3dgs.lionengine.audio.LongSoundLoader;
import com.b3dgs.lionengine.audio.PcmStream;
import com.b3dgs.lionengine.audio.StreamPump;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Integration of the decoders with {@code audio-api} on the fake backend: music streamed through the bounded buffer,
 * looping, a module looping by its player, and fully decoded (ADR-0068, ADR-0069, ADR-0358, ADR-0453,
 * REQ-AUDIO-002, REQ-AUDIO-006).
 */
final class Sc68AudioTest
{
    /** Key of the SC68 music. */
    private static final ResourceKey TONE = new ResourceKey("music/tone.sc68");
    /** Key of the Sonic Arranger module alone. */
    private static final ResourceKey MODULE = new ResourceKey("music/level.sa");
    /** Key of a Sonic Arranger module of 3 ticks. */
    private static final ResourceKey SHORT_MODULE = new ResourceKey("music/jingle.sa");
    /** Frames of a read of the backend. */
    private static final int PIECE = 512;

    /** The inbox. */
    private InboxSpy inbox;
    /** The backend. */
    private FakeAudioBackend backend;
    /** The audio system. */
    private Audio audio;
    /** The loader of the long sounds. */
    private LongSoundLoader loader;
    /** The samples of one play of the tone. */
    private short[] pass;

    /**
     * Puts the music in the resources and registers the decoders of the loader, the module player given by the game.
     *
     * @throws IOException If reading fails.
     */
    @BeforeEach
    void prepare() throws IOException
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(TONE, Sc68TestMusic.tone());
        provider.put(MODULE, Sc68TestMusic.twoSubsongs());
        provider.put(SHORT_MODULE, Sc68TestMusic.module(3, 50));
        inbox = new InboxSpy();
        backend = new FakeAudioBackend(inbox, 4);
        audio = new Audio(backend);
        final AudioDecoders decoders = new AudioDecoders();
        decoders.set("sc68", new Sc68Decoder());
        decoders.set("sa", new SonicArrangerDecoder(Sc68TestMusic.player()));
        loader = new LongSoundLoader(new Resources(provider), decoders);
        pass = Sc68TestMusic.samples(new Sc68Decoder().decode(Sc68TestMusic.input(Sc68TestMusic.tone())));
    }

    /**
     * Reads a stream of the backend.
     *
     * @param stream The stream.
     * @param frames The frames to read, a multiple of {@link #PIECE}.
     * @return The samples.
     */
    private static short[] read(PcmStream stream, int frames)
    {
        final short[] samples = new short[frames * 2];
        int done = 0;
        while (done < frames)
        {
            final int read = StreamPump.read(stream, samples, done * 2, Math.min(PIECE, frames - done));
            if (read == 0)
            {
                break;
            }
            done += read;
        }
        return Arrays.copyOf(samples, done * 2);
    }

    /**
     * A Sonic Arranger module streamed plays its subsong once, then its voice ends.
     */
    @Test
    void testStreamed()
    {
        final LongSound music = loader.stream(MODULE);
        final int voice = audio.play(music);
        assertTrue(music.isStreamed());

        final short[] samples = read(backend.getStreams().get(0), Sc68TestMusic.TONE_FRAMES + PIECE);

        assertArrayEquals(pass, samples);
        backend.advance(1);
        inbox.deliverAll();
        assertFalse(audio.isPlaying(voice));
        music.release();
    }

    /**
     * An SC68 music looping starts its track again without gap.
     */
    @Test
    void testLooping()
    {
        final LongSound music = loader.stream(TONE);
        music.setLooping(true);
        final int voice = audio.play(music);
        final int passes = 3;

        final short[] samples = read(backend.getStreams().get(0), Sc68TestMusic.TONE_FRAMES * passes);

        assertEquals(pass.length * passes, samples.length);
        for (int i = 0; i < passes; i++)
        {
            assertArrayEquals(pass, Arrays.copyOfRange(samples, i * pass.length, (i + 1) * pass.length), "pass " + i);
        }
        inbox.deliverAll();
        assertTrue(audio.isPlaying(voice));
        music.release();
    }

    /**
     * A Sonic Arranger module looping goes on in the same emulation, where its player loops (ADR-0453): the frames of
     * three plays of 3 ticks are those of 9 ticks, and the module is opened once.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testLoopingModule() throws IOException
    {
        final SonicArrangerDecoder decoder = new SonicArrangerDecoder(Sc68TestMusic.player());
        final byte[] longModule = Sc68TestMusic.module(9, 50);
        final short[] expected = Sc68TestMusic.samples(decoder.decode(Sc68TestMusic.input(longModule)));
        final LongSound music = loader.stream(SHORT_MODULE);
        music.setLooping(true);
        final int voice = audio.play(music);

        final short[] samples = read(backend.getStreams().get(0), expected.length / 2);

        assertArrayEquals(expected, samples);
        inbox.deliverAll();
        assertTrue(audio.isPlaying(voice));
        music.release();
    }

    /**
     * A music fully decoded on request plays the same samples.
     */
    @Test
    void testFullyDecoded()
    {
        final LongSound music = loader.decode(TONE);
        final int voice = audio.play(music);

        assertFalse(music.isStreamed());
        assertArrayEquals(pass, Sc68TestMusic.samples(backend.getPlayed().get(0)));
        backend.advance(Sc68TestMusic.TONE_FRAMES + 1);
        inbox.deliverAll();
        assertFalse(audio.isPlaying(voice));
        music.release();
    }
}
