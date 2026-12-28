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
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.awt.Canvas;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Arrays;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;

/**
 * Runs {@link TurnedViewExample} on the AWT renderer, headless, and checks the pixels: the car points to the top of its
 * turned view at any heading, the map leaves no gap in the corners, and the marker is on the beacon (REQ-DOC-001,
 * REQ-CAM-012, REQ-SPRITE-019, ADR-0557).
 */
final class TurnedViewExampleTest
{
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Width of the frame. */
    private static final int WIDTH = TurnedViewExample.FRAME_WIDTH;
    /** Height of the frame. */
    private static final int HEIGHT = TurnedViewExample.FRAME_HEIGHT;
    /** Color of the tiles. */
    private static final int TILE = 0xFF205080;
    /** Color of the car. */
    private static final int CAR = 0xE04040;
    /** Color of the marker. */
    private static final int MARKER = 0xF0F040;
    /** Mask of the color channels. */
    private static final int RGB = 0xFFFFFF;
    /** Duration of a step: 9 degrees of the circle. */
    private static final double STEP = 0.1;

    /** The renderer. */
    private AwtRenderBackend backend;
    /** Commands of the frames. */
    private final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1024);
    /** The scene. */
    private TurnedViewExample example;

    /**
     * Creates the test.
     */
    TurnedViewExampleTest()
    {
        super();
    }

    /**
     * Creates the scene on an image written in memory.
     *
     * @throws IOException If the image cannot be written.
     */
    @BeforeEach
    void create() throws IOException
    {
        final HeadlessPlatform platform = new HeadlessPlatform(WIDTH, HEIGHT);
        final Canvas canvas = new Canvas();
        platform.setCapability(AwtSurface.class, () -> canvas);
        backend = new AwtRenderBackend(platform);
        platform.attach(backend);
        final int[] pixels = new int[16 * 16];
        Arrays.fill(pixels, TILE);
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(TurnedViewExample.TILES_IMAGE))
        {
            output.write(PngWriter.rgba(16, 16, pixels).write());
        }
        example = new TurnedViewExample(new Resources(memory), backend.getTextureStore());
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
     * Renders a frame.
     *
     * @return The pixels.
     */
    private int[] render()
    {
        example.render(commands, 1.0);
        backend.present(commands);
        final int[] frame = new int[WIDTH * HEIGHT];
        backend.capture(FrameSource.LOGICAL, frame);
        return frame;
    }

    /**
     * At every heading of a turn, the car is an upright rectangle in the middle of the turned view, the marker is at its
     * left where the beacon is, and every other pixel of the view is a tile, the corners included.
     */
    @Test
    void testTurnedView()
    {
        for (int step = 0; step < 40; step++)
        {
            final int[] frame = render();
            for (int i = 0; i < frame.length; i++)
            {
                final int x = i % WIDTH;
                final int y = i / WIDTH;
                if (x < WIDTH / 2)
                {
                    final boolean car = Math.abs(x + 0.5 - 80.0) < 3.5 && Math.abs(y + 0.5 - 90.0) < 7.5;
                    final boolean edge = Math.abs(x + 0.5 - 80.0) < 5.0 && Math.abs(y + 0.5 - 90.0) < 9.0;
                    final boolean near = Math.abs(x + 0.5 - 34.0) < 4.0 && Math.abs(y + 0.5 - 92.0) < 4.0;
                    final int color = frame[i] & RGB;
                    if (car)
                    {
                        assertEquals(CAR, color, () -> "Car at " + x + "," + y);
                    }
                    else if (!edge && !near)
                    {
                        assertEquals(TILE & RGB, color, () -> "Map at " + x + "," + y);
                    }
                }
            }
            assertEquals(MARKER, frame[91 * WIDTH + 33] & RGB);
            example.update(STEP);
        }
        assertEquals(360.0, example.getTurning().getRotation().getValue(), 1.0E-6);
    }

    /**
     * A pointer over the turned view gives the world position under it: the middle is the car, the marker the beacon,
     * whatever the heading.
     */
    @Test
    void testPointer()
    {
        for (int step = 0; step < 13; step++)
        {
            example.update(STEP);
        }
        render();
        assertNotEquals(0.0, example.getHeading());

        final double[] car = example.toWorld(80.0, 90.0);
        assertEquals(example.getTurning().getX(), car[0], 1.0E-9);
        assertEquals(example.getTurning().getY(), car[1], 1.0E-9);
        final double[] beacon = example.toWorld(32.0, 90.0);
        assertEquals(TurnedViewExample.BEACON_X, beacon[0], 1.0E-9);
        assertEquals(TurnedViewExample.BEACON_Y, beacon[1], 1.0E-9);
    }

    /**
     * A steady state of steps and frames allocates nothing.
     */
    @Test
    void testAllocatesNothing()
    {
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            example.update(STEP);
            example.render(commands, 0.5);
        }, ALLOCATION_TOLERANCE);

        assertEquals(0L, allocated / (ALLOCATION_TOLERANCE + 1L), () -> "Allocated: " + allocated);
    }
}
