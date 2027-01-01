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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Test the {@link TouchStick} of the areas of an {@link InputState}: its value in the step of the touch, the finger it
 * keeps, the floating center, the areas over it, its switch, the rebinding and the refusals (REQ-IN-020, ADR-0551).
 */
final class TouchStickTest
{
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Tolerance of the values. */
    private static final double EPSILON = 1E-9;
    /** Finger of the tests: a touch without the left button. */
    private static final int FINGER = 1;
    /** Digital action. */
    private static final Action JUMP = Action.digital(0, "jump");
    /** Horizontal action. */
    private static final Action MOVE_X = Action.analog(1, "x");
    /** Vertical action. */
    private static final Action MOVE_Y = Action.analog(2, "y");
    /** Bindings of the tests. */
    private static final Bindings BINDINGS = new BindingsBuilder().bind(JUMP, Key.SPACE)
                                                                  .bind(MOVE_X, Key.RIGHT)
                                                                  .bind(MOVE_Y, Key.DOWN)
                                                                  .build();

    /** State under test. */
    private final InputState state = new InputState(BINDINGS);
    /** Its areas. */
    private final TouchAreas areas = state.getTouchAreas();
    /** Stick of radius 50 around (50, 150). */
    private final TouchStick stick = areas.addStick(MOVE_X, MOVE_Y, 0.0, 100.0, 100.0, 100.0);

    /**
     * Turns the areas on, without dead zone.
     */
    @BeforeEach
    void beforeEach()
    {
        stick.setDeadZone(0.0);
        areas.setEnabled(true);
    }

    /**
     * Moves a finger, and runs one step.
     *
     * @param pointer The pointer.
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param inside {@code true} while it touches.
     */
    private void step(int pointer, double x, double y, boolean inside)
    {
        state.setPointer(pointer, x, y, inside);
        state.advance();
    }

    /**
     * Checks the values of the step.
     *
     * @param x The horizontal one.
     * @param y The vertical one.
     */
    private void check(double x, double y)
    {
        assertEquals(x, state.getValue(MOVE_X), EPSILON);
        assertEquals(y, state.getValue(MOVE_Y), EPSILON);
    }

    /**
     * The value follows the finger from the step it lands, at most one radius away, even out of the zone, until it is
     * lifted.
     */
    @Test
    void testFixed()
    {
        assertFalse(stick.isHeld());
        assertEquals(50.0, stick.getCenterX());
        assertEquals(150.0, stick.getCenterY());
        assertEquals(50.0, stick.getRadius());
        assertEquals(50.0, stick.getKnobX());

        step(FINGER, 75.0, 150.0, true);
        assertTrue(stick.isHeld());
        check(0.5, 0.0);
        assertEquals(75.0, stick.getKnobX());
        assertEquals(150.0, stick.getKnobY());

        step(FINGER, 350.0, -250.0, true);
        check(0.6, -0.8);
        assertEquals(80.0, stick.getKnobX(), EPSILON);
        assertEquals(110.0, stick.getKnobY(), EPSILON);

        step(FINGER, 350.0, -250.0, false);
        assertFalse(stick.isHeld());
        check(0.0, 0.0);
    }

    /**
     * The values grow from the edge of the dead zone.
     */
    @Test
    void testDeadZone()
    {
        stick.setDeadZone(0.2);
        step(FINGER, 60.0, 150.0, true);
        check(0.0, 0.0);
        step(FINGER, 80.0, 150.0, true);
        check(0.5, 0.0);
        step(FINGER, 100.0, 150.0, true);
        check(1.0, 0.0);
    }

    /**
     * A floating stick has its center where the finger lands.
     */
    @Test
    void testFloating()
    {
        stick.setFloating(true);
        stick.setRadius(20.0);
        assertTrue(stick.isFloating());
        step(FINGER, 10.0, 110.0, true);
        check(0.0, 0.0);
        assertEquals(10.0, stick.getCenterX());
        assertEquals(110.0, stick.getCenterY());
        step(FINGER, 10.0, 120.0, true);
        check(0.0, 0.5);
        assertEquals(120.0, stick.getKnobY());
    }

    /**
     * A finger that slides in the zone does not take the stick; one kept holds no area on its way, and one that lands
     * on an area over the zone holds the area.
     */
    @Test
    void testAreas()
    {
        final int jump = areas.add(JUMP, 0.0, 100.0, 20.0, 20.0);
        step(FINGER, 200.0, 150.0, true);
        assertTrue(areas.isFree(FINGER));
        step(FINGER, 75.0, 150.0, true);
        assertFalse(stick.isHeld());
        assertFalse(areas.isFree(FINGER));
        step(FINGER, 75.0, 150.0, false);

        step(FINGER, 75.0, 150.0, true);
        step(FINGER, 10.0, 110.0, true);
        assertTrue(stick.isHeld());
        assertFalse(areas.isHeld(jump));
        step(2, 10.0, 110.0, true);
        assertTrue(areas.isHeld(jump));
        assertFalse(areas.isFree(2));
        step(FINGER, 300.0, 10.0, true);
        assertFalse(areas.isFree(FINGER));

        step(FINGER, 10.0, 110.0, false);
        step(FINGER, 10.0, 110.0, true);
        assertFalse(stick.isHeld());
    }

    /**
     * Two sticks keep a finger each, and the values of two on one action add up.
     */
    @Test
    void testTwoSticks()
    {
        final TouchStick other = areas.addStick(MOVE_X, null, 0.0, 100.0, 200.0, 100.0);
        other.setDeadZone(0.0);
        state.setPointer(FINGER, 75.0, 150.0, true);
        step(2, 125.0, 190.0, true);
        assertTrue(stick.isHeld());
        assertTrue(other.isHeld());
        check(1.0, 0.0);
        assertEquals(150.0, other.getKnobY());
        step(FINGER, 75.0, 150.0, false);
        check(0.5, 0.0);

        assertEquals(2, areas.getStickCount());
        assertSame(other, areas.getStick(1));
        assertThrows(IllegalArgumentException.class, () -> areas.getStick(2));
        assertThrows(IllegalArgumentException.class, () -> areas.getStick(-1));
    }

    /**
     * Turned off, alone or with the areas, the stick leaves its finger, which does not take it again.
     */
    @Test
    void testEnabled()
    {
        step(FINGER, 75.0, 150.0, true);
        stick.setEnabled(false);
        assertFalse(stick.isEnabled());
        state.advance();
        assertFalse(stick.isHeld());
        check(0.0, 0.0);
        assertTrue(areas.isFree(FINGER));
        stick.setEnabled(true);
        state.advance();
        assertFalse(stick.isHeld());

        step(FINGER, 75.0, 150.0, false);
        step(FINGER, 75.0, 150.0, true);
        assertTrue(stick.isHeld());
        areas.setEnabled(false);
        state.advance();
        assertFalse(stick.isHeld());
        assertTrue(areas.isFree(FINGER));
    }

    /**
     * A key wins over the stick by its magnitude, and bindings without the actions leave the finger.
     */
    @Test
    void testBindings()
    {
        state.press(Key.RIGHT);
        step(FINGER, 25.0, 150.0, true);
        check(1.0, 0.0);
        state.setBindings(new BindingsBuilder().bind(JUMP, Key.SPACE).build());
        state.advance();
        assertFalse(stick.isHeld());
        state.setBindings(BINDINGS);
        state.advance();
        check(1.0, 0.0);
    }

    /**
     * The mouse holds the stick with its left button, not by hovering.
     */
    @Test
    void testMouse()
    {
        step(0, 75.0, 150.0, true);
        assertFalse(stick.isHeld());
        state.press(PointerButton.LEFT);
        state.advance();
        assertTrue(stick.isHeld());
        state.release(PointerButton.LEFT);
        state.advance();
        assertFalse(stick.isHeld());
    }

    /**
     * The zone moves, and wrong arguments are refused.
     */
    @Test
    void testArguments()
    {
        stick.setBounds(200.0, 0.0, 40.0, 60.0);
        assertEquals(220.0, stick.getCenterX());
        assertEquals(30.0, stick.getCenterY());
        assertEquals(50.0, stick.getRadius());

        assertThrows(IllegalArgumentException.class, () -> stick.setBounds(0.0, 0.0, 0.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> stick.setRadius(0.0));
        assertThrows(IllegalArgumentException.class, () -> stick.setDeadZone(1.0));
        assertThrows(IllegalArgumentException.class, () -> stick.setDeadZone(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> areas.addStick(null, null, 0.0, 0.0, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> areas.addStick(JUMP, MOVE_Y, 0.0, 0.0, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> areas.addStick(MOVE_X, JUMP, 0.0, 0.0, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> areas.addStick(MOVE_X, MOVE_Y, 0.0, 0.0, 1.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> areas.isFree(InputState.POINTERS));
    }

    /**
     * A step allocates nothing.
     */
    @Test
    void testAllocation()
    {
        final double[] sum = new double[1];
        final Runnable round = () ->
        {
            for (int i = 0; i < 8; i++)
            {
                step(FINGER, 60.0 + i, 150.0, true);
                sum[0] += state.getValue(MOVE_X);
            }
            step(FINGER, 60.0, 150.0, false);
        };

        final long allocated = AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(sum[0] > 0.0);
    }

    /**
     * Test a center that follows the finger: past the radius it is pulled, and the way back is one radius.
     */
    @Test
    void testFollowing()
    {
        stick.setFloating(true);
        stick.setFollowing(true);
        step(FINGER, 20.0, 150.0, true);
        step(FINGER, 90.0, 150.0, true);

        check(1.0, 0.0);
        assertEquals(40.0, stick.getCenterX(), EPSILON);
        assertEquals(1.0, stick.getPull(), EPSILON);

        step(FINGER, 15.0, 150.0, true);

        check(-0.5, 0.0);
    }

    /**
     * Test the vertical value positive up, and the distance of the finger, not bounded.
     */
    @Test
    void testUprightAndPull()
    {
        stick.setUpright(true);
        step(FINGER, 50.0, 150.0, true);
        step(FINGER, 50.0, 50.0, true);

        check(0.0, 1.0);
        assertEquals(2.0, stick.getPull(), EPSILON);

        step(FINGER, 50.0, 50.0, false);

        assertEquals(0.0, stick.getPull(), EPSILON);
    }
}
