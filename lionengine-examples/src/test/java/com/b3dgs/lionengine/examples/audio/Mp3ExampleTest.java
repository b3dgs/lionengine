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
import java.io.InputStream;
import java.io.OutputStream;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.audio.LongSound;
import com.b3dgs.lionengine.audio.LongSoundLoader;
import com.b3dgs.lionengine.audio.PcmFormat;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Runs {@link Mp3Example} on an MP3 file of the test resources and the fake audio backend, headless (REQ-DOC-001,
 * REQ-AUDIO-002, ADR-0596).
 */
final class Mp3ExampleTest
{
    /** Frames of the music: 5 s at 22,050 Hz. */
    private static final int MUSIC_FRAMES = 110_250;

    /**
     * The music streams in a loop and still plays after three passes, each of the exact length of the sound encoded; it
     * stops when the level releases it.
     *
     * @throws IOException If the music cannot be copied.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        try (InputStream input = Mp3ExampleTest.class.getResourceAsStream("level.mp3");
             OutputStream output = memory.openWrite(Mp3Example.MUSIC))
        {
            input.transferTo(output);
        }
        final LongSoundLoader loader = new LongSoundLoader(new Resources(memory), Mp3Example.createDecoders());
        final InboxSpy inbox = new InboxSpy();
        final FakeAudioBackend backend = new FakeAudioBackend(inbox);

        final LongSound music = Mp3Example.enter(loader, new Audio(backend));
        assertTrue(music.isStreamed());
        assertEquals(new PcmFormat(22_050, PcmFormat.MONO), music.getFormat());

        backend.advance(3 * MUSIC_FRAMES);
        inbox.deliverAll();
        assertTrue(music.isPlaying());
        assertEquals(3L * MUSIC_FRAMES, backend.getPulledFrames(backend.getPlayingVoices().get(0)));

        music.release();
        assertEquals(0, backend.getPlayingCount());
    }
}
