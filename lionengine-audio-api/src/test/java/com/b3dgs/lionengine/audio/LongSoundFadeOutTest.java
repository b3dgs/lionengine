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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Tests of the stop, the pause and the fade-out of a long sound by its handle, and of the fade-out of a playlist
 * (ADR-0464, REQ-AUDIO-011, REQ-AUDIO-012), on {@link FakeAudioBackend} and its clock.
 */
final class LongSoundFadeOutTest
{
    /** Frames of the music: 10 s at 8 kHz. */
    private static final int MUSIC_FRAMES = 80_000;
    /** Frames of a second. */
    private static final int SECOND = 8_000;
    /** Key of the music. */
    private static final ResourceKey MUSIC = new ResourceKey("music/theme.wav");
    /** Tolerance of the gain comparisons. */
    private static final double EPSILON = 1e-12;

    /** The resources. */
    private FakeResourceProvider provider;
    /** The loader. */
    private LongSoundLoader loader;
    /** The inbox. */
    private InboxSpy inbox;
    /** The backend. */
    private FakeAudioBackend backend;
    /** The audio system. */
    private Audio audio;
    /** The music, streamed. */
    private LongSound music;
    /** The voices told to the fade listener. */
    private List<Integer> faded;

    /**
     * Creates the resources and the audio system.
     */
    @BeforeEach
    void prepare()
    {
        provider = new FakeResourceProvider(false);
        provider.put(MUSIC, LongSoundTest.wav(MUSIC_FRAMES));
        loader = new LongSoundLoader(new Resources(provider));
        inbox = new InboxSpy();
        backend = new FakeAudioBackend(inbox, 4);
        audio = new Audio(backend, 2, VoicePolicy.STEAL);
        music = loader.stream(MUSIC);
        faded = new ArrayList<>();
        audio.setFadeListener(faded::add);
    }

    /**
     * Plays frames, then delivers the inbox as the loop does at its next iteration.
     *
     * @param frames The frames.
     */
    private void play(int frames)
    {
        backend.advance(frames);
        inbox.deliverAll();
    }

    /**
     * A sound is paused, resumed and stopped by its handle; the three do nothing when it does not play.
     */
    @Test
    void testStopAndPause()
    {
        music.pause();
        music.resume();
        music.stop();
        assertFalse(music.isPaused());
        final int voice = audio.play(music);

        music.pause();
        play(SECOND);
        assertTrue(music.isPaused());
        assertTrue(audio.isPaused(voice));
        assertEquals(0L, backend.getPulledFrames(voice));
        music.resume();
        play(SECOND);
        assertFalse(music.isPaused());
        assertEquals(SECOND, backend.getPulledFrames(voice));

        music.stop();
        assertFalse(music.isPlaying());
        assertFalse(backend.isPlaying(voice));
        assertEquals(0, provider.getUnclosed());
        music.stop();
        assertEquals(0, audio.getLongPlayingCount());
    }

    /**
     * A fade-out ramps the voice to silence and stops it once silent; the gain of the handle does not change, so the
     * next play is heard, and the fade listener is not called.
     */
    @Test
    void testFadeOut()
    {
        music.setGain(0.5);
        final int voice = audio.play(music);

        music.fadeOut(1.0);

        assertEquals(0.5, music.getGain());
        assertEquals(0.0, backend.getFadeTarget(voice));
        play(SECOND / 2);
        assertEquals(0.25, backend.getGain(voice), EPSILON);
        assertTrue(music.isPlaying());
        play(SECOND / 2);
        assertFalse(music.isPlaying());
        assertFalse(backend.isPlaying(voice));
        assertEquals(0, provider.getUnclosed());
        assertTrue(faded.isEmpty());
        assertEquals(0.5, backend.getGain(audio.play(music)), EPSILON);
    }

    /**
     * A fade-out does nothing when the sound does not play, and an invalid duration is refused.
     */
    @Test
    void testFadeOutNotPlaying()
    {
        music.fadeOut(1.0);

        assertFalse(music.isPlaying());
        assertFalse(music.isPrepared());
        assertEquals(Audio.MAX_GAIN, music.getGain());
        assertThrows(IllegalArgumentException.class, () -> music.fadeOut(-1.0));
        assertThrows(IllegalArgumentException.class, () -> music.fadeOut(Double.NaN));
    }

    /**
     * No gain change brings a sound that fades out back: neither its own, nor a gain or a fade of its group, nor the
     * master gain.
     */
    @Test
    void testFadeOutIgnoresGains()
    {
        final int voice = audio.play(music);
        music.fadeOut(1.0);

        music.setGain(0.75);
        audio.setMasterGain(0.5);
        audio.getGroup(MixerGroup.MUSIC).setGain(0.5);
        audio.getGroup(MixerGroup.MUSIC).fade(1.0, 5.0);

        assertEquals(0.0, backend.getFadeTarget(voice));
        play(SECOND);
        assertFalse(music.isPlaying());
        assertEquals(0.75, music.getGain());
    }

    /**
     * A fade replaces the fade-out of its sound, which plays on, and its end reaches the fade listener.
     */
    @Test
    void testFadeReplacesFadeOut()
    {
        final int voice = audio.play(music);
        music.fadeOut(1.0);
        play(SECOND / 2);

        music.fade(1.0, 1.0);
        play(SECOND);

        assertTrue(music.isPlaying());
        assertEquals(1.0, backend.getGain(voice), EPSILON);
        assertEquals(List.of(Integer.valueOf(voice)), faded);
    }

    /**
     * A fade-in whose end is posted when a fade-out starts does not stop the sound at once: its end is dropped.
     */
    @Test
    void testFadeInEndingAtFadeOut()
    {
        final int voice = audio.play(music);
        music.fade(0.5, 1.0);
        backend.advance(SECOND);

        music.fadeOut(1.0);
        inbox.deliverAll();

        assertTrue(music.isPlaying());
        assertTrue(faded.isEmpty());
        play(SECOND / 2);
        assertEquals(0.25, backend.getGain(voice), EPSILON);
        play(SECOND / 2);
        assertFalse(music.isPlaying());
    }

    /**
     * A playlist fades its track out, then stops, and closes the track prepared ahead.
     */
    @Test
    void testPlaylistFadeOut()
    {
        final Playlist playlist = new Playlist(audio, music, loader.stream(MUSIC));
        playlist.fadeOut(1.0);
        assertThrows(IllegalArgumentException.class, () -> playlist.fadeOut(Double.POSITIVE_INFINITY));
        playlist.play();

        playlist.fadeOut(1.0);
        play(SECOND / 2);
        assertTrue(playlist.isPlaying());
        play(SECOND / 2);

        assertFalse(playlist.isPlaying());
        assertFalse(music.isPlaying());
        assertEquals(0, provider.getUnclosed());
        assertEquals(Audio.MAX_GAIN, music.getGain());
    }

    /**
     * A track that ends before its fade-out does ends the playlist: the next track, which would play at full gain, does
     * not start.
     */
    @Test
    void testPlaylistFadeOutLongerThanTrack()
    {
        final LongSound next = loader.stream(MUSIC);
        final Playlist playlist = new Playlist(audio, music, next);
        playlist.play();
        play(MUSIC_FRAMES - SECOND);

        playlist.fadeOut(2.0);
        play(SECOND + 1);

        assertFalse(playlist.isPlaying());
        assertFalse(next.isPlaying());
        assertEquals(0, provider.getUnclosed());
    }
}
