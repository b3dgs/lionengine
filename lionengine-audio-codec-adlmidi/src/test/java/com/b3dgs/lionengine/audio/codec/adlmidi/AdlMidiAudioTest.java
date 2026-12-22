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
package com.b3dgs.lionengine.audio.codec.adlmidi;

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
 * looping, and fully decoded (ADR-0068, ADR-0069, ADR-0369, REQ-AUDIO-002, REQ-AUDIO-006).
 */
final class AdlMidiAudioTest
{
    /** Key of the MIDI tune. */
    private static final ResourceKey TONE = new ResourceKey("music/tone.mid");
    /** Key of the XMIDI file of two songs. */
    private static final ResourceKey SONGS = new ResourceKey("music/songs.xmi");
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
    /** The samples of one play of the tune. */
    private short[] pass;
    /** The samples of song 2 of the XMIDI file. */
    private short[] second;

    /**
     * Puts the music in the resources and registers a decoder per extension on the loader.
     *
     * @throws IOException If reading fails.
     */
    @BeforeEach
    void prepare() throws IOException
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(TONE, AdlMidiTestMusic.tone());
        provider.put(SONGS, AdlMidiTestMusic.songs());
        inbox = new InboxSpy();
        backend = new FakeAudioBackend(inbox, 4);
        audio = new Audio(backend);
        final AudioDecoders decoders = new AudioDecoders();
        decoders.set("mid", new AdlMidiDecoder("mid"));
        decoders.set("xmi", new AdlMidiDecoder("xmi"));
        loader = new LongSoundLoader(new Resources(provider), decoders);
        pass = AdlMidiTestMusic.samples(new AdlMidiDecoder("mid").decode(AdlMidiTestMusic.input(AdlMidiTestMusic.tone())));
        second = AdlMidiTestMusic.samples(new AdlMidiDecoder("xmi").decode(AdlMidiTestMusic.input(AdlMidiTestMusic.songs()),
                                                                           2));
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
     * Song 2 of an XMIDI file streamed plays once, then its voice ends (ADR-0359).
     */
    @Test
    void testStreamed()
    {
        final LongSound music = loader.stream(SONGS, 2);
        final int voice = audio.play(music);
        assertTrue(music.isStreamed());
        assertEquals(2, music.getTrack());

        final short[] samples = read(backend.getStreams().get(0), AdlMidiTestMusic.HALF_FRAMES + PIECE);

        assertArrayEquals(second, samples);
        backend.advance(1);
        inbox.deliverAll();
        assertFalse(audio.isPlaying(voice));
        music.release();
    }

    /**
     * A MIDI music looping starts its song again without gap.
     */
    @Test
    void testLooping()
    {
        final LongSound music = loader.stream(TONE);
        music.setLooping(true);
        final int voice = audio.play(music);
        final int passes = 3;

        final short[] samples = read(backend.getStreams().get(0), AdlMidiTestMusic.TONE_FRAMES * passes);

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
     * A music fully decoded on request plays the same samples.
     */
    @Test
    void testFullyDecoded()
    {
        final LongSound music = loader.decode(TONE);
        final int voice = audio.play(music);

        assertFalse(music.isStreamed());
        assertArrayEquals(pass, AdlMidiTestMusic.samples(backend.getPlayed().get(0)));
        backend.advance(AdlMidiTestMusic.TONE_FRAMES + 1);
        inbox.deliverAll();
        assertFalse(audio.isPlaying(voice));
        music.release();
    }
}
