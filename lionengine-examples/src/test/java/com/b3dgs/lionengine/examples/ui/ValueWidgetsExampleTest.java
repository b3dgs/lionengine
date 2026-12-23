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
package com.b3dgs.lionengine.examples.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.io.OutputStream;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.audio.MixerGroup;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link ValueWidgetsExample} on a font image built in memory and the fake audio backend (REQ-DOC-001,
 * REQ-UI-005).
 */
final class ValueWidgetsExampleTest
{
    /** Tolerance of the gain comparisons. */
    private static final double EPSILON = 1e-9;

    /**
     * The script flips the toggle, goes through the choice and wraps, lowers the slider by three steps of 5 with a held
     * direction, then drags it with the mouse from 0 to 50, one change told per value; each value sets the music gain,
     * 0.5 at the end. The frame has the fill, the track and the knob of the focused slider on the layer of the fills,
     * the knob at 65 % of the track, and the markers around its number; every image and texture is released.
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(MenuExample.FONT_IMAGE))
        {
            output.write(PngWriter.rgba(128, 24, new int[128 * 24]).write());
        }
        final RecordingBackend backend = new RecordingBackend();
        final ImageCache cache = new ImageCache(new Resources(memory), backend);
        final CommandBuffer commands = new CommandBuffer(320, 180, 64);
        final Audio audio = new Audio(new FakeAudioBackend(new InboxSpy()));

        final List<String> events = ValueWidgetsExample.run(cache, backend, commands, audio);

        assertEquals(List.of("fullscreen ON",
                             "move difficulty",
                             "difficulty NORMAL",
                             "difficulty HARD",
                             "difficulty EASY",
                             "move music",
                             "music 75",
                             "music 70",
                             "music 65",
                             "music 0",
                             "music 15",
                             "music 25",
                             "music 40",
                             "music 50",
                             "back"),
                     events);
        assertEquals(0.5, audio.getGroup(MixerGroup.MUSIC).getGain(), EPSILON);
        assertEquals(0, cache.size());

        final int texts = "FULLSCREEN".length()
                          + "ON".length()
                          + "DIFFICULTY".length()
                          + "EASY".length()
                          + "MUSIC".length()
                          + "65".length()
                          + 2
                          + "RETURN".length();
        assertEquals(3 + texts, commands.size());
        final int fill = "FULLSCREEN".length() + "ON".length() + "DIFFICULTY".length() + "EASY".length();
        final RenderCommand command = new RenderCommand();
        // The fill, added after the first texts, is drawn first.
        commands.read(0, command);
        assertEquals(76.0F, command.getY());
        assertEquals(0x40FFFFFF, command.getTint());
        commands.readEntry(fill, command);
        assertEquals(0x40FFFFFF, command.getTint());
        assertEquals(76.0F, command.getY());
        assertEquals(ValueWidgetsExample.LAYER, command.getLayer());
        commands.readEntry(fill + 1, command);
        assertEquals(160.0F, command.getX());
        assertEquals(82.0F, command.getY());
        assertEquals(80.0F, command.getScaleX());
        assertEquals(0xFF808080, command.getTint());
        commands.readEntry(fill + 2, command);
        assertEquals(160.0F + 52.0F - 1.0F, command.getX());
        assertEquals(79.0F, command.getY());
        assertEquals(ValueWidgetsExample.LAYER, command.getLayer());

        final int before = fill + 3 + "MUSIC".length() + "65".length();
        commands.read(before, command);
        assertEquals(258.0F - 12.0F - 5.0F - 6.0F, command.getX());
        commands.readEntry(before, command);
        assertEquals(258.0F - 12.0F - 5.0F - 6.0F, command.getX());
        assertEquals(ValueWidgetsExample.MARKER, command.getTint());
        assertEquals(ValueWidgetsExample.LAYER + 1, command.getLayer());
        final int after = before + 1;
        commands.readEntry(after, command);
        assertEquals(258.0F + 5.0F, command.getX());
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, command);
            assertFalse(backend.isAlive(command.getTexture()));
        }
    }
}
