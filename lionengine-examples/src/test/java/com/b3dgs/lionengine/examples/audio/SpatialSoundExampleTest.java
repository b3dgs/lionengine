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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.audio.LongSoundLoader;
import com.b3dgs.lionengine.audio.MixerGroup;
import com.b3dgs.lionengine.audio.ShortSoundCache;
import com.b3dgs.lionengine.audio.WavWriter;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Runs {@link SpatialSoundExample} on WAV files built in memory and the fake audio backend, headless (REQ-DOC-001,
 * REQ-AUDIO-014 to REQ-AUDIO-016).
 */
final class SpatialSoundExampleTest
{
    /** Sample rate of the sounds. */
    private static final int RATE = 8_000;
    /** Frames of the loops and of the music: 1 s. */
    private static final int FRAMES = 8_000;
    /** Frames of the duck. */
    private static final int DUCK_FRAMES = (int) (SpatialSoundExample.DUCK_SECONDS * RATE);
    /** Tolerance of the comparisons. */
    private static final double EPSILON = 1e-9;

    /**
     * Writes a WAV file of a beep in memory.
     *
     * @param memory The memory provider.
     * @param key The key.
     * @throws IOException If writing fails.
     */
    private static void write(MemoryProvider memory, ResourceKey key) throws IOException
    {
        try (OutputStream output = memory.openWrite(key))
        {
            output.write(WavWriter.write(BeepExample.beep(220.0, (double) FRAMES / RATE, RATE), 16));
        }
    }

    /**
     * Enters the valley over a fake backend.
     *
     * @param audio The audio system.
     * @return The valley.
     * @throws IOException If the sounds cannot be written.
     */
    private static SpatialSoundExample.Valley enter(Audio audio) throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        write(memory, SpatialSoundExample.MOTOR);
        write(memory, SpatialSoundExample.WATERFALL);
        write(memory, SpatialSoundExample.THEME);
        final Resources resources = new Resources(memory);
        return SpatialSoundExample.enter(new ShortSoundCache(resources), new LongSoundLoader(resources), audio);
    }

    /**
     * The motor follows the car, its pitch the speed, the waterfall is heard once the camera comes near, the music
     * stays centered; leaving releases everything.
     *
     * @throws IOException If the sounds cannot be written.
     */
    @Test
    void testDrive() throws IOException
    {
        final FakeAudioBackend backend = new FakeAudioBackend(new InboxSpy());
        final Audio audio = new Audio(backend);
        final SpatialSoundExample.Valley valley = enter(audio);
        final int motor = valley.motorVoice();
        final int waterfall = backend.getPlayingVoices().get(1);
        final int theme = backend.getPlayingVoices().get(2);
        assertEquals(Audio.NORMAL_PITCH, backend.getPitch(motor));
        assertEquals(1.0, backend.getGain(motor), EPSILON);
        assertEquals(Audio.MAX_PAN, backend.getPan(waterfall));
        assertEquals(0.0, backend.getGain(waterfall), EPSILON);

        SpatialSoundExample.update(audio, valley, 10.0, SpatialSoundExample.MAX_SPEED / 2.0, 0.0);
        assertEquals(1.5, backend.getPitch(motor), EPSILON);
        assertEquals(0.5, backend.getPan(motor), EPSILON);
        assertEquals(10.0 / 15.0, backend.getGain(motor), EPSILON);
        SpatialSoundExample.update(audio, valley, 26.0, 2.0 * SpatialSoundExample.MAX_SPEED, 24.0);
        assertEquals(Audio.MAX_PITCH, backend.getPitch(motor), EPSILON);
        assertEquals(0.1, backend.getPan(motor), EPSILON);
        assertEquals(1.0, backend.getGain(motor), EPSILON);
        assertEquals(0.3, backend.getPan(waterfall), EPSILON);
        assertEquals(14.0 / 15.0, backend.getGain(waterfall), EPSILON);
        assertEquals(Audio.CENTER_PAN, backend.getPan(theme));
        assertEquals(1.0, backend.getGain(theme), EPSILON);

        SpatialSoundExample.exit(audio, valley);
        assertEquals(0, backend.getPlayingCount());
        assertTrue(valley.motor().isReleased());
        assertTrue(valley.waterfall().isReleased());
        assertTrue(valley.theme().isReleased());
    }

    /**
     * The pause menu ducks the music and muffles every sound, and its exit restores them.
     *
     * @throws IOException If the sounds cannot be written.
     */
    @Test
    void testPauseMenu() throws IOException
    {
        final InboxSpy inbox = new InboxSpy();
        final FakeAudioBackend backend = new FakeAudioBackend(inbox);
        final Audio audio = new Audio(backend);
        final SpatialSoundExample.Valley valley = enter(audio);
        final int motor = valley.motorVoice();
        final int waterfall = backend.getPlayingVoices().get(1);
        final int theme = backend.getPlayingVoices().get(2);
        SpatialSoundExample.update(audio, valley, 26.0, 2.0 * SpatialSoundExample.MAX_SPEED, 24.0);

        SpatialSoundExample.openPauseMenu(audio);
        assertEquals(SpatialSoundExample.PAUSE_CUTOFF, backend.getLowPass(theme));
        assertEquals(SpatialSoundExample.PAUSE_CUTOFF, backend.getLowPass(motor));
        assertEquals(SpatialSoundExample.PAUSE_CUTOFF, backend.getLowPass(waterfall));
        backend.advance(DUCK_FRAMES);
        inbox.deliverAll();
        assertEquals(SpatialSoundExample.DUCK_GAIN, backend.getGain(theme), EPSILON);
        assertEquals(14.0 / 15.0, backend.getGain(waterfall), EPSILON);

        SpatialSoundExample.closePauseMenu(audio);
        backend.advance(DUCK_FRAMES);
        inbox.deliverAll();
        assertEquals(1.0, backend.getGain(theme), EPSILON);
        assertEquals(Audio.NO_LOW_PASS, backend.getLowPass(theme));
        assertEquals(Audio.NO_LOW_PASS, backend.getLowPass(motor));
        assertEquals(Audio.NO_LOW_PASS, audio.getGroup(MixerGroup.EFFECTS).getLowPass());
        SpatialSoundExample.exit(audio, valley);
    }
}
