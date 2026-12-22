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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.audio.SilentAudioBackend;

/**
 * Tests of the game logic of {@link JavaSoundExample}, headless: on the {@link FakeAudioBackend} and on a machine
 * without sound device (REQ-AUDIO-002, ADR-0464).
 */
final class JavaSoundExampleTest
{
    /** Frames of the music until it is silent, at its rate of 22,050 Hz. */
    private static final int MUSIC_FRAMES = (int) (JavaSoundExample.MUSIC_SECONDS * 22_050);

    /**
     * The effect plays over the music, which fades to silence, stops, and is released with it.
     */
    @Test
    void testPlay()
    {
        final InboxSpy inbox = new InboxSpy();
        final FakeAudioBackend backend = new FakeAudioBackend(inbox);

        final JavaSoundExample.Sounds sounds = JavaSoundExample.enter(new Audio(backend), SoundFiles.createResources());

        assertEquals(1, backend.getPlayed().size());
        assertEquals(1, backend.getStreams().size());
        backend.advance(MUSIC_FRAMES - 1);
        inbox.deliverAll();
        assertTrue(sounds.music().isPlaying());
        backend.advance(1);
        inbox.deliverAll();
        assertFalse(sounds.music().isPlaying());
        assertEquals(0, backend.getPlayingCount());
        sounds.release();
        assertTrue(sounds.chime().isReleased());
        assertTrue(sounds.music().isReleased());
    }

    /**
     * Without sound device the same code runs, and the example ends at once.
     */
    @Test
    void testSilent()
    {
        final Audio audio = new Audio(new SilentAudioBackend());

        final JavaSoundExample.Sounds sounds = JavaSoundExample.enter(audio, SoundFiles.createResources());

        assertFalse(sounds.music().isPlaying());
        sounds.release();
        assertTrue(sounds.music().isReleased());
    }
}
