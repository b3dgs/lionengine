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
import com.b3dgs.lionengine.audio.codec.sc68.Sc68TestMusic;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;

/**
 * Runs {@link Sc68Example} on the test music of {@code audio-codec-sc68} (68000 code of this project: a tone, a
 * stand-in player and a module) and the fake audio backend, headless (REQ-DOC-001, REQ-AUDIO-002, ADR-0358,
 * ADR-0359).
 */
final class Sc68ExampleTest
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
     * The title plays once and ends; the level module, without player, plays with the player taken from the module
     * saved with it, and still loops after three passes; stopping releases it; the jingle, its second subsong, half
     * as long, plays once and ends.
     *
     * @throws IOException If the music cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        final byte[] module = Sc68TestMusic.twoSubsongs();
        final byte[] player = Sc68TestMusic.player();
        final byte[] saved = new byte[player.length + module.length];
        System.arraycopy(player, 0, saved, 0, player.length);
        System.arraycopy(module, 0, saved, player.length, module.length);
        write(memory, Sc68Example.PLAYER, saved);
        write(memory, Sc68Example.TITLE, Sc68TestMusic.tone());
        write(memory, Sc68Example.LEVEL, module);
        final Resources resources = new Resources(memory);
        final LongSoundLoader loader = new LongSoundLoader(resources);
        final InboxSpy inbox = new InboxSpy();
        final FakeAudioBackend backend = new FakeAudioBackend(inbox);
        final Audio audio = new Audio(backend);
        final int frames = Sc68TestMusic.TONE_FRAMES;

        Sc68Example.register(resources, loader);
        final Sc68Example.Music title = Sc68Example.playTitle(loader, audio);
        assertEquals(new PcmFormat(Sc68TestMusic.RATE, PcmFormat.STEREO), title.sound().getFormat());
        backend.advance(frames + 1);
        inbox.deliverAll();
        assertFalse(audio.isPlaying(title.voice()));
        title.sound().release();

        final Sc68Example.Music level = Sc68Example.playLevel(loader, audio);
        assertTrue(level.sound().isStreamed());
        assertTrue(level.sound().isLooping());
        backend.advance(3 * frames);
        inbox.deliverAll();
        assertTrue(audio.isPlaying(level.voice()));
        assertEquals(3L * frames, backend.getPulledFrames(level.voice()));

        Sc68Example.stop(audio, level);
        assertTrue(level.sound().isReleased());
        assertEquals(0, backend.getPlayingCount());

        final Sc68Example.Music jingle = Sc68Example.playJingle(loader, audio);
        assertEquals(Sc68Example.JINGLE, jingle.sound().getTrack());
        assertFalse(jingle.sound().isStreamed());
        backend.advance(frames / 2 - 1);
        inbox.deliverAll();
        assertTrue(audio.isPlaying(jingle.voice()));
        backend.advance(2);
        inbox.deliverAll();
        assertFalse(audio.isPlaying(jingle.voice()));
        jingle.sound().release();
    }
}
