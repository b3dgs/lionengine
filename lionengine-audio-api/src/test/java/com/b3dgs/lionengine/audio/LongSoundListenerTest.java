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
package com.b3dgs.lionengine.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Tests of the {@link LongSoundListener} on {@link FakeAudioBackend} and its clock: the end of a sound and the failure
 * of its stream reach the game that plays it (ADR-0068, ADR-0072, ADR-0464).
 */
final class LongSoundListenerTest
{
    /** Frames of the sounds: 2.5 s at 8 kHz, longer than the stream buffer. */
    private static final int FRAMES = 20_000;
    /** Key of the music. */
    private static final ResourceKey MUSIC = new ResourceKey("music/theme.wav");
    /** Key of a sound truncated after its buffer. */
    private static final ResourceKey TRUNCATED = new ResourceKey("music/truncated.wav");

    /**
     * An end told to the listener.
     *
     * @param sound The sound.
     * @param failure The failure, {@code null} if none.
     */
    private record End(LongSound sound, RuntimeException failure)
    {
        // Value type of the tests.
    }

    /** The loader. */
    private LongSoundLoader loader;
    /** The inbox. */
    private InboxSpy inbox;
    /** The backend. */
    private FakeAudioBackend backend;
    /** The audio system. */
    private Audio audio;
    /** The ends. */
    private List<End> ends;

    /**
     * Creates the resources and the audio system.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        final byte[] wav = LongSoundTest.wav(FRAMES);
        provider.put(MUSIC, wav);
        provider.put(TRUNCATED, Arrays.copyOf(wav, wav.length - 2 * 1_000));
        loader = new LongSoundLoader(new Resources(provider));
        inbox = new InboxSpy();
        backend = new FakeAudioBackend(inbox, 4);
        audio = new Audio(backend, 2, VoicePolicy.STEAL);
        ends = new ArrayList<>();
    }

    /**
     * Creates a streamed sound whose ends are recorded.
     *
     * @param key The key.
     * @return The sound.
     */
    private LongSound stream(ResourceKey key)
    {
        final LongSound sound = loader.stream(key);
        sound.setListener((ended, failure) -> ends.add(new End(ended, failure)));
        return sound;
    }

    /**
     * Plays the frames of a sound to its end, then delivers the inbox.
     */
    private void playToEnd()
    {
        backend.advance(FRAMES + 1);
        inbox.deliverAll();
    }

    /**
     * A sound that plays to its end tells it once per play, without failure, no longer playing.
     */
    @Test
    void testNormalEnd()
    {
        final LongSound music = stream(MUSIC);
        audio.play(music);

        playToEnd();

        assertEquals(1, ends.size());
        assertSame(music, ends.get(0).sound());
        assertNull(ends.get(0).failure());
        audio.play(music);
        playToEnd();
        assertEquals(2, ends.size());
        music.setListener(null);
        audio.play(music);
        playToEnd();
        assertEquals(2, ends.size());
    }

    /**
     * A sound whose stream fails while it plays tells the failure, starting with its key.
     */
    @Test
    void testFailureWhilePlaying()
    {
        audio.play(stream(TRUNCATED));

        playToEnd();

        assertEquals(1, ends.size());
        final AudioDecodingException failure = assertInstanceOf(AudioDecodingException.class, ends.get(0).failure());
        assertTrue(failure.getMessage().startsWith(TRUNCATED.toString()), failure::getMessage);
    }

    /**
     * The end of a fade-out is told, without failure; a stop and a release are not.
     */
    @Test
    void testFadeOutAndStops()
    {
        final LongSound music = stream(MUSIC);
        audio.play(music);
        music.fadeOut(0.5);
        backend.advance(FRAMES / 4);
        inbox.deliverAll();
        assertEquals(1, ends.size());
        assertNull(ends.get(0).failure());

        audio.play(music);
        music.stop();
        audio.stop(audio.play(music));
        audio.play(music);
        music.release();

        assertEquals(1, ends.size());
    }

    /**
     * The listener may play the sound again.
     */
    @Test
    void testPlayAgain()
    {
        final LongSound music = loader.stream(MUSIC);
        music.setListener((sound, failure) -> audio.play(sound));
        audio.play(music);

        playToEnd();

        assertTrue(music.isPlaying());
        assertEquals(1, audio.getLongPlayingCount());
    }

    /**
     * The listener of a track is called before its playlist goes on, and may stop it or play it again.
     */
    @Test
    void testTrackOfPlaylist()
    {
        final LongSound first = stream(MUSIC);
        final LongSound second = loader.stream(MUSIC);
        final Playlist playlist = new Playlist(audio, first, second);
        playlist.play();
        playToEnd();
        assertEquals(1, ends.size());
        assertEquals(1, playlist.getTrack());

        first.setListener((sound, failure) -> playlist.stop());
        playlist.play();
        playToEnd();
        assertFalse(playlist.isPlaying());
        assertFalse(second.isPlaying());

        first.setListener((sound, failure) -> playlist.play());
        playlist.play();
        playToEnd();
        assertEquals(0, playlist.getTrack());
        assertTrue(first.isPlaying());
        assertFalse(second.isPlaying());
    }
}
