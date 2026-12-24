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

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Allocation measure of {@link Projection}: setting its camera, by coordinates or from a {@link Camera}, its zoom as a
 * lens or as a distance, its settings and every read allocate nothing (REQ-DEPTH-001, REQ-DEPTH-006, REQ-RT-006,
 * ADR-0250, ADR-0251, ADR-0507).
 */
final class ProjectionAllocationTest
{
    /** Frames of a round. */
    private static final int FRAMES = 1000;
    /** Points projected per frame. */
    private static final int POINTS = 16;
    /** Allocation tolerance of a round, in bytes. */
    private static final long TOLERANCE = 1024L;

    /** Sum of the values read, so that no call is removed as dead code. */
    private double sink;

    /**
     * Creates the test.
     */
    ProjectionAllocationTest()
    {
        super();
    }

    /**
     * A frame, the camera set by coordinates and from a 2D camera in turn, its zoom as a lens and as a distance, with
     * every setting and every read, allocates nothing in steady state.
     */
    @Test
    void testNoAllocation()
    {
        final Projection projection = new Projection(320, 180, 20.0);
        final Camera camera = new Camera(320, 180, 20.0);
        camera.getShake().start(0.25, 10.0, 3600.0);
        final int[] frame = new int[1];

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < FRAMES; i++)
            {
                frame(projection, camera, frame[0]);
                frame[0]++;
            }
        }, TOLERANCE);

        assertTrue(allocated < TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(Double.isFinite(sink));
    }

    /**
     * Runs one frame.
     *
     * @param projection The projection.
     * @param camera The 2D camera.
     * @param frame The index of the frame.
     */
    private void frame(Projection projection, Camera camera, int frame)
    {
        final double cameraZ = frame % 500 * 0.125;
        if (frame % 2 == 0)
        {
            projection.setZoom(1.0);
            projection.setCamera(frame % 7 - 3.0, 1.5, cameraZ);
        }
        else
        {
            camera.capture();
            camera.translate(0.01, 0.0);
            camera.update(1.0 / 60.0);
            camera.getZoom().set(1.0 + frame % 3 * 0.25);
            projection.setCamera(camera, 0.5, cameraZ);
            sink += projection.getZoom();
            projection.setCameraDolly(camera, 0.5, cameraZ);
        }
        projection.setVanishingPoint(160.0 + frame % 3, 90.0);
        projection.setReferenceDepth(20.0 + frame % 5);
        projection.setRange(1.0 + frame % 2, 1000.0);
        for (int point = 0; point < POINTS; point++)
        {
            final double z = cameraZ + 2.5 + point * 9.0;
            if (projection.isVisible(z))
            {
                final double x = projection.toScreenX(point - 8.0, z);
                final double y = projection.toScreenY(0.0, z);
                sink += projection.getScale(z) + projection.getDistance(z) + x + y;
                sink += projection.toWorldX(x, z) + projection.toWorldY(y, z);
            }
        }
        sink += projection.getScaleAtDistance(400.0) + projection.getPixelsPerUnit() + projection.getViewWidth();
        sink += projection.getFrameWidth() + projection.getFrameHeight() + projection.getNear() + projection.getFar();
        sink += projection.getReferenceDepth() + projection.getVanishingX() + projection.getVanishingY();
        sink += projection.getZoom() + projection.getCameraX() + projection.getCameraY() + projection.getCameraZ();
        sink *= 0.5;
    }
}
