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
package com.b3dgs.lionengine.showcase.demos.colonnade;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.showcase.demos.DemoControls;

/**
 * Tests what the keys and the pointer held ask of the walk (ADR-0637).
 */
final class SteeringTest
{
    /** Tolerance of the comparisons. */
    private static final double DELTA = 1.0e-9;

    /** The controls of the demos. */
    private final DemoControls controls = new DemoControls();
    /** The keys and the pointer. */
    private final InputState input = controls.getInput().getState();
    /** The steering. */
    private final Steering steering = new Steering(controls);

    /**
     * Creates the test.
     */
    SteeringTest()
    {
        super();
    }

    /**
     * Moves the pointer and runs a step.
     *
     * @param x The horizontal position, in pixels.
     * @param y The vertical position, in pixels.
     */
    private void point(double x, double y)
    {
        input.setPointer(0, x, y, true);
        controls.getInput().advance();
        steering.update();
    }

    /**
     * Checks what is asked.
     *
     * @param steer The move across the walk.
     * @param throttle The change of speed.
     */
    private void check(double steer, double throttle)
    {
        assertEquals(steer, steering.getSteer(), DELTA);
        assertEquals(throttle, steering.getThrottle(), DELTA);
    }

    /**
     * The pointer held asks nothing where it was put, then more as it goes away, up to the most; lifted, or only moved
     * over the frame, it asks nothing.
     */
    @Test
    void testPointer()
    {
        point(500.0, 300.0);
        check(0.0, 0.0);
        input.press(PointerButton.LEFT);
        point(200.0, 200.0);
        check(0.0, 0.0);
        point(200.0 + Steering.DEAD_ZONE, 200.0 - Steering.DEAD_ZONE);
        check(0.0, 0.0);
        final double half = (Steering.REACH + Steering.DEAD_ZONE) / 2.0;
        point(200.0 + half, 200.0 - half);
        check(0.5, 0.5);
        point(0.0, 360.0);
        check(-1.0, -1.0);
        input.release(PointerButton.LEFT);
        point(0.0, 360.0);
        check(0.0, 0.0);
    }

    /**
     * The keys and the pointer add up, within the most.
     */
    @Test
    void testBoth()
    {
        input.press(Key.RIGHT);
        input.press(PointerButton.LEFT);
        point(200.0, 200.0);
        check(1.0, 0.0);
        point(300.0, 200.0);
        check(1.0, 0.0);
        point(100.0, 100.0);
        check(0.0, 1.0);
    }
}
