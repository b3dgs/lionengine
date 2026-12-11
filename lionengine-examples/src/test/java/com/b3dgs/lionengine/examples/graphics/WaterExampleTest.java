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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.examples.floor.FloorArt;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.LineProgram;
import com.b3dgs.lionengine.graphics.Water;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.StageKind;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordedStage;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link WaterExample} on the files packaged with the examples, through a recording backend: the surface of the
 * file moved by its tide at two times, the bands of the line program from it, the tint, the surface line and the
 * ripple after the layer of the file, the surface raised by the new definition, and the white image released
 * (REQ-DOC-001, REQ-EDIT-002, REQ-RASTER-003, REQ-RASTER-004, ADR-0357).
 */
final class WaterExampleTest
{
    /** Frame line of the surface at rest: the level line 400 under the camera line 120. */
    private static final int REST = 280;
    /** Lines of a band. */
    private static final int BAND = 6;
    /** Layer of the water. */
    private static final int LAYER = 1;

    /**
     * Returns the shift a line of the water takes by the ripple of the file: {@code 2} pixels, a wave of {@code 12}
     * lines, two lines per shift, {@code 16} lines per second.
     *
     * @param depth The line under the surface, {@code 0} at the surface.
     * @param time The time, in seconds.
     * @return The shift, in pixels.
     */
    private static int shift(int depth, double time)
    {
        final double phase = Math.floor(time * 16.0);
        return (int) Math.round(2.0 * Math.sin(2.0 * Math.PI * (depth - depth % 2 + phase) / 12.0));
    }

    /** The backend that records the textures and the frames. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The commands. */
    private final CommandBuffer commands = new CommandBuffer(WaterExample.WIDTH, WaterExample.HEIGHT, 16);
    /** The image cache. */
    private ImageCache cache;
    /** The example. */
    private WaterExample example;

    /**
     * Creates the test.
     */
    WaterExampleTest()
    {
        super();
    }

    /**
     * Creates the example over the files of the class path.
     */
    @BeforeEach
    void prepare()
    {
        final Resources resources = new Resources(new ClassPathProvider(WaterExample.class.getClassLoader(),
                                                                        FloorArt.ROOT));
        cache = new ImageCache(resources, backend);
        example = new WaterExample(resources, cache);
    }

    /**
     * Closes the example.
     */
    @AfterEach
    void release()
    {
        example.close();
    }

    /**
     * Renders and presents a frame, and returns its entries.
     *
     * @return The entries, in presentation order: the tint, then the surface line.
     */
    private List<RecordedCommand> present()
    {
        commands.clear();
        example.render(commands);
        backend.present(commands);
        return backend.getLastFrame();
    }

    /**
     * Checks the rows of the line program from a frame line of the surface: none above it, the four bands of six
     * lines from it, the last row under them.
     *
     * @param surface The frame line of the surface.
     */
    private void checkRows(int surface)
    {
        final LineProgram program = example.getProgram();
        for (int line = 0; line < WaterExample.HEIGHT; line++)
        {
            final int expected;
            if (line < surface)
            {
                expected = LineProgram.NO_ROW;
            }
            else
            {
                expected = Math.min(WaterExample.DEEP_ROW, WaterExample.FIRST_ROW + (line - surface) / BAND);
            }
            assertEquals(expected, program.getRow(line), "Line " + line);
        }
    }

    /**
     * Checks the shifts of the lines from a frame line of the surface at a time.
     *
     * @param surface The frame line of the surface.
     * @param time The time, in seconds.
     */
    private void checkShifts(int surface, double time)
    {
        final Water water = example.getWater();
        int shifted = 0;
        for (int line = 0; line < WaterExample.HEIGHT; line++)
        {
            final int expected = line < surface ? 0 : shift(line - surface, time);
            assertEquals(expected, water.getShift(line), "Line " + line);
            shifted += expected == 0 ? 0 : 1;
        }
        assertTrue(shifted > 20, "Lines shifted: " + shifted);
    }

    /**
     * At the start the surface is at rest: the tint covers the frame from it in the layer of the file, the surface
     * line marks it, the ripple runs after that layer, and the program takes the rows of the bands from it.
     */
    @Test
    void testFrame()
    {
        final List<RecordedCommand> frame = present();

        assertEquals(400, example.getWater().getSurface());
        assertEquals(REST, example.getWater().getWaterLine());
        assertEquals(2, frame.size());
        final RecordedCommand tint = frame.get(0);
        final RecordedCommand line = frame.get(1);
        assertEquals(LAYER, tint.getLayer());
        assertEquals((float) REST, tint.getY());
        assertEquals((float) WaterExample.WIDTH, tint.getScaleX() * tint.getSourceWidth());
        assertEquals((float) (WaterExample.HEIGHT - REST), tint.getScaleY() * tint.getSourceHeight());
        assertEquals(0xFF2C7FD0, tint.getTint());
        assertEquals(0.25F, tint.getAlpha());
        assertEquals(LAYER, line.getLayer());
        assertEquals(1.0F, line.getScaleY() * line.getSourceHeight());
        assertEquals(0xFFE8F6FF, line.getTint());
        assertEquals(0.8F, line.getAlpha());
        final List<RecordedStage> stages = backend.getStages(backend.getFrameCount() - 1);
        assertEquals(1, stages.size());
        assertEquals(StageKind.LINE_SCROLL, stages.get(0).kind());
        assertEquals(LAYER, stages.get(0).layer());
        checkRows(REST);
        checkShifts(REST, 0.0);
    }

    /**
     * A quarter of a tide later the surface is three lines lower and the ripple has travelled sixteen lines; half a
     * tide later it is back at rest; three quarters later three lines higher.
     */
    @Test
    void testTwoTimes()
    {
        example.update(1.0);
        present();

        assertEquals(403, example.getWater().getSurface());
        checkRows(REST + 3);
        checkShifts(REST + 3, 1.0);

        example.update(2.0);
        present();

        assertEquals(397, example.getWater().getSurface());
        checkRows(REST - 3);
        checkShifts(REST - 3, 3.0);
        assertEquals(3.0, example.getTime());
    }

    /**
     * The raised file moves the surface forty lines up at the next frame, with the same tide.
     */
    @Test
    void testRaise()
    {
        example.update(1.0);
        present();

        example.raise();

        assertEquals(403, example.getWater().getSurface());
        assertEquals(360, example.getWater().getDefinition().getLine());
        present();
        assertEquals(363, example.getWater().getSurface());
        assertEquals(REST + 3 - 40, example.getWater().getWaterLine());
        checkRows(REST + 3 - 40);
        checkShifts(REST + 3 - 40, 1.0);
    }

    /**
     * The close releases the white image and closes the water, once.
     */
    @Test
    void testClose()
    {
        final int texture = present().get(0).getTexture();
        assertTrue(backend.isAlive(texture));
        assertNotEquals(0, cache.size());

        example.close();
        example.close();

        assertTrue(example.getWater().isClosed());
        assertEquals(0, cache.size());
        assertFalse(backend.isAlive(texture));
    }
}
