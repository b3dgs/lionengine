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

package com.b3dgs.lionengine.physics;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.RandomSource;

/**
 * Allocation measure of the steady use of the shapes of rigid bodies: moving boxes and polygons, computing their mass
 * properties and filling the manifolds of every pair allocate nothing (REQ-PHYS-003, REQ-RT-006, ADR-0030, ADR-0224).
 */
final class ContactManifoldAllocationTest
{
    /** Shapes of each kind. */
    private static final int PER_KIND = 6;
    /** Measured steps. */
    private static final int STEPS = 200;
    /** Allocation tolerance, in bytes, over every measured step. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Steps over 18 random shapes, every ordered pair filled, allocate nothing, measured in steady state by
     * {@link AllocationMeasure}.
     */
    @Test
    void testSteadyStateAllocatesNothing()
    {
        final RandomSource random = new RandomSource(5L);
        final ContactReference[] shapes = new ContactReference[PER_KIND * ContactReference.KINDS];
        final Circle[] circles = new Circle[PER_KIND];
        final OrientedBox[] boxes = new OrientedBox[PER_KIND];
        final ConvexPolygon[] polygons = new ConvexPolygon[PER_KIND];
        for (int i = 0; i < PER_KIND; i++)
        {
            circles[i] = new Circle(random.nextDouble(), random.nextDouble(), 0.5);
            boxes[i] = new OrientedBox(random.nextDouble(), random.nextDouble(), 0.5, 0.25, random.nextDouble());
            polygons[i] = new ConvexPolygon(ContactReference.polygon(random));
            shapes[i * ContactReference.KINDS] = ContactReference.of(circles[i]);
            shapes[i * ContactReference.KINDS + 1] = ContactReference.of(boxes[i]);
            shapes[i * ContactReference.KINDS + 2] = ContactReference.of(polygons[i]);
        }
        final Scene scene = new Scene(shapes, boxes, polygons);
        scene.step(0);
        final int[] points = new int[1];

        final long allocated = AllocationMeasure.steadyState(() -> points[0] = scene.steps(), ALLOCATION_TOLERANCE);

        final int total = points[0];
        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(total > 0, () -> "Points: " + total);
    }

    /**
     * The shapes stepped by the measure.
     */
    private static final class Scene
    {
        /** Every shape. */
        private final ContactReference[] shapes;
        /** The boxes, moved. */
        private final OrientedBox[] boxes;
        /** The polygons, moved. */
        private final ConvexPolygon[] polygons;
        /** The manifold. */
        private final ContactManifold manifold = new ContactManifold();
        /** The mass properties. */
        private final MassData mass = new MassData();

        /**
         * Creates the scene.
         *
         * @param shapes Every shape.
         * @param boxes The boxes.
         * @param polygons The polygons.
         */
        Scene(ContactReference[] shapes, OrientedBox[] boxes, ConvexPolygon[] polygons)
        {
            this.shapes = shapes;
            this.boxes = boxes;
            this.polygons = polygons;
        }

        /**
         * Runs the measured steps.
         *
         * @return The points found over the steps.
         */
        int steps()
        {
            int points = 0;
            for (int s = 0; s < STEPS; s++)
            {
                points += step(s);
            }
            return points;
        }

        /**
         * Runs one step: moves the boxes and polygons, computes their mass properties, fills every pair.
         *
         * @param step The step index.
         * @return The points found.
         */
        int step(int step)
        {
            final double angle = step * 0.5;
            for (int i = 0; i < boxes.length; i++)
            {
                boxes[i].setPose(boxes[i].getX(), boxes[i].getY(), angle + i);
                polygons[i].setPose(polygons[i].getX(), polygons[i].getY(), angle - i);
                mass.compute(boxes[i], 1.0);
                mass.compute(polygons[i], 1.0);
            }
            int points = 0;
            for (final ContactReference a : shapes)
            {
                for (final ContactReference b : shapes)
                {
                    a.collide(manifold, b);
                    points += manifold.getCount();
                }
            }
            return points;
        }
    }
}
