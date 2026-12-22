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
package com.b3dgs.lionengine.traits;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.management.ManagementFactory;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.sun.management.ThreadMXBean;

/**
 * Tests of {@link Depth}: the state of a new instance, the setters, the capture, the reset, the refused values and
 * the bytes per instance (REQ-DEPTH-004, ADR-0034, ADR-0250, ADR-0254).
 */
final class DepthTest
{
    /** Bytes per {@link Depth}, as documented. */
    private static final double DEPTH_BYTES = 48.0;
    /** Instances created per measure. */
    private static final int INSTANCES = 10_000;

    /**
     * Creates the test.
     */
    DepthTest()
    {
        super();
    }

    /**
     * Checks every field of a depth.
     *
     * @param depth The depth.
     * @param z The expected depth.
     * @param previousZ The expected previous depth.
     * @param anchorX The expected horizontal anchor.
     * @param anchorY The expected vertical anchor.
     */
    static void assertState(Depth depth, double z, double previousZ, double anchorX, double anchorY)
    {
        assertEquals(z, depth.getZ());
        assertEquals(previousZ, depth.getPreviousZ());
        assertEquals(anchorX, depth.getAnchorX());
        assertEquals(anchorY, depth.getAnchorY());
    }

    /**
     * Measures the bytes per instance of the trait type.
     *
     * @return The bytes allocated per created instance.
     */
    private static double bytesPerInstance()
    {
        final ThreadMXBean bean = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        final Object[] instances = new Object[INSTANCES];
        final long before = bean.getCurrentThreadAllocatedBytes();
        for (int i = 0; i < INSTANCES; i++)
        {
            instances[i] = Depth.TYPE.create();
        }
        final long allocated = bean.getCurrentThreadAllocatedBytes() - before;
        assertNotNull(instances[INSTANCES - 1]);
        return allocated / (double) INSTANCES;
    }

    /**
     * A new instance is at the depth 0, its previous depth too, with the anchor at the center of the picture.
     */
    @Test
    void testNew()
    {
        assertState(new Depth(), 0.0, 0.0, 0.5, 0.5);
        assertState(Depth.TYPE.create(), 0.0, 0.0, Depth.DEFAULT_ANCHOR, Depth.DEFAULT_ANCHOR);
    }

    /**
     * Each setter changes its own field only: the depth leaves the previous depth, and the reverse; an anchor outside
     * the picture and a negative depth are kept as given.
     */
    @Test
    void testSetters()
    {
        final Depth depth = new Depth();
        depth.setZ(40.0);

        assertState(depth, 40.0, 0.0, 0.5, 0.5);

        depth.setPreviousZ(42.5);

        assertState(depth, 40.0, 42.5, 0.5, 0.5);

        depth.setAnchor(0.25, 1.0);

        assertState(depth, 40.0, 42.5, 0.25, 1.0);

        depth.setZ(-3.0);
        depth.setAnchor(-1.5, 2.0);

        assertState(depth, -3.0, 42.5, -1.5, 2.0);
    }

    /**
     * The capture copies the depth into the previous depth, exactly, and leaves the rest.
     */
    @Test
    void testCapture()
    {
        final Depth depth = new Depth();
        depth.setZ(0.1 + 0.2);
        depth.setAnchor(0.5, 1.0);
        depth.capture();

        assertState(depth, 0.1 + 0.2, 0.1 + 0.2, 0.5, 1.0);

        depth.setZ(7.0);

        assertState(depth, 7.0, 0.1 + 0.2, 0.5, 1.0);
    }

    /**
     * The reset gives back the state of a new instance.
     */
    @Test
    void testReset()
    {
        final Depth depth = Depth.TYPE.create();
        depth.setZ(12.0);
        depth.setPreviousZ(11.0);
        depth.setAnchor(0.0, 1.0);

        Depth.TYPE.reset(depth);

        assertState(depth, 0.0, 0.0, 0.5, 0.5);
    }

    /**
     * A value that is not finite is refused by each setter, on each of its arguments, and nothing is changed: not even
     * the valid argument of the anchor given with it.
     *
     * @param value The value.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY
    })
    void testNotFinite(double value)
    {
        final Depth depth = new Depth();
        depth.setZ(5.0);
        depth.setPreviousZ(6.0);
        depth.setAnchor(0.25, 0.75);

        assertThrows(IllegalArgumentException.class, () -> depth.setZ(value));
        assertThrows(IllegalArgumentException.class, () -> depth.setPreviousZ(value));
        assertThrows(IllegalArgumentException.class, () -> depth.setAnchor(value, 0.0));
        assertThrows(IllegalArgumentException.class, () -> depth.setAnchor(0.0, value));
        assertState(depth, 5.0, 6.0, 0.25, 0.75);
    }

    /**
     * The trait takes at most its documented bytes per instance.
     */
    @Test
    void testBytesPerInstance()
    {
        bytesPerInstance();
        final double bytes = bytesPerInstance();

        assertTrue(Math.round(bytes) <= DEPTH_BYTES, () -> "Depth: " + bytes);
    }

    /**
     * A placed object is at its depth at the start and at the end of the step; the depth of a frame is exact at its
     * ends; a depth that is not finite is refused.
     */
    @Test
    void testPlaceAndInterpolated()
    {
        final Depth depth = new Depth();
        depth.place(0.1);

        assertEquals(0.1, depth.getZ());
        assertEquals(0.1, depth.getPreviousZ());

        depth.setZ(1.0E16);

        assertEquals(0.1, depth.getZ(0.0));
        assertEquals(1.0E16, depth.getZ(1.0));

        depth.place(2.0);
        depth.setZ(4.0);

        assertEquals(2.5, depth.getZ(0.25));
        assertThrows(IllegalArgumentException.class, () -> depth.place(Double.NaN));
        assertEquals(4.0, depth.getZ());
    }
}
