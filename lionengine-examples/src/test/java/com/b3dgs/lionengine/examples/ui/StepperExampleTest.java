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

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link StepperExample} on a font image built in memory (REQ-DOC-001, REQ-UI-005, REQ-EDIT-004).
 */
final class StepperExampleTest
{
    /** Number of rectangles of a stepper: its two parts, the {@code -} with one bar and the {@code +} with two. */
    private static final int RECTANGLES = 5;
    /** Left edge of the {@code -} part: the middle of the widget. */
    private static final float MINUS_X = StepperExample.LEFT + StepperExample.WIDTH / 2;
    /** Left edge of the {@code +} part. */
    private static final float PLUS_X = StepperExample.LEFT + StepperExample.WIDTH - StepperExample.HEIGHT;
    /** Color of the track, the fill of a part. */
    private static final int TRACK = 0xFF808080;
    /** Color of the knob, the sign of a part. */
    private static final int KNOB = 0xFFFFFFFF;

    /**
     * The script steps the count to 3 with three presses of right, then to 6 with right held half a second; down goes
     * to the speed, whose left press at its minimum tells nothing, then right goes to 5, a finger taps its {@code +}
     * part to 10 and holds the {@code -} part of the count half a second, down to 3, each change told once with the
     * text the game wrote. The frame has the two parts of each stepper with their signs on the layer of the fills, and
     * the texts above; every image and texture is released.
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

        final List<String> events = StepperExample.run(cache, backend, commands);

        assertEquals(List.of("count 1",
                             "count 2",
                             "count 3",
                             "count 4",
                             "count 5",
                             "count 6",
                             "speed 5",
                             "speed 10",
                             "count 5",
                             "count 4",
                             "count 3",
                             "back"),
                     events);
        assertEquals(0, cache.size());

        final int texts = "COUNT".length() + "3".length() + "SPEED".length() + "10".length() + "RETURN".length();
        assertEquals(2 * RECTANGLES + texts, commands.size());
        assertPart(commands, 0, StepperExample.TOP, MINUS_X);
        assertPart(commands, 2, StepperExample.TOP, PLUS_X);
        assertPart(commands, RECTANGLES, StepperExample.TOP + StepperExample.HEIGHT + StepperExample.SPACING, MINUS_X);
        final RenderCommand command = new RenderCommand();
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, command);
            assertFalse(backend.isAlive(command.getTexture()));
        }
    }

    /**
     * Checks a part of a stepper: its filled rectangle in the track color then its sign in the knob color, on the
     * layer of the fills.
     *
     * @param commands The command buffer of the frame.
     * @param rank The presentation rank of the filled rectangle of the part.
     * @param top The top edge of the stepper.
     * @param left The left edge of the part.
     */
    private static void assertPart(CommandBuffer commands, int rank, int top, float left)
    {
        final float height = StepperExample.HEIGHT;
        final RenderCommand command = new RenderCommand();
        commands.read(rank, command);
        assertEquals(left, command.getX());
        assertEquals((float) top, command.getY());
        assertEquals(height, command.getScaleX());
        assertEquals(height, command.getScaleY());
        assertEquals(TRACK, command.getTint());
        assertEquals(StepperExample.LAYER, command.getLayer());
        commands.read(rank + 1, command);
        assertEquals(left + 3.0F, command.getX());
        assertEquals(top + 6.0F, command.getY());
        assertEquals(KNOB, command.getTint());
        assertEquals(StepperExample.LAYER, command.getLayer());
    }
}
