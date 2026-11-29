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
package com.b3dgs.lionengine.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.management.ManagementFactory;

import org.junit.jupiter.api.Test;

import com.sun.management.ThreadMXBean;

/**
 * Allocation measure of {@link Camera} and {@link ViewTransform}: the capture, the translations, the zoom, the scale,
 * the pixel rectangle, the conversions, the follow with its smoothing and the snap allocate nothing (REQ-CAM-001,
 * REQ-CAM-003, REQ-CAM-004, REQ-CAM-005, REQ-CAM-007, ADR-0091, ADR-0092).
 */
final class CameraAllocationTest
{
    /** Measured steps. */
    private static final int STEPS = 10_000;
    /** Allocation tolerance, in bytes, over every measured step. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Creates the test.
     */
    CameraAllocationTest()
    {
        super();
    }

    /**
     * Ten thousand steps and frames of a scrolling, zooming camera allocate nothing, after a warm-up step.
     */
    @Test
    void testStepAndFrameAllocateNothing()
    {
        final ThreadMXBean bean = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        final Camera camera = new Camera(320, 240, 20.0);
        final ViewTransform transform = new ViewTransform(16.0, -12.0, 240.0);
        long total = step(camera, transform, 0);

        final long before = bean.getCurrentThreadAllocatedBytes();
        for (int s = 1; s <= STEPS; s++)
        {
            total += step(camera, transform, s);
        }
        final long allocated = bean.getCurrentThreadAllocatedBytes() - before;

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertNotEquals(0L, total);
        assertEquals(STEPS + 1.0, camera.getX() * 64.0);
    }

    /**
     * Ten thousand steps of a camera following a moving target with smoothing, a snap distance and a snap every 64
     * steps allocate nothing, after a warm-up step.
     */
    @Test
    void testFollowAllocatesNothing()
    {
        final ThreadMXBean bean = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        final FakeFollowLookup lookup = new FakeFollowLookup();
        final Camera camera = new Camera(320, 240, 20.0);
        camera.setFollowLookup(lookup);
        camera.setTimeConstant(0.25);
        camera.setSnapDistance(8.0);
        camera.follow(1L);
        follow(camera, lookup, 0);

        final long before = bean.getCurrentThreadAllocatedBytes();
        for (int s = 1; s <= STEPS; s++)
        {
            follow(camera, lookup, s);
        }
        final long allocated = bean.getCurrentThreadAllocatedBytes() - before;

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(camera.isFollowing());
        assertEquals(STEPS + 1, lookup.getCalls() - STEPS / 64);
    }

    /**
     * Runs one update step of a following camera.
     *
     * @param camera The camera.
     * @param lookup The lookup, its target moved by the step.
     * @param step The step index.
     */
    private static void follow(Camera camera, FakeFollowLookup lookup, int step)
    {
        camera.capture();
        lookup.place(1L, step / 16.0, (step & 15) - 8.0);
        camera.update(1.0 / 60.0);
        if ((step & 63) == 63)
        {
            camera.snap();
        }
    }

    /**
     * Runs one update step and one frame.
     *
     * @param camera The camera.
     * @param transform The transform of the conversions.
     * @param step The step index.
     * @return A sum of the read values, so that nothing is optimized away.
     */
    private static long step(Camera camera, ViewTransform transform, int step)
    {
        camera.capture();
        camera.translate(1.0 / 64.0, 0.0);
        camera.setZoom(1.0 + (step & 3));
        final double screenX = transform.toScreenX(camera.getX());
        final double screenY = transform.toScreenY(camera.getY());
        final double picked = transform.toWorldX(screenX) + transform.toWorldY(screenY);
        return camera.getPixelX(0.5) + (long) camera.getPixelY(0.5) + (long) camera.getPixelsPerMeter() + (long) picked;
    }
}
