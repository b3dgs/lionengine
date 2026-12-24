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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link DepthDollyExample}: the camera moves back when the fighters part and closer when they meet, the fighters
 * stay in the frame with their feet on the ground, the pillars shrink less than them and the mountains stay as they are
 * (REQ-DEPTH-006, REQ-DOC-001, ADR-0507).
 */
final class DepthDollyExampleTest
{
    /** The step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps of a walk, the camera settled at the end. */
    private static final int WALK = 400;
    /** Pixels per meter at a zoom of 1. */
    private static final double PIXELS = 32.0;
    /** Zoom of the fighters apart: 10 m over 11 m and the two margins. */
    private static final double APART_ZOOM = 10.0 / 13.0;
    /** Height of the image of a fighter, in pixels. */
    private static final double HEIGHT = 48.0;
    /** Tolerance of a value of a settled camera. */
    private static final double TOLERANCE = 1.0E-4;
    /** Tolerance of a position on screen, in pixels. */
    private static final double PIXEL = 1.0E-2;
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Steps of the allocation measure during which the fighters part, before they meet again. */
    private static final int HALF = 300;

    /** The example. */
    private final DepthDollyExample example = new DepthDollyExample(DepthArt.createCache(new RecordingBackend()));
    /** The commands. */
    private final CommandBuffer commands = new CommandBuffer(DepthFloorExample.WIDTH, DepthFloorExample.HEIGHT, 32);
    /** The command read. */
    private final RenderCommand command = new RenderCommand();

    /**
     * Creates the test.
     */
    DepthDollyExampleTest()
    {
        super();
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
     * Runs steps, then draws a frame.
     *
     * @param steps The steps.
     * @param away {@code true} if the fighters part.
     * @param alpha The presentation factor.
     */
    private void run(int steps, boolean away, double alpha)
    {
        for (int i = 0; i < steps; i++)
        {
            if (away)
            {
                example.part(STEP);
            }
            else
            {
                example.meet(STEP);
            }
        }
        commands.clear();
        example.render(commands, alpha);
    }

    /**
     * Reads a command of a render layer.
     *
     * @param layer The render layer.
     * @param index The rank of the command among those of the layer.
     */
    private void read(int layer, int index)
    {
        int left = index;
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, command);
            if (command.getLayer() == layer)
            {
                if (left == 0)
                {
                    return;
                }
                left--;
            }
        }
        throw new AssertionError("No command " + index + " in the layer " + layer);
    }

    /**
     * Checks the two fighters of the frame: at a scale, at a distance from the middle and on the ground.
     *
     * @param zoom The expected scale.
     * @param place The distance from the middle, in meters.
     */
    private void assertFighters(double zoom, double place)
    {
        for (int i = 0; i < 2; i++)
        {
            read(DepthDollyExample.FIGHTERS_LAYER, i);
            assertEquals(DepthDollyExample.FIGHTER_COLOR, command.getTint());
            assertEquals(zoom, command.getScaleY(), TOLERANCE);
            assertEquals(DepthFloorExample.WIDTH / 2 + (i * 2 - 1) * place * PIXELS * zoom, command.getX(), PIXEL);
            assertEquals(DepthFloorExample.HORIZON + DepthFloorExample.EYE * PIXELS * zoom,
                         command.getY() + HEIGHT / 2.0 * command.getScaleY(),
                         PIXEL);
        }
    }

    /**
     * Close, the camera is 10 m from the fighters; apart, 13 m, the fighters one margin from the sides; close again,
     * back where it was.
     */
    @Test
    void testDistance()
    {
        run(0, true, 1.0);
        assertEquals(-10.0, example.getProjection().getCameraZ());
        assertFighters(1.0, DepthDollyExample.NEAR);

        run(WALK, true, 1.0);
        assertEquals(DepthDollyExample.APART, example.getPlace());
        assertEquals(-13.0, example.getProjection().getCameraZ(), TOLERANCE);
        assertEquals(1.0, example.getProjection().getZoom());
        assertEquals(APART_ZOOM, example.getCamera().getZoom().getValue(), TOLERANCE);
        assertEquals(DepthFloorExample.EYE, example.getProjection().getCameraY(), TOLERANCE);
        assertFighters(APART_ZOOM, DepthDollyExample.APART);

        run(WALK, false, 1.0);
        assertEquals(DepthDollyExample.NEAR, example.getPlace());
        assertEquals(-10.0, example.getProjection().getCameraZ(), TOLERANCE);
        assertFighters(1.0, DepthDollyExample.NEAR);
    }

    /**
     * The farthest pillars, 8 m behind the fighters, go from 18 to 21 m away and shrink less than them; the mountains
     * keep their size and their place.
     */
    @Test
    void testBackground()
    {
        run(0, true, 1.0);
        read(DepthFloorExample.SCENE_LAYER, 0);
        final double pillar = command.getScaleX();
        read(DepthFloorExample.BACKGROUND_LAYER, 0);
        final double mountainsX = command.getX();
        final double mountainsY = command.getY();

        run(WALK, true, 1.0);
        read(DepthFloorExample.SCENE_LAYER, 0);
        assertEquals(2.0 * 10.0 / 18.0, pillar, TOLERANCE);
        assertEquals(2.0 * 10.0 / 21.0, command.getScaleX(), TOLERANCE);
        assertTrue(command.getScaleX() / pillar > APART_ZOOM);
        read(DepthFloorExample.BACKGROUND_LAYER, 0);
        assertEquals(1.0F, command.getScaleX());
        assertEquals(mountainsX, command.getX());
        assertEquals(mountainsY, command.getY());
    }

    /**
     * On the way, between two steps, the fighters are where the 2D camera sees them and stay in the frame.
     */
    @Test
    void testOnTheWay()
    {
        double last = 0.0;
        for (int i = 0; i < 90; i++)
        {
            run(1, true, 0.5);

            final Projection projection = example.getProjection();
            assertTrue(projection.getCameraZ() <= last);
            last = projection.getCameraZ();
            final double x = example.getPlace() - DepthDollyExample.SPEED * STEP / 2.0;
            assertFighters(-10.0 / projection.getCameraZ(), x);
            assertTrue(command.getX() < DepthFloorExample.WIDTH);
        }
        assertTrue(last < -11.0);
    }

    /**
     * The fighters walking and the camera moving back and forth allocate nothing.
     */
    @Test
    void testAllocatesNothing()
    {
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 600; i++)
            {
                if (i < HALF)
                {
                    example.part(STEP);
                }
                else
                {
                    example.meet(STEP);
                }
                commands.clear();
                example.render(commands, 0.5);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(commands.size() > DepthFloorExample.PILLARS, "Entries: " + commands.size());
    }
}
