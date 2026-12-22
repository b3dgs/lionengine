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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Binding of {@link SilentAudioBackend} to the part of the contract of the backends that needs no voice, and tests of
 * an {@link Audio} over it (ADR-0464): a game runs the same code with and without sound device.
 */
final class SilentAudioBackendTest extends AudioBackendRefusalContract
{
    /** Key of a sound. */
    private static final ResourceKey SOUND = new ResourceKey("sounds/beep.wav");
    /** Key of a missing sound. */
    private static final ResourceKey MISSING = new ResourceKey("sounds/missing.wav");

    /** The resources. */
    private FakeResourceProvider provider;
    /** The loader. */
    private LongSoundLoader loader;

    /**
     * Creates the resources.
     */
    @BeforeEach
    void prepare()
    {
        provider = new FakeResourceProvider(false);
        provider.put(SOUND, LongSoundTest.wav(100));
        loader = new LongSoundLoader(new Resources(provider));
    }

    @Override
    protected AudioBackend createBackend(InboxSpy inbox)
    {
        return new SilentAudioBackend();
    }

    @Override
    protected void advance(AudioBackend backend, int frames)
    {
        // No voice plays, so no time passes for one.
    }

    /**
     * Every voice is busy: a play returns no voice, a stream is not read, and nothing is ever reported.
     */
    @Test
    void testNoVoice()
    {
        final AudioBackend backend = new SilentAudioBackend();
        final List<Integer> ends = new ArrayList<>();
        backend.setVoiceListener(ends::add);
        backend.setFadeListener(ends::add);
        final CountingStream stream = new CountingStream(FRAMES);

        assertTrue(backend.getMaxVoices() >= Audio.DEFAULT_MAX_VOICES);
        assertEquals(AudioBackend.NO_VOICE, backend.play(sound(FRAMES), 1.0, true));
        assertEquals(AudioBackend.NO_VOICE, backend.play(stream, 1.0));
        backend.pause(AudioBackend.NO_VOICE);
        backend.resume(AudioBackend.NO_VOICE);
        backend.stop(AudioBackend.NO_VOICE);
        backend.pauseOutput();
        backend.resumeOutput();

        assertFalse(backend.isPlaying(AudioBackend.NO_VOICE));
        assertEquals(0, stream.getCalls());
        assertTrue(ends.isEmpty());
        backend.close();
    }

    /**
     * Short sounds and variant sets are not played, whatever the policy and however many; a missing one still fails.
     *
     * @param policy The policy.
     */
    @ParameterizedTest
    @EnumSource(VoicePolicy.class)
    void testShortSounds(VoicePolicy policy)
    {
        final Audio audio = new Audio(new SilentAudioBackend(), 1, policy);
        final ShortSoundCache cache = new ShortSoundCache(new Resources(provider));
        final ShortSound beep = cache.load(SOUND);
        final ShortSound missing = cache.loadLazily(MISSING);

        assertEquals(AudioBackend.NO_VOICE, audio.play(beep));
        assertEquals(AudioBackend.NO_VOICE, audio.play(beep, new SoundEmitter()));
        assertEquals(0, audio.playAll(VariantSet.composed(beep), Audio.DEFAULT_PRIORITY, new int[1]));
        assertEquals(0, audio.getPlayingCount());
        assertThrows(ResourceException.class, () -> audio.play(missing));
    }

    /**
     * A long sound is prepared, not played, and its controls do nothing; its release closes it.
     */
    @Test
    void testLongSound()
    {
        final Audio audio = new Audio(new SilentAudioBackend());
        final LongSound music = loader.stream(SOUND);

        assertEquals(AudioBackend.NO_VOICE, audio.play(music));
        assertEquals(AudioBackend.NO_VOICE, audio.play(music));

        assertTrue(music.isPrepared());
        assertFalse(music.isPlaying());
        music.fadeOut(1.0);
        music.pause();
        music.stop();
        assertEquals(0, audio.getLongPlayingCount());
        music.release();
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * A playlist does not start: no track is read, no failure is reported, and its controls do nothing.
     */
    @Test
    void testPlaylist()
    {
        final Audio audio = new Audio(new SilentAudioBackend());
        final List<Integer> failures = new ArrayList<>();
        final Playlist playlist = new Playlist(audio, loader.stream(SOUND), loader.stream(MISSING));
        playlist.setLooping(true);
        playlist.setListener((list, track, exception) -> failures.add(Integer.valueOf(track)));

        playlist.play();
        playlist.pause();
        playlist.fadeOut(1.0);

        assertFalse(playlist.isPlaying());
        assertFalse(playlist.isPaused());
        assertTrue(failures.isEmpty());
        assertEquals(0, provider.getOpened());
        playlist.stop();
    }
}
