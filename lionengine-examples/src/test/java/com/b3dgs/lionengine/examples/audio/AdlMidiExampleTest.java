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
import com.b3dgs.lionengine.audio.codec.adlmidi.AdlMidiTestMusic;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;

/**
 * Runs {@link AdlMidiExample} on the test music of {@code audio-codec-adlmidi} (written by this project: a MIDI tune,
 * an XMIDI file of two songs, a WOPL bank) and the fake audio backend, headless (REQ-DOC-001, REQ-AUDIO-002,
 * ADR-0359, ADR-0369).
 */
final class AdlMidiExampleTest
{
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
     * The title plays once and ends; the level music, on the bank file of the game data, still loops after three
     * passes; stopping releases it; the jingle, the second song of the XMIDI file, plays once and ends.
     *
     * @throws IOException If the music cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        write(memory, AdlMidiExample.BANK, AdlMidiTestMusic.bank());
        write(memory, AdlMidiExample.TITLE, AdlMidiTestMusic.tone());
        write(memory, AdlMidiExample.SONGS, AdlMidiTestMusic.songs());
        final Resources resources = new Resources(memory);
        final LongSoundLoader loader = new LongSoundLoader(resources);
        final InboxSpy inbox = new InboxSpy();
        final FakeAudioBackend backend = new FakeAudioBackend(inbox);
        final Audio audio = new Audio(backend);

        AdlMidiExample.register(resources, loader);
        final AdlMidiExample.Music title = AdlMidiExample.playTitle(loader, audio);
        assertEquals(new PcmFormat(AdlMidiTestMusic.RATE, PcmFormat.STEREO), title.sound().getFormat());
        backend.advance(AdlMidiTestMusic.TONE_FRAMES + 1);
        inbox.deliverAll();
        assertFalse(audio.isPlaying(title.voice()));
        title.sound().release();

        final AdlMidiExample.Music level = AdlMidiExample.playLevel(loader, audio);
        assertEquals(AdlMidiExample.LEVEL, level.sound().getTrack());
        assertTrue(level.sound().isStreamed());
        assertTrue(level.sound().isLooping());
        backend.advance(3 * AdlMidiTestMusic.TONE_FRAMES);
        inbox.deliverAll();
        assertTrue(audio.isPlaying(level.voice()));
        assertEquals(3L * AdlMidiTestMusic.TONE_FRAMES, backend.getPulledFrames(level.voice()));

        AdlMidiExample.stop(audio, level);
        assertTrue(level.sound().isReleased());
        assertEquals(0, backend.getPlayingCount());

        final AdlMidiExample.Music jingle = AdlMidiExample.playJingle(loader, audio);
        assertEquals(AdlMidiExample.JINGLE, jingle.sound().getTrack());
        assertFalse(jingle.sound().isStreamed());
        backend.advance(AdlMidiTestMusic.HALF_FRAMES - 1);
        inbox.deliverAll();
        assertTrue(audio.isPlaying(jingle.voice()));
        backend.advance(2);
        inbox.deliverAll();
        assertFalse(audio.isPlaying(jingle.voice()));
        jingle.sound().release();
    }
}
