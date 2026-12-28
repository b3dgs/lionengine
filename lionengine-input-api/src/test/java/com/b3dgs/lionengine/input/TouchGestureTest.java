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
package com.b3dgs.lionengine.input;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Test {@link TouchGesture} with scripted pointer sequences: the taps, the long press, the drag and its speed, the
 * swipe, the second finger, the mouse and the filter (REQ-IN-019, ADR-0551).
 */
final class TouchGestureTest
{
    /** Duration of a step, in seconds. */
    private static final double STEP = 0.1;
    /** Finger of the tests: a touch without the left button. */
    private static final int FINGER = 1;
    /** Second finger. */
    private static final int SECOND = 2;
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /** The input state. */
    private final InputState state = new InputState(new BindingsBuilder().build());
    /** The gesture under test. */
    private final TouchGesture gesture = new TouchGesture();

    /**
     * Puts a finger on the frame, or moves it.
     *
     * @param pointer The pointer.
     * @param x The horizontal position, in pixels.
     * @param y The vertical position, in pixels.
     */
    private void down(int pointer, double x, double y)
    {
        state.setPointer(pointer, x, y, true);
    }

    /**
     * Lifts a finger where it lies.
     *
     * @param pointer The pointer.
     * @param x The horizontal position, in pixels.
     * @param y The vertical position, in pixels.
     */
    private void up(int pointer, double x, double y)
    {
        state.setPointer(pointer, x, y, false);
    }

    /**
     * Runs one step.
     */
    private void step()
    {
        state.advance();
        gesture.update(state, STEP);
    }

    /**
     * Taps for two steps.
     *
     * @param x The horizontal position, in pixels.
     */
    private void tap(double x)
    {
        down(FINGER, x, 50.0);
        step();
        up(FINGER, x, 50.0);
        step();
    }

    /**
     * A finger lifted near its landing is a tap, at the step it is lifted only; the next ones are counted while they
     * follow each other at the same place.
     */
    @Test
    void testTaps()
    {
        down(FINGER, 40.0, 50.0);
        step();
        assertTrue(gesture.isActive());
        assertTrue(gesture.wasStarted());
        assertEquals(FINGER, gesture.getPointer());
        assertFalse(gesture.wasTapped());

        down(FINGER, 44.0, 52.0);
        step();
        assertFalse(gesture.wasStarted());
        assertFalse(gesture.isDragging());
        assertEquals(0.0, gesture.getMoveX());

        up(FINGER, 44.0, 52.0);
        step();
        assertTrue(gesture.wasEnded());
        assertTrue(gesture.wasTapped());
        assertEquals(1, gesture.getTapCount());
        assertEquals(40.0, gesture.getStartX());
        assertEquals(50.0, gesture.getStartY());
        assertEquals(TouchGesture.NONE, gesture.getPointer());

        tap(42.0);
        assertEquals(2, gesture.getTapCount());
        tap(120.0);
        assertEquals(1, gesture.getTapCount());

        step();
        assertFalse(gesture.wasTapped());
        assertEquals(0, gesture.getTapCount());
        step();
        step();
        step();
        tap(120.0);
        assertEquals(1, gesture.getTapCount());
    }

    /**
     * A finger that lands and is lifted between two steps taps; one lifted and landed again between two steps taps, and
     * starts again.
     */
    @Test
    void testTapShorterThanStep()
    {
        down(FINGER, 40.0, 50.0);
        up(FINGER, 40.0, 50.0);
        step();
        assertTrue(gesture.wasStarted());
        assertTrue(gesture.wasTapped());
        assertFalse(gesture.isActive());

        down(FINGER, 40.0, 50.0);
        step();
        up(FINGER, 40.0, 50.0);
        down(FINGER, 41.0, 50.0);
        step();
        assertEquals(2, gesture.getTapCount());
        assertTrue(gesture.isActive());
        up(FINGER, 41.0, 50.0);
        step();
        assertEquals(3, gesture.getTapCount());
    }

    /**
     * A finger kept down gives one long press, is then no tap, and may still drag.
     */
    @Test
    void testLongPress()
    {
        down(FINGER, 40.0, 50.0);
        int count = 0;
        for (int i = 0; i < 10; i++)
        {
            step();
            count += gesture.wasLongPressed() ? 1 : 0;
        }
        assertEquals(1, count);

        down(FINGER, 60.0, 50.0);
        step();
        assertTrue(gesture.isDragging());
        assertEquals(20.0, gesture.getMoveX());

        up(FINGER, 60.0, 50.0);
        step();
        assertTrue(gesture.wasEnded());
        assertFalse(gesture.wasTapped());
    }

    /**
     * Past the slop the finger drags: its moves add up to its way from the landing. Lifted at rest, it is no swipe.
     */
    @Test
    void testDrag()
    {
        down(FINGER, 40.0, 50.0);
        step();
        down(FINGER, 45.0, 50.0);
        step();
        assertFalse(gesture.isDragging());
        down(FINGER, 50.0, 48.0);
        step();
        assertTrue(gesture.isDragging());
        assertEquals(10.0, gesture.getMoveX());
        assertEquals(-2.0, gesture.getMoveY());
        down(FINGER, 53.0, 49.0);
        step();
        assertEquals(3.0, gesture.getMoveX());
        assertEquals(1.0, gesture.getMoveY());
        assertEquals(53.0, gesture.getX());
        assertEquals(49.0, gesture.getY());

        step();
        step();
        up(FINGER, 53.0, 49.0);
        step();
        assertTrue(gesture.isDragging());
        assertEquals(0.0, gesture.getMoveX());
        assertEquals(SwipeDirection.NONE, gesture.getSwipe());
        step();
        assertFalse(gesture.isDragging());
    }

    /**
     * A drag that ends fast is a swipe to the nearest side, a flick shorter than a step included.
     */
    @Test
    void testSwipe()
    {
        checkSwipe(SwipeDirection.RIGHT, 60.0, 20.0);
        checkSwipe(SwipeDirection.LEFT, -60.0, 20.0);
        checkSwipe(SwipeDirection.DOWN, 20.0, 60.0);
        checkSwipe(SwipeDirection.UP, 20.0, -60.0);

        down(FINGER, 100.0, 100.0);
        up(FINGER, 160.0, 100.0);
        step();
        assertEquals(SwipeDirection.RIGHT, gesture.getSwipe());
        assertFalse(gesture.wasTapped());
    }

    /**
     * Checks a swipe of two steps.
     *
     * @param expected The direction expected.
     * @param x The horizontal move of a step, in pixels.
     * @param y The vertical move of a step, in pixels.
     */
    private void checkSwipe(SwipeDirection expected, double x, double y)
    {
        down(FINGER, 200.0, 200.0);
        step();
        down(FINGER, 200.0 + x, 200.0 + y);
        step();
        assertEquals(SwipeDirection.NONE, gesture.getSwipe());
        up(FINGER, 200.0 + x, 200.0 + y);
        step();
        assertEquals(expected, gesture.getSwipe());
        assertEquals(Math.signum(x), Math.signum(gesture.getVelocityX()));
        assertEquals(Math.signum(y), Math.signum(gesture.getVelocityY()));
        step();
        assertEquals(SwipeDirection.NONE, gesture.getSwipe());
    }

    /**
     * A second finger cancels the gesture, and none starts before a finger lands alone.
     */
    @Test
    void testSecondFinger()
    {
        down(FINGER, 40.0, 50.0);
        step();
        down(SECOND, 90.0, 50.0);
        step();
        assertFalse(gesture.isActive());
        assertFalse(gesture.wasEnded());

        up(SECOND, 90.0, 50.0);
        step();
        down(FINGER, 80.0, 50.0);
        step();
        assertFalse(gesture.isActive());
        up(FINGER, 80.0, 50.0);
        step();
        assertFalse(gesture.wasTapped());
        tap(40.0);
        assertTrue(gesture.wasTapped());
    }

    /**
     * Pointer 0 is a finger with the left button only, so a mouse that hovers does nothing and one that clicks taps.
     */
    @Test
    void testMouse()
    {
        down(0, 40.0, 50.0);
        step();
        assertFalse(gesture.isActive());
        state.press(PointerButton.LEFT);
        step();
        assertTrue(gesture.wasStarted());
        state.release(PointerButton.LEFT);
        step();
        assertTrue(gesture.wasTapped());
    }

    /**
     * A finger the filter refuses at its landing takes no part, and cancels no gesture.
     */
    @Test
    void testFilter()
    {
        final PointerFilter only = pointer -> pointer == SECOND;
        down(FINGER, 40.0, 50.0);
        state.advance();
        gesture.update(state, only, STEP);
        assertFalse(gesture.isActive());
        down(SECOND, 90.0, 50.0);
        state.advance();
        gesture.update(state, only, STEP);
        assertEquals(SECOND, gesture.getPointer());

        gesture.reset();
        assertFalse(gesture.isActive());
    }

    /**
     * The arguments are checked.
     */
    @Test
    void testArguments()
    {
        assertThrows(IllegalArgumentException.class, () -> new TouchGesture(-1.0, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> new TouchGesture(1.0, -1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> new TouchGesture(1.0, 1.0, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> gesture.update(null, STEP));
        assertThrows(IllegalArgumentException.class, () -> gesture.update(state, null, STEP));
        assertThrows(IllegalArgumentException.class, () -> gesture.update(state, -1.0));
    }

    /**
     * A step allocates nothing.
     */
    @Test
    void testAllocation()
    {
        final int[] count = new int[1];
        final Runnable round = () ->
        {
            for (int i = 0; i < 8; i++)
            {
                down(FINGER, 100.0 + 10.0 * i, 50.0);
                step();
            }
            up(FINGER, 180.0, 50.0);
            step();
            count[0] += gesture.getSwipe() == SwipeDirection.NONE ? 0 : 1;
        };

        final long allocated = AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(count[0] >= 0);
    }
}
