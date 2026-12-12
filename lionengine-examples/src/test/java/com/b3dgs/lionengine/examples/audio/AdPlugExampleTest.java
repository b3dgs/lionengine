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

import java.io.IOException;
import java.io.OutputStream;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.audio.LongSoundLoader;
import com.b3dgs.lionengine.audio.PcmFormat;
import com.b3dgs.lionengine.audio.codec.adplug.AdPlugTestMusic;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;

/**
 * Runs {@link AdPlugExample} on the test music of {@code audio-codec-adplug} (OPL register values of this project: a
 * DRO tone, a KSM song and its instruments, a D00 song of two subsongs) and the fake audio backend, headless
 * (REQ-DOC-001, REQ-AUDIO-002, ADR-0359, ADR-0368).
 */
final class AdPlugExampleTest
{
    /** Frames of the KSM song at 44,100 Hz. */
    private static final int LEVEL_FRAMES = 37_485;
    /** Frames of subsong 2 of the D00 song at 44,100 Hz. */
    private static final int JINGLE_FRAMES = 25_200;

    /**
     * Writes a file of the game data.
     *
     * @param memory The game data.
     * @param key The key.
     * @param bytes The bytes.
     * @throws IOException If writing fails.
     */
    private static void write(MemoryProvider memory, ResourceKey key, byte[] bytes) throws IOException
    {
        try (OutputStream output = memory.openWrite(key))
        {
            output.write(bytes);
        }
    }

    /**
     * The title plays once and ends; the level music, with the instruments of the game data, still loops after three
     * passes; stopping releases it; the jingle, the second subsong of its song, plays once and ends.
     *
     * @throws IOException If the music cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        write(memory, AdPlugExample.INSTRUMENTS, AdPlugTestMusic.instruments());
        write(memory, AdPlugExample.TITLE, AdPlugTestMusic.tone());
        write(memory, AdPlugExample.LEVEL, AdPlugTestMusic.ksm());
        write(memory, AdPlugExample.JINGLES, AdPlugTestMusic.twoSubsongs());
        final Resources resources = new Resources(memory);
        final LongSoundLoader loader = new LongSoundLoader(resources);
        final InboxSpy inbox = new InboxSpy();
        final FakeAudioBackend backend = new FakeAudioBackend(inbox);
        final Audio audio = new Audio(backend);

        AdPlugExample.register(resources, loader);
        final AdPlugExample.Music title = AdPlugExample.playTitle(loader, audio);
        assertEquals(new PcmFormat(AdPlugTestMusic.RATE, PcmFormat.STEREO), title.sound().getFormat());
        backend.advance(AdPlugTestMusic.TONE_FRAMES + 1);
        inbox.deliverAll();
        assertFalse(audio.isPlaying(title.voice()));
        title.sound().release();

        final AdPlugExample.Music level = AdPlugExample.playLevel(loader, audio);
        assertTrue(level.sound().isStreamed());
        assertTrue(level.sound().isLooping());
        backend.advance(3 * LEVEL_FRAMES);
        inbox.deliverAll();
        assertTrue(audio.isPlaying(level.voice()));
        assertEquals(3L * LEVEL_FRAMES, backend.getPulledFrames(level.voice()));

        AdPlugExample.stop(audio, level);
        assertTrue(level.sound().isReleased());
        assertEquals(0, backend.getPlayingCount());

        final AdPlugExample.Music jingle = AdPlugExample.playJingle(loader, audio);
        assertEquals(AdPlugExample.JINGLE, jingle.sound().getTrack());
        assertFalse(jingle.sound().isStreamed());
        backend.advance(JINGLE_FRAMES - 1);
        inbox.deliverAll();
        assertTrue(audio.isPlaying(jingle.voice()));
        backend.advance(2);
        inbox.deliverAll();
        assertFalse(audio.isPlaying(jingle.voice()));
        jingle.sound().release();
    }
}
