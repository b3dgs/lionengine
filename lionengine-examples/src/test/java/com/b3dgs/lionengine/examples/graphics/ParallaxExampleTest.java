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
package com.b3dgs.lionengine.examples.graphics;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.OutputStream;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link ParallaxExample}: three layers at their scroll, drift and layer (REQ-SPRITE-012, REQ-DOC-001).
 */
final class ParallaxExampleTest
{
    /**
     * Creates the test.
     */
    ParallaxExampleTest()
    {
        super();
    }

    /**
     * Writes an image.
     *
     * @param memory The provider.
     * @param key The key.
     * @param height The height.
     * @throws IOException If the image cannot be written.
     */
    private static void write(MemoryProvider memory, ResourceKey key, int height) throws IOException
    {
        try (OutputStream output = memory.openWrite(key))
        {
            output.write(PngWriter.rgba(160, height, new int[160 * height]).write());
        }
    }

    /**
     * The mountains start at -30, the clouds at -110, the hills at -150, each repeated to cover the frame.
     *
     * @throws IOException If an image cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        write(memory, ParallaxExample.MOUNTAINS, 80);
        write(memory, ParallaxExample.CLOUDS, 40);
        write(memory, ParallaxExample.HILLS, 60);

        final CommandBuffer commands = ParallaxExample.run(new Resources(memory), new RecordingBackend());

        assertEquals(9, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(-30.0F, command.getX());
        assertEquals(60.0F, command.getY());
        commands.readEntry(3, command);
        assertEquals(-110.0F, command.getX());
        assertEquals(1, command.getLayer());
        commands.readEntry(6, command);
        assertEquals(-150.0F, command.getX());
        commands.readEntry(8, command);
        assertEquals(170.0F, command.getX());
        assertEquals(2, command.getLayer());
    }

    /**
     * The first rows of the hills follow a tenth of the scroll, the next ones a quarter, the rest half of it, each band
     * under the one before.
     *
     * @throws IOException If an image cannot be written.
     */
    @Test
    void testBands() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        write(memory, ParallaxExample.HILLS, 60);

        final CommandBuffer commands = ParallaxExample.runBands(new Resources(memory), new RecordingBackend());

        assertEquals(9, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(-30.0F, command.getX());
        assertEquals(120.0F, command.getY());
        commands.readEntry(3, command);
        assertEquals(-75.0F, command.getX());
        assertEquals(136.0F, command.getY());
        commands.readEntry(6, command);
        assertEquals(-150.0F, command.getX());
        assertEquals(152.0F, command.getY());
    }
}
