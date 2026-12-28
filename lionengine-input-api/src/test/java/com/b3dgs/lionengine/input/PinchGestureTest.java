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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Test {@link PinchGesture} with scripted pointer sequences: the start with two fingers, the scale and the midpoint,
 * the dead zone, the end, a third finger, the filter, the rotation and the move, the reset and the arguments
 * (REQ-IN-011, REQ-IN-019, ADR-0353, ADR-0551).
 */
final class PinchGestureTest
{
    /** Bindings of the tests. */
    private static final Bindings BINDINGS = new BindingsBuilder().bind(new Action(0, "fire", ActionKind.DIGITAL),
                                                                        PointerButton.LEFT)
                                                                  .build();
    /** Every pointer may pinch. */
    private static final PointerFilter ANY = pointer -> true;
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Tolerance of the scales. */
    private static final double EPSILON = 1E-12;

    /** The input state. */
    private InputState state;
    /** The gesture under test. */
    private PinchGesture pinch;

    /**
     * Creates the test.
     */
    PinchGestureTest()
    {
        super();
    }

    /**
     * Creates the state and the gesture.
     */
    @BeforeEach
    void setUp()
    {
        state = new InputState(BINDINGS);
        pinch = new PinchGesture();
    }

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
     * Lifts a finger, as a touch adapter does: its last position flagged outside.
     *
     * @param pointer The pointer.
     */
    private void up(int pointer)
    {
        state.setPointer(pointer, state.getPointerX(pointer), state.getPointerY(pointer), false);
    }

    /**
     * Advances the state and updates the gesture with every pointer allowed.
     */
    private void step()
    {
        state.advance();
        pinch.update(state);
    }

    /**
     * Advances the state and updates the gesture.
     *
     * @param eligible The filter.
     */
    private void step(PointerFilter eligible)
    {
        state.advance();
        pinch.update(state, eligible);
    }

    /**
     * No finger, or one: no pinch, scale 1.
     */
    @Test
    void testNoPinch()
    {
        step();
        assertFalse(pinch.isActive());
        assertEquals(1.0, pinch.getScale());
        assertEquals(PinchGesture.NONE, pinch.getFirst());
        assertEquals(PinchGesture.NONE, pinch.getSecond());

        down(0, 10.0, 10.0);
        step();
        down(0, 40.0, 10.0);
        step();
        assertFalse(pinch.isActive());
        assertFalse(pinch.wasStarted());
        assertEquals(1.0, pinch.getScale());
    }

    /**
     * Two fingers start a pinch at scale 1; moving apart gives the ratio of the distances, coming together its inverse,
     * the midpoint follows; the product of the scales is the last distance over the first one.
     */
    @Test
    void testScaleAndCenter()
    {
        down(0, 100.0, 50.0);
        down(1, 140.0, 50.0);
        step();
        assertTrue(pinch.isActive());
        assertTrue(pinch.wasStarted());
        assertEquals(1.0, pinch.getScale());
        assertEquals(0, pinch.getFirst());
        assertEquals(1, pinch.getSecond());
        assertEquals(120.0, pinch.getCenterX());
        assertEquals(50.0, pinch.getCenterY());

        down(0, 90.0, 50.0);
        down(1, 150.0, 50.0);
        step();
        assertFalse(pinch.wasStarted());
        assertEquals(1.5, pinch.getScale(), EPSILON);
        assertEquals(120.0, pinch.getCenterX());

        down(0, 105.0, 60.0);
        down(1, 135.0, 60.0);
        step();
        assertEquals(0.5, pinch.getScale(), EPSILON);
        assertEquals(60.0, pinch.getCenterY());

        step();
        assertTrue(pinch.isActive());
        assertEquals(1.0, pinch.getScale());
    }

    /**
     * A change of the distance under the dead zone gives 1, and slow moves add up until they pass it; a dead zone of 0
     * gives every change.
     */
    @Test
    void testDeadZone()
    {
        down(0, 0.0, 0.0);
        down(1, 100.0, 0.0);
        step();
        down(1, 101.0, 0.0);
        step();
        assertEquals(1.0, pinch.getScale());
        down(1, 102.0, 0.0);
        step();
        assertEquals(1.02, pinch.getScale(), EPSILON);
        assertEquals(PinchGesture.DEFAULT_DEAD_ZONE, pinch.getDeadZone());

        final PinchGesture exact = new PinchGesture(0.0);
        exact.update(state, ANY);
        down(1, 102.5, 0.0);
        state.advance();
        exact.update(state, ANY);
        assertEquals(102.5 / 102.0, exact.getScale(), EPSILON);
    }

    /**
     * Lifting a finger ends the pinch at that step, scale 1, and none starts in that step; the finger left and a new
     * one start another at the next step.
     */
    @Test
    void testEnd()
    {
        down(0, 0.0, 0.0);
        down(1, 50.0, 0.0);
        step();
        down(1, 80.0, 0.0);
        up(0);
        step();
        assertFalse(pinch.isActive());
        assertTrue(pinch.wasEnded());
        assertEquals(1.0, pinch.getScale());
        assertEquals(PinchGesture.NONE, pinch.getFirst());

        step();
        assertFalse(pinch.wasEnded());
        assertFalse(pinch.isActive());

        down(0, 10.0, 0.0);
        step();
        assertTrue(pinch.wasStarted());
        assertEquals(0, pinch.getFirst());
        assertEquals(1, pinch.getSecond());
    }

    /**
     * Three fingers start no pinch until one lifts; a third finger during a pinch is ignored.
     */
    @Test
    void testThirdFinger()
    {
        down(0, 0.0, 0.0);
        down(1, 50.0, 0.0);
        down(2, 100.0, 0.0);
        step();
        assertFalse(pinch.isActive());

        up(0);
        step();
        assertTrue(pinch.isActive());
        assertEquals(1, pinch.getFirst());
        assertEquals(2, pinch.getSecond());

        down(0, 300.0, 300.0);
        down(2, 150.0, 0.0);
        step();
        assertTrue(pinch.isActive());
        assertEquals(2.0, pinch.getScale(), EPSILON);
        assertEquals(1, pinch.getFirst());
    }

    /**
     * Pointers kept out by the filter take no part: a finger on a button and a free finger do not pinch, two free
     * fingers beside it do; the filter is not asked while a pinch runs.
     */
    @Test
    void testFilter()
    {
        final PointerFilter notZero = pointer -> pointer != 0;
        down(0, 10.0, 300.0);
        down(1, 200.0, 100.0);
        step(notZero);
        assertFalse(pinch.isActive());

        down(2, 260.0, 100.0);
        step(notZero);
        assertTrue(pinch.isActive());
        assertEquals(1, pinch.getFirst());
        assertEquals(2, pinch.getSecond());

        down(2, 320.0, 100.0);
        step(pointer -> false);
        assertTrue(pinch.isActive());
        assertEquals(2.0, pinch.getScale(), EPSILON);
    }

    /**
     * Two fingers on one place give no infinite scale: the distance is at least the minimal distance.
     */
    @Test
    void testMinimalDistance()
    {
        down(0, 50.0, 50.0);
        down(1, 50.0, 50.0);
        step();
        down(1, 54.0, 50.0);
        step();
        assertEquals(4.0 / PinchGesture.MIN_DISTANCE, pinch.getScale(), EPSILON);
    }

    /**
     * A reset forgets the pinch without an end; it starts again at the next update while two fingers stay down.
     */
    @Test
    void testReset()
    {
        down(0, 0.0, 0.0);
        down(1, 50.0, 0.0);
        step();
        down(1, 100.0, 0.0);
        step();

        pinch.reset();
        assertFalse(pinch.isActive());
        assertFalse(pinch.wasEnded());
        assertEquals(1.0, pinch.getScale());

        step();
        assertTrue(pinch.wasStarted());
    }

    /**
     * The same scripted pointers give the same scales.
     */
    @Test
    void testDeterministic()
    {
        final double[] scales = new double[2];
        for (int run = 0; run < scales.length; run++)
        {
            setUp();
            down(0, 0.0, 0.0);
            down(1, 33.3, 12.1);
            step();
            down(1, 71.7, 40.9);
            step();
            scales[run] = pinch.getScale();
        }
        assertEquals(0, Double.compare(scales[0], scales[1]));
    }

    /**
     * The arguments are checked.
     */
    @Test
    void testArguments()
    {
        assertThrows(IllegalArgumentException.class, () -> new PinchGesture(-1.0));
        assertThrows(IllegalArgumentException.class, () -> new PinchGesture(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> new PinchGesture(Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> pinch.update(null, ANY));
        assertThrows(IllegalArgumentException.class, () -> pinch.update(state, null));
    }

    /**
     * The turn of the fingers is given counter-clockwise, across the half turn too, once it passes the dead zone; the
     * midpoint gives its move.
     */
    @Test
    void testRotationAndMove()
    {
        down(0, 100.0, 50.0);
        down(1, 140.0, 50.0);
        step();
        assertEquals(0.0, pinch.getRotation());
        assertEquals(0.0, pinch.getMoveX());

        down(1, 140.0, 49.0);
        step();
        assertEquals(0.0, pinch.getRotation());
        assertEquals(-0.5, pinch.getMoveY());

        down(1, 100.0, 10.0);
        step();
        assertEquals(90.0, pinch.getRotation(), EPSILON);
        assertEquals(-20.0, pinch.getMoveX());
        assertEquals(-19.5, pinch.getMoveY());

        down(1, 60.0, 49.0);
        step();
        down(1, 60.0, 54.0);
        step();
        assertTrue(pinch.getRotation() > 0.0);
        assertTrue(pinch.getRotation() < 10.0);

        up(1);
        step();
        assertEquals(0.0, pinch.getRotation());
        assertEquals(0.0, pinch.getMoveX());
    }

    /**
     * A pinch followed step after step allocates nothing, measured in steady state by {@link AllocationMeasure}.
     */
    @Test
    void testNoAllocation()
    {
        final double[] sum = new double[1];
        final Runnable round = () ->
        {
            for (int i = 0; i < 8; i++)
            {
                down(0, 100.0 - i, 50.0);
                down(1, 140.0 + i * 3, 50.0);
                step();
                sum[0] += pinch.getScale();
            }
            up(1);
            step();
        };

        final long allocated = AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(sum[0] > 0.0);
    }
}
