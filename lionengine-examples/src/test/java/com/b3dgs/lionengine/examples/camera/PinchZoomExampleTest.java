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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.input.InputState;

/**
 * Runs {@link PinchZoomExample} with scripted touches, posted as a touch adapter posts them: a pinch out zooms in, a
 * pinch in zooms out, the zoom clamps to the range of the example, a finger on the button and a free finger do not
 * pinch, and a pinch allocates nothing (REQ-DOC-001, REQ-IN-011, ADR-0353).
 */
final class PinchZoomExampleTest
{
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Tolerance of the zooms. */
    private static final double EPSILON = 1E-9;
    /** Middle of the frame, in pixels. */
    private static final double CENTER_X = PinchZoomExample.FRAME_WIDTH / 2.0;
    /** Middle of the frame, in pixels. */
    private static final double CENTER_Y = PinchZoomExample.FRAME_HEIGHT / 2.0;

    /** The scene. */
    private PinchZoomExample example;

    /**
     * Creates the test.
     */
    PinchZoomExampleTest()
    {
        super();
    }

    /**
     * Creates the scene.
     */
    @BeforeEach
    void setUp()
    {
        example = new PinchZoomExample();
    }

    /**
     * Puts two fingers on the frame, or moves them, each at a horizontal distance from the middle.
     *
     * @param half Half of the distance between the fingers, in pixels.
     */
    private void fingers(double half)
    {
        final InputState input = example.getInput();
        input.setPointer(0, CENTER_X - half, CENTER_Y, true);
        input.setPointer(1, CENTER_X + half, CENTER_Y, true);
    }

    /**
     * Lifts a finger.
     *
     * @param pointer The pointer of the finger.
     */
    private void up(int pointer)
    {
        final InputState input = example.getInput();
        input.setPointer(pointer, input.getPointerX(pointer), input.getPointerY(pointer), false);
    }

    /**
     * Runs one update step.
     */
    private void step()
    {
        example.getInput().advance();
        example.update();
    }

    /**
     * Fingers moving apart zoom in by the ratio of their distances, coming together zoom out; the zoom is kept once
     * the fingers are lifted.
     */
    @Test
    void testPinchOutAndIn()
    {
        fingers(20.0);
        step();
        assertTrue(example.getPinch().isActive());
        assertEquals(1.0, example.getCamera().getZoom().getValue());

        fingers(30.0);
        step();
        assertEquals(1.5, example.getCamera().getZoom().getValue(), EPSILON);
        fingers(40.0);
        step();
        assertEquals(2.0, example.getCamera().getZoom().getValue(), EPSILON);

        fingers(25.0);
        step();
        assertEquals(1.25, example.getCamera().getZoom().getValue(), EPSILON);

        up(1);
        step();
        assertFalse(example.getPinch().isActive());
        assertEquals(1.25, example.getCamera().getZoom().getValue(), EPSILON);
    }

    /**
     * The zoom stays in the range of the example however far the fingers go.
     */
    @Test
    void testClamp()
    {
        fingers(10.0);
        step();
        fingers(150.0);
        step();
        assertEquals(PinchZoomExample.ZOOM_MAX, example.getCamera().getZoom().getValue(), EPSILON);

        fingers(100.0);
        step();
        assertEquals(PinchZoomExample.ZOOM_MAX * 100.0 / 150.0, example.getCamera().getZoom().getValue(), EPSILON);
        fingers(1.0);
        step();
        assertEquals(PinchZoomExample.ZOOM_MIN, example.getCamera().getZoom().getValue(), EPSILON);
    }

    /**
     * A finger on the button and a free finger do not pinch.
     */
    @Test
    void testButtonFinger()
    {
        final InputState input = example.getInput();
        input.setPointer(0, PinchZoomExample.BUTTON_X + 10.0, PinchZoomExample.BUTTON_Y + 10.0, true);
        input.setPointer(1, CENTER_X, CENTER_Y, true);
        step();
        input.setPointer(1, CENTER_X + 100.0, CENTER_Y, true);
        step();

        assertFalse(example.getPinch().isActive());
        assertEquals(1.0, example.getCamera().getZoom().getValue());
    }

    /**
     * Pinching step after step allocates nothing, measured in steady state by {@link AllocationMeasure}.
     */
    @Test
    void testNoAllocation()
    {
        final Runnable round = () ->
        {
            for (int i = 0; i < 8; i++)
            {
                fingers(20.0 + i * 4);
                step();
            }
            for (int i = 8; i > 0; i--)
            {
                fingers(20.0 + i * 4);
                step();
            }
            up(0);
            step();
        };

        final long allocated = AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }
}
