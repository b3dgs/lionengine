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
package com.b3dgs.lionengine.examples.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link ZoomedViewExample} on a tileset image built in memory, and checks the effective transforms of its
 * entries: the place and size each takes in the logical frame once the backend applies the zoom of its viewport
 * (REQ-DOC-001, REQ-SPRITE-018, REQ-IN-009, REQ-IN-010, ADR-0351).
 */
final class ZoomedViewExampleTest
{
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /** Commands of the frames. */
    private final CommandBuffer commands = new CommandBuffer(ZoomedViewExample.FRAME_WIDTH,
                                                             ZoomedViewExample.FRAME_HEIGHT,
                                                             64);
    /** Holder of an entry read. */
    private final RenderCommand command = new RenderCommand();
    /** The scene. */
    private ZoomedViewExample example;

    /**
     * Creates the test.
     */
    ZoomedViewExampleTest()
    {
        super();
    }

    /**
     * Creates the scene on a tileset image written in memory.
     *
     * @throws IOException If the image cannot be written.
     */
    @BeforeEach
    void create() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(ZoomedViewExample.TILES_IMAGE))
        {
            output.write(PngWriter.rgba(16, 16, new int[16 * 16]).write());
        }
        example = new ZoomedViewExample(new Resources(memory), new RecordingBackend());
    }

    /**
     * Releases the scene.
     */
    @AfterEach
    void close()
    {
        example.close();
    }

    /**
     * Gives the input of one step a notch or a key: a press and a release, then the step.
     *
     * @param code The input code.
     */
    private void step(int code)
    {
        final InputState input = example.getInput();
        input.press(code);
        input.release(code);
        input.advance();
        example.update();
    }

    /**
     * Returns the horizontal place of the last entry of the frame read in {@link #command}.
     *
     * @return The left edge of the entry in the logical frame, in pixels.
     */
    private double frameX()
    {
        return command.getViewportX() + command.getX() * (double) command.getViewportZoom();
    }

    /**
     * Returns the vertical place of the entry read in {@link #command}.
     *
     * @return The top edge of the entry in the logical frame, in pixels.
     */
    private double frameY()
    {
        return command.getViewportY() + command.getY() * (double) command.getViewportZoom();
    }

    /**
     * Returns the width of the entry read in {@link #command}.
     *
     * @return The width of the entry in the logical frame, in pixels.
     */
    private double frameWidth()
    {
        return command.getSourceWidth() * (double) command.getScaleX() * command.getViewportZoom();
    }

    /**
     * At zoom 1 the world is drawn at its own size: the 20 ground tiles of the view and the tile of the margin, the
     * hero where the camera puts it, and the heads-up display last, unzoomed.
     */
    @Test
    void testUnzoomed()
    {
        example.render(commands, 1.0);

        final CameraView view = new CameraView();
        view.sample(example.getCamera(), 1.0);
        final int entries = commands.size();
        assertEquals(21 + 2, entries);
        commands.read(entries - 2, command);
        assertEquals(1.0F, command.getViewportZoom());
        assertEquals(view.toScreenX(ZoomedViewExample.HERO_X - 0.5), frameX());
        assertEquals(view.toScreenY(ZoomedViewExample.HERO_Y + 0.5), frameY());
        assertEquals(16.0, frameWidth());
        commands.read(entries - 1, command);
        assertEquals(1.0F, command.getViewportZoom());
        assertEquals(ZoomedViewExample.HUD_X, frameX());
    }

    /**
     * A notch of the wheel turned up zooms in by 1.25: the map draws the 256 by 192 map pixels the zoom shows, the 16
     * ground tiles of columns 2 to 17 and the tiles of the margin, columns 1 and 18; the tiles and the hero are scaled
     * from the corner of the frame, 20 pixels per tile, the hero where the camera puts it and a pointer on its corner
     * converted back to the world; the heads-up display keeps its place and size.
     */
    @Test
    void testWheelZoomIn()
    {
        step(PointerButton.WHEEL_UP);
        example.render(commands, 1.0);

        assertEquals(ZoomedViewExample.ZOOM_STEP, example.getCamera().getZoom().getValue());
        final CameraView view = new CameraView();
        view.sample(example.getCamera(), 1.0);
        final int entries = commands.size();
        assertEquals(18 + 2, entries);
        commands.read(0, command);
        assertEquals(1.25F, command.getViewportZoom());
        assertEquals(-20.0, frameX());
        assertEquals(200.0, frameY());
        assertEquals(20.0, frameWidth());
        commands.read(1, command);
        assertEquals(0.0, frameX());

        commands.read(entries - 2, command);
        assertEquals(190.0, frameX());
        assertEquals(180.0, frameY());
        assertEquals(20.0, frameWidth());
        assertEquals(view.toScreenX(ZoomedViewExample.HERO_X - 0.5), frameX());
        assertEquals(view.toScreenY(ZoomedViewExample.HERO_Y + 0.5), frameY());
        assertEquals(ZoomedViewExample.HERO_X - 0.5, example.toWorldX(190.0));
        assertEquals(ZoomedViewExample.HERO_Y + 0.5, example.toWorldY(180.0));

        commands.read(entries - 1, command);
        assertEquals(1.0F, command.getViewportZoom());
        assertEquals(ZoomedViewExample.HUD_X, frameX());
        assertEquals(ZoomedViewExample.HUD_Y, frameY());
        assertEquals(ZoomedViewExample.HUD_WIDTH, frameWidth());
    }

    /**
     * The keys bound by the example zoom too: equals in, minus and the subtract key of the keypad out, a notch turned
     * down out, the add key of the keypad in.
     */
    @Test
    void testKeys()
    {
        step(Key.EQUAL);
        assertEquals(1.25, example.getCamera().getZoom().getValue());
        step(Key.NUMPAD_ADD);
        assertEquals(1.5625, example.getCamera().getZoom().getValue());
        step(Key.MINUS);
        assertEquals(1.25, example.getCamera().getZoom().getValue());
        step(PointerButton.WHEEL_DOWN);
        assertEquals(1.0, example.getCamera().getZoom().getValue());
        step(Key.NUMPAD_SUBTRACT);
        assertEquals(0.8, example.getCamera().getZoom().getValue());
        step(Key.SPACE);
        assertEquals(0.8, example.getCamera().getZoom().getValue());
    }

    /**
     * Frames at a steady zoom allocate nothing: the viewport is created again only when the zoom changes.
     */
    @Test
    void testSteadyZoomAllocatesNothing()
    {
        step(PointerButton.WHEEL_UP);
        example.render(commands, 1.0);
        final double[] checksum = new double[1];

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 100; i++)
            {
                example.render(commands, 1.0);
                commands.read(0, command);
                checksum[0] += command.getViewportZoom();
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(checksum[0] > 0.0);
    }
}
