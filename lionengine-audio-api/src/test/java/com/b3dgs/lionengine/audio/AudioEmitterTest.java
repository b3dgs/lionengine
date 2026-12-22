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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Tests of the emitters, the listener and the low-pass filter of the groups of {@link Audio} on
 * {@link FakeAudioBackend}: the pan and the pitch of an emitter given at the play and followed while the voice plays,
 * the pan and the distance factor of a positional emitter relative to the listener and the range, the low-pass cutoff
 * of a group, the refusals, and no allocation on the update paths (ADR-0033, ADR-0213, REQ-AUDIO-014 to
 * REQ-AUDIO-016).
 */
final class AudioEmitterTest
{
    /** Sample rate of the sounds: one frame per millisecond. */
    private static final int RATE = 1_000;
    /** Format of the short sounds. */
    private static final PcmFormat FORMAT = new PcmFormat(RATE, PcmFormat.MONO);
    /** Key of the short sound. */
    private static final ResourceKey HUM = new ResourceKey("sounds/hum.wav");
    /** Key of the music. */
    private static final ResourceKey MUSIC = new ResourceKey("music/theme.wav");
    /** Frames of the short sound: 2 s. */
    private static final int FRAMES = 2_000;
    /** Frames of the music. */
    private static final int MUSIC_FRAMES = 20_000;
    /** Tolerance of the comparisons. */
    private static final double EPSILON = 1e-9;
    /** A cutoff of the tests, in Hz. */
    private static final double CUTOFF = 800.0;
    /** Rounds of the allocation test. */
    private static final int ITERATIONS = 10_000;
    /** Bytes tolerated by the allocation test, for the measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1_024L;

    /** The inbox of the backend. */
    private InboxSpy inbox;
    /** The fake backend. */
    private FakeAudioBackend backend;
    /** The cache. */
    private ShortSoundCache cache;
    /** The long sound loader. */
    private LongSoundLoader loader;
    /** The audio system. */
    private Audio audio;
    /** The short sound. */
    private ShortSound hum;
    /** The emitter. */
    private SoundEmitter emitter;

    /**
     * Creates the backend, the sounds, the audio system and an emitter.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(HUM, WavWriter.write(new PcmBuffer(FORMAT, new short[FRAMES]), 16));
        provider.put(MUSIC, LongSoundTest.wav(MUSIC_FRAMES));
        inbox = new InboxSpy();
        backend = new FakeAudioBackend(inbox);
        final Resources resources = new Resources(provider);
        cache = new ShortSoundCache(resources);
        loader = new LongSoundLoader(resources);
        audio = new Audio(backend);
        hum = cache.load(HUM);
        emitter = new SoundEmitter();
    }

    /**
     * Without an emitter, a voice is centered, at the normal pitch and unfiltered; a new emitter is centered, at the
     * normal pitch, not positional; the defaults of the system are the listener at the origin and the default range.
     */
    @Test
    void testDefaults()
    {
        final int voice = audio.play(hum);

        assertEquals(Audio.CENTER_PAN, backend.getPan(voice));
        assertEquals(Audio.NORMAL_PITCH, backend.getPitch(voice));
        assertEquals(Audio.NO_LOW_PASS, backend.getLowPass(voice));
        assertEquals(Audio.CENTER_PAN, emitter.getPan());
        assertEquals(Audio.NORMAL_PITCH, emitter.getPitch());
        assertFalse(emitter.isPositional());
        assertEquals(0.0, emitter.getX());
        assertEquals(0.0, emitter.getY());
        assertEquals(0.0, audio.getListenerX());
        assertEquals(0.0, audio.getListenerY());
        assertEquals(Audio.DEFAULT_NEAR_DISTANCE, audio.getNearDistance());
        assertEquals(Audio.DEFAULT_FAR_DISTANCE, audio.getFarDistance());
        assertEquals(Audio.NO_LOW_PASS, audio.getGroup(MixerGroup.MUSIC).getLowPass());
    }

    /**
     * A voice starts with the pan and the pitch of its emitter, and follows the changes of the emitter while it plays;
     * a voice without the emitter keeps its values; a voice that ended no longer follows.
     */
    @Test
    void testPanAndPitch()
    {
        emitter.setPan(-0.5);
        emitter.setPitch(1.5);
        final int voice = audio.play(hum, Audio.DEFAULT_PRIORITY, emitter);
        final int other = audio.play(hum);

        assertEquals(-0.5, backend.getPan(voice));
        assertEquals(1.5, backend.getPitch(voice));
        emitter.setPan(Audio.MAX_PAN);
        emitter.setPitch(Audio.MIN_PITCH);
        assertEquals(Audio.MAX_PAN, backend.getPan(voice));
        assertEquals(Audio.MIN_PITCH, backend.getPitch(voice));
        assertEquals(Audio.CENTER_PAN, backend.getPan(other));
        assertEquals(Audio.NORMAL_PITCH, backend.getPitch(other));
        assertEquals(1.0, backend.getGain(voice));

        audio.stop(voice);
        emitter.setPan(Audio.MIN_PAN);
        assertFalse(backend.isPlaying(voice));
        assertEquals(Audio.CENTER_PAN, backend.getPan(other));
    }

    /**
     * The pitch changes the time a voice plays: at the highest pitch, a sound ends in half its frames.
     */
    @Test
    void testPitchShortensTheVoice()
    {
        emitter.setPitch(Audio.MAX_PITCH);
        final int voice = audio.play(hum, Audio.DEFAULT_PRIORITY, emitter);

        backend.advance(FRAMES / 2 - 1);
        inbox.deliverAll();
        assertTrue(audio.isPlaying(voice));
        backend.advance(1);
        inbox.deliverAll();
        assertFalse(audio.isPlaying(voice));
    }

    /**
     * A positional emitter takes its pan from its horizontal offset over the far distance and a distance factor of its
     * gain from its distance to the listener: full within the near distance, linear to {@code 0} at the far distance,
     * {@code 0} beyond; its own pan is not used until its position is cleared.
     */
    @Test
    void testPositional()
    {
        emitter.setPan(Audio.MIN_PAN);
        emitter.setPosition(4.0, 0.0);
        final int voice = audio.play(hum, Audio.DEFAULT_PRIORITY, emitter);

        assertTrue(emitter.isPositional());
        assertEquals(0.2, backend.getPan(voice), EPSILON);
        assertEquals(1.0, backend.getGain(voice), EPSILON);
        emitter.setPosition(-8.0, 9.0);
        assertEquals(-0.4, backend.getPan(voice), EPSILON);
        assertEquals((20.0 - Math.hypot(8.0, 9.0)) / 15.0, backend.getGain(voice), EPSILON);
        emitter.setPosition(-30.0, 0.0);
        assertEquals(Audio.MIN_PAN, backend.getPan(voice), EPSILON);
        assertEquals(0.0, backend.getGain(voice), EPSILON);
        assertTrue(audio.isPlaying(voice));

        emitter.clearPosition();
        assertFalse(emitter.isPositional());
        assertEquals(Audio.MIN_PAN, backend.getPan(voice));
        assertEquals(1.0, backend.getGain(voice), EPSILON);
    }

    /**
     * The listener and the range move the pan and the gain of every positional voice at once, not of the others; the
     * distance factor multiplies master × group × sound.
     */
    @Test
    void testListenerAndRange()
    {
        emitter.setPosition(10.0, 0.0);
        final int voice = audio.play(hum, Audio.DEFAULT_PRIORITY, emitter);
        final SoundEmitter panned = new SoundEmitter();
        panned.setPan(0.25);
        final int still = audio.play(hum, Audio.DEFAULT_PRIORITY, panned);
        audio.setMasterGain(0.5);
        hum.setGain(0.5);

        assertEquals(0.25 * 10.0 / 15.0, backend.getGain(voice), EPSILON);
        audio.setListener(10.0, 3.0);
        assertEquals(10.0, audio.getListenerX());
        assertEquals(3.0, audio.getListenerY());
        assertEquals(Audio.CENTER_PAN, backend.getPan(voice), EPSILON);
        assertEquals(0.25, backend.getGain(voice), EPSILON);
        audio.setSpatialRange(1.0, 5.0);
        assertEquals(1.0, audio.getNearDistance());
        assertEquals(5.0, audio.getFarDistance());
        assertEquals(0.25 * 2.0 / 4.0, backend.getGain(voice), EPSILON);
        audio.setListener(14.0, 0.0);
        assertEquals(-0.8, backend.getPan(voice), EPSILON);
        assertEquals(0.25 * 0.25, backend.getGain(voice), EPSILON);
        audio.getGroup(MixerGroup.EFFECTS).setGain(0.5);
        assertEquals(0.125 * 0.25, backend.getGain(voice), EPSILON);

        assertEquals(0.25, backend.getPan(still));
        assertEquals(0.125, backend.getGain(still), EPSILON);
    }

    /**
     * A fade of a positional voice ramps to its effective gain, distance factor included.
     */
    @Test
    void testFadeOfPositional()
    {
        emitter.setPosition(0.0, 12.5);
        final int voice = audio.play(hum, Audio.DEFAULT_PRIORITY, emitter);

        hum.fade(0.5, 0.0);

        assertEquals(0.25, backend.getFadeTarget(voice), EPSILON);
    }

    /**
     * A random variant set, every layer of a composed set and a long sound follow their emitter; a voice that ended
     * leaves its slot without its emitter.
     */
    @Test
    void testVariantSetsAndLongSound()
    {
        emitter.setPitch(1.25);
        final VariantSet random = VariantSet.random(1L, hum, cache.load(HUM));
        final VariantSet composed = VariantSet.composed(hum, cache.load(HUM));
        final int[] voices = new int[2];
        final int variant = audio.play(random, Audio.DEFAULT_PRIORITY, emitter);
        assertEquals(2, audio.playAll(composed, Audio.DEFAULT_PRIORITY, emitter, voices));
        final int layer = voices[0];
        assertEquals(1, audio.playAll(random, Audio.DEFAULT_PRIORITY, emitter, voices));
        final LongSound music = loader.stream(MUSIC);
        final int musicVoice = audio.play(music, emitter);

        emitter.setPan(0.75);

        for (final int voice : new int[]
        {
            variant, layer, voices[0], musicVoice
        })
        {
            assertEquals(1.25, backend.getPitch(voice), "Voice " + voice);
            assertEquals(0.75, backend.getPan(voice), "Voice " + voice);
        }
        audio.stop(musicVoice);
        emitter.setPan(Audio.CENTER_PAN);
        assertTrue(Double.isNaN(backend.getPan(musicVoice)));
        assertEquals(Audio.CENTER_PAN, backend.getPan(variant));
        music.release();
    }

    /**
     * The low-pass cutoff of a group reaches every voice of the group at once, long and short, and a voice played
     * later from its play; the voices of other groups keep theirs.
     */
    @Test
    void testLowPass()
    {
        final MixerGroup effects = audio.getGroup(MixerGroup.EFFECTS);
        final MixerGroup music = audio.getGroup(MixerGroup.MUSIC);
        final int effect = audio.play(hum);
        final LongSound theme = loader.decode(MUSIC);
        final int musicVoice = audio.play(theme);

        music.setLowPass(CUTOFF);

        assertEquals(CUTOFF, music.getLowPass());
        assertEquals(CUTOFF, backend.getLowPass(musicVoice));
        assertEquals(Audio.NO_LOW_PASS, backend.getLowPass(effect));
        effects.setLowPass(CUTOFF / 2.0);
        assertEquals(CUTOFF / 2.0, backend.getLowPass(effect));
        hum.setGroup(MixerGroup.MUSIC);
        final int later = audio.play(hum);
        assertEquals(CUTOFF, backend.getLowPass(later));
        music.setLowPass(Audio.NO_LOW_PASS);
        assertEquals(Audio.NO_LOW_PASS, backend.getLowPass(musicVoice));
        assertEquals(Audio.NO_LOW_PASS, backend.getLowPass(later));
        assertEquals(CUTOFF / 2.0, backend.getLowPass(effect));
        theme.release();
    }

    /**
     * Invalid values are refused and change nothing; an emitter never played changes nothing in the backend.
     */
    @Test
    void testRefused()
    {
        final MixerGroup music = audio.getGroup(MixerGroup.MUSIC);
        assertThrows(IllegalArgumentException.class, () -> emitter.setPan(1.5));
        assertThrows(IllegalArgumentException.class, () -> emitter.setPan(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> emitter.setPitch(0.25));
        assertThrows(IllegalArgumentException.class, () -> emitter.setPitch(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> emitter.setPosition(Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class, () -> emitter.setPosition(0.0, Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> audio.setListener(Double.NEGATIVE_INFINITY, 0.0));
        assertThrows(IllegalArgumentException.class, () -> audio.setListener(0.0, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> audio.setSpatialRange(-1.0, 5.0));
        assertThrows(IllegalArgumentException.class, () -> audio.setSpatialRange(5.0, 5.0));
        assertThrows(IllegalArgumentException.class, () -> audio.setSpatialRange(1.0, Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> audio.setSpatialRange(Double.NaN, 5.0));
        assertThrows(IllegalArgumentException.class, () -> music.setLowPass(0.0));
        assertThrows(IllegalArgumentException.class, () -> music.setLowPass(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> audio.play((ShortSound) null, Audio.DEFAULT_PRIORITY, emitter));

        assertEquals(Audio.CENTER_PAN, emitter.getPan());
        assertEquals(Audio.NORMAL_PITCH, emitter.getPitch());
        assertFalse(emitter.isPositional());
        assertEquals(Audio.DEFAULT_NEAR_DISTANCE, audio.getNearDistance());
        assertEquals(Audio.NO_LOW_PASS, music.getLowPass());
        emitter.setPosition(1.0, 2.0);
        assertEquals(1.0, emitter.getX());
        assertEquals(2.0, emitter.getY());
        assertEquals(0, backend.getPlayingCount());
    }

    /**
     * Moving an emitter, the listener and the cutoff of a group allocates nothing.
     */
    @Test
    void testNoAllocation()
    {
        emitter.setPosition(3.0, 0.0);
        audio.play(hum, Audio.DEFAULT_PRIORITY, emitter);
        final LongSound theme = loader.decode(MUSIC);
        theme.setLooping(true);
        audio.play(theme, emitter);
        hum.setLooping(true);
        audio.play(hum, Audio.DEFAULT_PRIORITY, emitter);
        final MixerGroup music = audio.getGroup(MixerGroup.MUSIC);
        move();

        final long allocated = AllocationMeasure.steadyState(this::move, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, "Allocated " + allocated + " bytes");
        assertEquals(CUTOFF, music.getLowPass());
        theme.release();
    }

    /**
     * Moves the emitter and the listener, changes the pitch and the cutoff, {@link #ITERATIONS} times.
     */
    private void move()
    {
        final MixerGroup music = audio.getGroup(MixerGroup.MUSIC);
        for (int i = 0; i < ITERATIONS; i++)
        {
            emitter.setPosition(i % 30, 0.0);
            emitter.setPitch(Audio.MIN_PITCH + i % 3 * 0.5);
            audio.setListener(0.0, i % 7);
            music.setLowPass(CUTOFF);
        }
    }
}
