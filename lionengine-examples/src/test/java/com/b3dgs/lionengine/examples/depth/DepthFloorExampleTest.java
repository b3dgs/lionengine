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
package com.b3dgs.lionengine.examples.depth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Canvas;
import java.util.Collections;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;

/**
 * Runs {@link DepthFloorExample} on the AWT renderer: the ground under the horizon only, the joints of its slabs where
 * the projection places the lines of the world, whatever the camera, and no allocation (REQ-FLOOR-004, REQ-DOC-001,
 * ADR-0506).
 */
final class DepthFloorExampleTest
{
    /** Width of the frame. */
    private static final int WIDTH = DepthFloorExample.WIDTH;
    /** Height of the frame. */
    private static final int HEIGHT = DepthFloorExample.HEIGHT;
    /** Color of a joint. */
    private static final int GAP = 0xFF4C4844;
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /** The renderer. */
    private final AwtRenderBackend backend = awt();
    /** The example. */
    private final DepthFloorExample example = new DepthFloorExample(DepthArt.createCache(backend.getTextureStore()));
    /** The commands. */
    private final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 32);

    /**
     * Creates the test.
     */
    DepthFloorExampleTest()
    {
        super();
    }

    /**
     * Creates the AWT renderer on a headless platform, as the desktop launchers wire it.
     *
     * @return The renderer.
     */
    private static AwtRenderBackend awt()
    {
        final DisplayRequest request = new DisplayRequest(ScreenMode.WINDOWED,
                                                          null,
                                                          null,
                                                          ScalingPolicy.FIT,
                                                          Collections.emptyList());
        final HeadlessPlatform platform = new HeadlessPlatform(WIDTH, HEIGHT, request, new Log().getSink());
        final Canvas canvas = new Canvas();
        platform.setCapability(AwtSurface.class, () -> canvas);
        final AwtRenderBackend renderer = new AwtRenderBackend(platform);
        platform.attach(renderer);
        return renderer;
    }

    /**
     * Releases the images.
     */
    @AfterEach
    void release()
    {
        example.close();
        example.close();
    }

    /**
     * The middle of the joint left of each slab, 1.5 texels right of each even meter, is on the pixel where the
     * projection places it, on every line before the first pillars.
     *
     * @param cameraX The position of the camera.
     * @param back The distance it is pulled back.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0.0, 0.0", "1.35, 0.0", "-2.6, 1.1", "0.4, 3.0", "57.0, 2.5"
    })
    void testGround(double cameraX, double back)
    {
        final int[] frame = new int[WIDTH * HEIGHT];
        example.render(commands, cameraX, back);
        backend.present(commands);
        backend.capture(FrameSource.LOGICAL, frame);

        final Projection projection = example.getProjection();
        final double joint = 1.5 * DepthFloorExample.SLAB_SIZE / DepthFloorExample.SLAB;
        int checked = 0;
        for (int line = HEIGHT - 40; line < HEIGHT; line++)
        {
            final double distance = DepthFloorExample.EYE * WIDTH / (line + 0.5 - DepthFloorExample.HORIZON);
            final double z = projection.getCameraZ() + distance;
            if (z < 0.0)
            {
                for (double x = Math.floor(cameraX / 2.0 - 2.0) * 2.0; x < cameraX + 4.0; x += 2.0)
                {
                    final int column = (int) Math.floor(projection.toScreenX(x + joint, z));
                    if (column >= 0 && column < WIDTH)
                    {
                        assertEquals(GAP, frame[line * WIDTH + column], "Line " + line + ", column " + column);
                        checked++;
                    }
                }
            }
        }
        assertTrue(checked > 20, "Pixels checked: " + checked);
    }

    /**
     * The ground starts at the horizon, whatever the camera: the line above it shows the mountains or nothing, and
     * every pixel of the last line is of the ground, opaque.
     */
    @Test
    void testHorizon()
    {
        example.render(commands, 0.0, 0.0);
        final RenderCommand command = new RenderCommand();
        int floors = 0;
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, command);
            if (command.getLayer() == DepthFloorExample.GROUND_LAYER)
            {
                assertEquals(-1, command.getLineTable().getSourceRow(DepthFloorExample.HORIZON - 1));
                assertTrue(command.getLineTable().getSourceRow(DepthFloorExample.HORIZON) >= 0);
                assertTrue(command.getLineTable().getSourceRow(HEIGHT - 1) >= 0);
                floors++;
            }
        }
        assertEquals(1, floors);
        assertEquals(WIDTH, example.getProjection().getFrameWidth());
        assertEquals(DepthFloorExample.GROUND_LAYER, example.getGround().getLayer());
    }

    /**
     * A camera that moves and pulls back allocates nothing.
     */
    @Test
    void testAllocatesNothing()
    {
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 300; i++)
            {
                commands.clear();
                example.render(commands, i * 0.001, i * 0.01);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(commands.size() > DepthFloorExample.PILLARS, "Entries: " + commands.size());
    }
}
