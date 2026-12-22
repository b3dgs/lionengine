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

import com.b3dgs.lionengine.Easing;
import java.lang.management.ManagementFactory;

import org.junit.jupiter.api.Test;

import com.sun.management.ThreadMXBean;

/**
 * Allocation measure of {@link Camera}, {@link CameraView} and {@link ViewTransform}: the capture, the translations,
 * the zoom, the scale, the pixel rectangle, the primitive reads of the view, the conversions, the follow with its
 * smoothing, the snap, the zoom animation, the shake, the bounds clamp, the dead zone and the follow offset allocate
 * nothing (REQ-CAM-001, REQ-CAM-002, REQ-CAM-003, REQ-CAM-004, REQ-CAM-005, REQ-CAM-006, REQ-CAM-007, REQ-CAM-010,
 * ADR-0091, ADR-0092, ADR-0093, ADR-0094, ADR-0095, ADR-0156).
 *
 * <p>
 * Each measure follows a warm-up in rounds of {@value #STEPS} steps, repeated until a round allocates nothing (at most
 * {@value #WARM_UP_ROUNDS} rounds): the JVM allocates a little once while it compiles the measured code, at a moment
 * that depends on the compilation and the test order, so a single warm-up step is not enough (testing.md, ADR-0030);
 * code that allocates in each step never has a round without allocation and fails the measure. The compilation can
 * still land in a measured round after a round without allocation (1,088 bytes seen once on the Windows runner), so
 * the measure keeps the smallest of up to {@value #MEASURES} rounds, stopping at the first under the tolerance; code
 * that allocates in each step allocates in every round and still fails.
 * </p>
 */
final class CameraAllocationTest
{
    /** Measured steps, also the steps of a warm-up round. */
    private static final int STEPS = 10_000;
    /** Largest number of warm-up rounds before the measure. */
    private static final int WARM_UP_ROUNDS = 20;
    /** Largest number of measured rounds, the smallest kept. */
    private static final int MEASURES = 3;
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
     * Measures the bytes allocated by {@value #STEPS} steps in steady state, after the warm-up rounds: the smallest of
     * up to {@value #MEASURES} measured rounds, stopping at the first under the tolerance.
     *
     * @param steps The steps, given the index of each step, counted from {@code 0} over the warm-up and the measure.
     * @return The bytes allocated by the measured steps.
     */
    private static long measureSteadyState(Steps steps)
    {
        final ThreadMXBean bean = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        final int[] index = new int[1];
        int round = 0;
        long warmUp;
        do
        {
            warmUp = measure(bean, steps, index);
            round++;
        }
        while (warmUp > 0L && round < WARM_UP_ROUNDS);
        long allocated = measure(bean, steps, index);
        for (int i = 1; i < MEASURES && allocated >= ALLOCATION_TOLERANCE; i++)
        {
            allocated = Math.min(allocated, measure(bean, steps, index));
        }
        return allocated;
    }

    /**
     * Runs {@value #STEPS} steps and measures the bytes allocated by the thread meanwhile.
     *
     * @param bean The thread bean.
     * @param steps The steps.
     * @param index The index of the next step, increased by each step.
     * @return The allocated bytes.
     */
    private static long measure(ThreadMXBean bean, Steps steps, int[] index)
    {
        final long before = bean.getCurrentThreadAllocatedBytes();
        for (int i = 0; i < STEPS; i++)
        {
            steps.run(index[0]);
            index[0]++;
        }
        return bean.getCurrentThreadAllocatedBytes() - before;
    }

    /**
     * Steps and frames of a scrolling, zooming camera allocate nothing in steady state.
     */
    @Test
    void testStepAndFrameAllocateNothing()
    {
        final Camera camera = new Camera(320, 240, 20.0);
        final ViewTransform transform = new ViewTransform(16.0, -12.0, 240.0);
        final long[] total = new long[1];
        final int[] count = new int[1];

        final long allocated = measureSteadyState(s ->
        {
            total[0] += step(camera, transform, s);
            count[0] = s + 1;
        });

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertNotEquals(0L, total[0]);
        assertEquals(count[0], camera.getX() * 64.0);
    }

    /**
     * Steps of a camera following a moving target with smoothing, a snap distance and a snap every 64 steps allocate
     * nothing in steady state; the lookup is called once per step and once per snap.
     */
    @Test
    void testFollowAllocatesNothing()
    {
        final FakeFollowLookup lookup = new FakeFollowLookup();
        final Camera camera = new Camera(320, 240, 20.0);
        camera.getFollow().setLookup(lookup);
        camera.getFollow().setTimeConstant(0.25);
        camera.getFollow().setSnapDistance(8.0);
        camera.getFollow().start(1L);

        final int[] count = new int[1];

        final long allocated = measureSteadyState(s ->
        {
            follow(camera, lookup, s);
            count[0] = s + 1;
        });

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(camera.getFollow().isActive());
        assertEquals(count[0] + count[0] / 64, lookup.getCalls());
    }

    /**
     * Steps and frames of a camera animating its zoom back and forth, towards an anchor and with each curve, with a new
     * request every 32 steps replacing the running one, allocate nothing in steady state.
     */
    @Test
    void testZoomAnimationAllocatesNothing()
    {
        final Camera camera = new Camera(320, 240, 20.0);
        final Easing[] curves = Easing.values();
        final long[] total = new long[1];

        final long allocated = measureSteadyState(s ->
        {
            if ((s & 31) == 0)
            {
                final double target = (s & 32) == 0 ? 3.0 : 0.5;
                camera.zoomTo(target, 0.5, curves[(s >> 5) & 3], 2.0, -1.0);
            }
            camera.capture();
            camera.update(1.0 / 60.0);
            total[0] += camera.getPixelX(0.5) + (long) camera.getPixelY(0.5);
        });

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertNotEquals(0L, total[0]);
        assertTrue(camera.getZoom() >= 0.5 && camera.getZoom() <= 3.0, () -> "Zoom: " + camera.getZoom());
    }

    /**
     * Steps and frames of a shaking camera, with a new shake every 32 steps replacing the running one, a reseed every
     * 64 steps, the picking transform and the pixel rectangle, allocate nothing in steady state, the transform values
     * aside.
     */
    @Test
    void testShakeAllocatesNothing()
    {
        final Camera camera = new Camera(320, 240, 20.0);
        final long[] total = new long[1];

        final long allocated = measureSteadyState(s ->
        {
            if ((s & 63) == 0)
            {
                camera.reseed(s);
            }
            if ((s & 31) == 0)
            {
                camera.shake(0.5 + (s & 32) / 64.0, 12.0, 0.75);
            }
            camera.capture();
            camera.update(1.0 / 60.0);
            total[0] += camera.getPixelX(0.5) + (long) camera.getPixelY(0.5) + (long) camera.getShakeAmplitude();
        });

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertNotEquals(0L, total[0]);
        assertTrue(camera.isShaking());
        assertEquals(0.0, camera.getX());
    }

    /**
     * Steps of a camera following a moving target with a dead zone, a follow offset and smoothing, inside bounds, while
     * zooming and shaking, with a snap every 64 steps, allocate nothing in steady state.
     */
    @Test
    void testBoundsDeadZoneAndOffsetAllocateNothing()
    {
        final FakeFollowLookup lookup = new FakeFollowLookup();
        final Camera camera = new Camera(320, 240, 20.0);
        camera.getFollow().setLookup(lookup);
        camera.getFollow().setTimeConstant(0.25);
        camera.getFollow().setDeadZone(0.5, 0.25);
        camera.getFollow().setOffset(2.0, 1.0);
        camera.setBounds(-30.0, -20.0, 30.0, 20.0);
        camera.getFollow().start(1L);
        final long[] total = new long[1];

        final long allocated = measureSteadyState(s ->
        {
            if ((s & 31) == 0)
            {
                camera.zoomTo((s & 32) == 0 ? 2.0 : 0.5, 0.25);
                camera.shake(0.5, 10.0, 0.25);
            }
            follow(camera, lookup, s);
            total[0] += camera.getPixelX(0.5) + (long) camera.getPixelY(0.5);
        });

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertNotEquals(0L, total[0]);
        assertTrue(camera.getX() >= -30.0 && camera.getX() <= 30.0, () -> "Center: " + camera.getX());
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
        final CameraView frame = camera.getView();
        final double view = frame.getScale(0.5) + frame.getOffsetX(0.5)
                            + frame.getOffsetY(0.5)
                            + frame.getPickingOffsetX(0.5)
                            + frame.getPickingOffsetY(0.5)
                            + frame.getLeft(0.5)
                            + frame.getBottom(0.5)
                            + frame.getWidth(0.5)
                            + frame.getHeight(0.5)
                            + frame.toScreenX(screenX, 0.5)
                            + frame.toScreenY(screenY, 0.5)
                            + frame.toWorldX(screenX, 0.5)
                            + frame.toWorldY(screenY, 0.5)
                            + frame.toPickingX(screenX, 0.5)
                            + frame.toPickingY(screenY, 0.5);
        return camera.getPixelX(0.5) + (long) camera.getPixelY(0.5)
               + (long) camera.getPixelsPerMeter()
               + (long) picked
               + (long) view;
    }

    /**
     * Steps of a measure.
     */
    @FunctionalInterface
    private interface Steps
    {
        /**
         * Runs one step.
         *
         * @param step The index of the step.
         */
        void run(int step);
    }
}
