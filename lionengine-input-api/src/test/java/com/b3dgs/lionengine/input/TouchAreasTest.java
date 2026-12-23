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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Test the {@link TouchAreas} of an {@link InputState}: edges in the step of the touch, short taps, several fingers and
 * areas, analog sums, areas turned off, rebinding and refusals (REQ-IN-005, REQ-IN-014, ADR-0472).
 */
final class TouchAreasTest
{
    /** Steps of the allocation test. */
    private static final int STEPS = 10_000;
    /** Bytes tolerated for the allocation measurement itself: far below one allocation per step. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Side of an area, in pixels. */
    private static final double SIDE = 20.0;
    /** Place on the jump area. */
    private static final double ON_JUMP = 110.0;
    /** Digital action. */
    private static final Action JUMP = Action.digital(0, "jump");
    /** Analog action. */
    private static final Action MOVE = Action.analog(1, "move");
    /** Digital action the bindings do not declare. */
    private static final Action FIRE = Action.digital(2, "fire");
    /** Bindings of the tests. */
    private static final Bindings BINDINGS = new BindingsBuilder().bind(JUMP, Key.SPACE).bind(MOVE, Key.RIGHT).build();

    /** State under test. */
    private final InputState state = new InputState(BINDINGS);
    /** Its areas. */
    private final TouchAreas areas = state.getTouchAreas();
    /** Area walking left, from 0 to 20. */
    private int left;
    /** Area walking right, from 20 to 40. */
    private int right;
    /** Area jumping, from 100 to 120. */
    private int jump;

    /**
     * Adds the areas, all on the first 20 rows, and turns them on.
     */
    @BeforeEach
    void beforeEach()
    {
        left = areas.addNegative(MOVE, 0.0, 0.0, SIDE, SIDE);
        right = areas.add(MOVE, SIDE, 0.0, SIDE, SIDE);
        jump = areas.add(JUMP, 100.0, 0.0, SIDE, SIDE);
        areas.setEnabled(true);
    }

    /**
     * Puts a finger on the first rows.
     *
     * @param pointer The pointer.
     * @param x The horizontal position.
     */
    private void touch(int pointer, double x)
    {
        state.setPointer(pointer, x, 1.0, true);
    }

    /**
     * Lifts a finger.
     *
     * @param pointer The pointer.
     * @param x The horizontal position it leaves.
     */
    private void lift(int pointer, double x)
    {
        state.setPointer(pointer, x, 1.0, false);
    }

    /**
     * Runs one step.
     *
     * @return The state of the jump.
     */
    private String step()
    {
        state.advance();
        return InputStateTest.state(state, JUMP);
    }

    /**
     * A finger holds the action from the step of the touch, with the edges of a key, and is no code.
     */
    @Test
    void testHold()
    {
        touch(3, ON_JUMP);
        assertFalse(areas.isHeld(jump));
        assertEquals("DP", step());
        assertTrue(areas.isHeld(jump));
        assertEquals(InputState.NO_CODE, state.getPressedCode());
        touch(3, ON_JUMP + 1.0);
        assertEquals("D", step());

        lift(3, ON_JUMP);
        assertEquals("R", step());
        assertFalse(areas.isHeld(jump));
        assertEquals("-", step());
    }

    /**
     * A tap shorter than a step gives both edges.
     */
    @Test
    void testShortTap()
    {
        touch(0, ON_JUMP);
        lift(0, ON_JUMP);

        assertEquals("PR", step());
        assertFalse(areas.isHeld(jump));
    }

    /**
     * Two fingers and a key hold one action together, released by the last.
     */
    @Test
    void testTogether()
    {
        state.press(Key.SPACE);
        touch(0, ON_JUMP);
        touch(1, ON_JUMP);
        assertEquals("DP", step());
        state.release(Key.SPACE);
        lift(0, ON_JUMP);
        assertEquals("D", step());
        lift(1, ON_JUMP);
        assertEquals("R", step());
    }

    /**
     * The areas of an analog action add up, a finger slides from one to the next, and a key of larger magnitude wins.
     */
    @Test
    void testAnalog()
    {
        touch(0, 0.0);
        state.advance();
        assertEquals(-1.0, state.getValue(MOVE));
        touch(1, SIDE);
        state.advance();
        assertEquals(0.0, state.getValue(MOVE));
        assertTrue(areas.isHeld(left) && areas.isHeld(right));
        state.press(Key.RIGHT);
        state.advance();
        assertEquals(1.0, state.getValue(MOVE));

        state.release(Key.RIGHT);
        lift(1, SIDE);
        touch(0, SIDE);
        state.advance();
        assertEquals(1.0, state.getValue(MOVE));
        assertFalse(areas.isHeld(left));
    }

    /**
     * Areas off hold nothing, together or alone, and are released when turned off under a finger; turning them on under
     * a finger holds them.
     */
    @Test
    void testEnabled()
    {
        assertFalse(new InputState(BINDINGS).getTouchAreas().isEnabled());
        touch(0, ON_JUMP);
        step();

        areas.setEnabled(false);
        assertFalse(areas.isEnabled(jump));
        assertEquals("R", step());
        areas.setEnabled(true);
        assertEquals("DP", step());
        areas.setEnabled(jump, false);
        assertTrue(areas.isEnabled());
        assertFalse(areas.isEnabled(jump));
        assertEquals("R", step());
        areas.setEnabled(jump, true);
        assertEquals("DP", step());
    }

    /**
     * The area of a place is found with its left and top edges but not its right and bottom ones, unless it is off.
     */
    @Test
    void testFind()
    {
        assertEquals(left, areas.find(0.0, 0.0));
        assertEquals(right, areas.find(SIDE, SIDE - 1.0));
        assertEquals(TouchAreas.NONE, areas.find(SIDE, SIDE));
        assertEquals(TouchAreas.NONE, areas.find(ON_JUMP, -1.0));
        areas.setEnabled(right, false);
        assertEquals(TouchAreas.NONE, areas.find(SIDE, 0.0));
        areas.setEnabled(false);
        assertEquals(TouchAreas.NONE, areas.find(0.0, 0.0));
    }

    /**
     * An area moved is held at its new place; its rectangle is told, for the drawing.
     */
    @Test
    void testSetBounds()
    {
        touch(0, ON_JUMP);
        step();
        areas.setBounds(jump, 200.0, 2.0, 30.0, 40.0);
        assertEquals("R", step());

        assertEquals(3, areas.getCount());
        assertEquals(200.0, areas.getX(jump));
        assertEquals(2.0, areas.getY(jump));
        assertEquals(30.0, areas.getWidth(jump));
        assertEquals(40.0, areas.getHeight(jump));
    }

    /**
     * New bindings keep an area held while they declare its action; one they do not declare is released, and held again
     * once they do.
     */
    @Test
    void testRebind()
    {
        touch(0, ON_JUMP);
        step();
        state.setBindings(new BindingsBuilder(BINDINGS).bind(JUMP, Key.W).build());
        assertEquals("D", step());

        state.setBindings(new BindingsBuilder().declare(FIRE).build());
        state.advance();
        assertFalse(areas.isHeld(jump));
        state.setBindings(BINDINGS);
        assertEquals("DP", step());
        lift(0, ON_JUMP);
        assertEquals("R", step());
    }

    /**
     * A recorded frame plays the actions instead of the areas, which hold them again after it.
     */
    @Test
    void testReplay()
    {
        final ActionFrame frame = new ActionFrame(BINDINGS.getActions());
        state.capture(frame);
        touch(0, ON_JUMP);
        state.advance(frame);
        assertEquals("-", InputStateTest.state(state, JUMP));
        assertTrue(areas.isHeld(jump));

        assertEquals("D", step());
    }

    /**
     * More areas than the first tables hold.
     */
    @Test
    void testMany()
    {
        for (int i = 0; i < 20; i++)
        {
            areas.add(JUMP, SIDE * i, 100.0, SIDE, SIDE);
        }
        assertEquals(23, areas.getCount());
        assertSame(areas, state.getTouchAreas());
        state.setPointer(0, SIDE * 19.5, 110.0, true);

        assertEquals("DP", step());
        assertTrue(areas.isHeld(22));
    }

    /**
     * The actions the state cannot hold and unknown areas are refused.
     */
    @Test
    void testArguments()
    {
        assertThrows(IllegalArgumentException.class, () -> areas.add(null, 0.0, 0.0, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> areas.add(FIRE, 0.0, 0.0, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> areas.addNegative(JUMP, 0.0, 0.0, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> areas.isHeld(3));
        assertThrows(IllegalArgumentException.class, () -> areas.isHeld(TouchAreas.NONE));
        assertThrows(IllegalArgumentException.class, () -> areas.setEnabled(3, true));
        assertEquals(3, areas.getCount());
    }

    /**
     * An empty rectangle and one that is not finite are refused.
     *
     * @param x The left edge.
     * @param y The top edge.
     * @param width The width.
     * @param height The height.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "NaN, 0, 1, 1", "0, Infinity, 1, 1", "0, 0, 0, 1", "0, 0, 1, -1", "0, 0, 1, NaN", "0, 0, Infinity, 1"
    })
    void testInvalidBounds(double x, double y, double width, double height)
    {
        assertThrows(IllegalArgumentException.class, () -> areas.add(JUMP, x, y, width, height));
        assertThrows(IllegalArgumentException.class, () -> areas.setBounds(jump, x, y, width, height));
    }

    /**
     * Touching and lifting at each step allocates nothing.
     */
    @Test
    void testNoAllocation()
    {
        final int[] pressed = new int[1];
        final Runnable round = () ->
        {
            pressed[0] = 0;
            for (int i = 0; i < STEPS; i++)
            {
                touch(0, ON_JUMP);
                touch(1, 1.0);
                state.advance();
                pressed[0] += state.wasPressed(JUMP) && state.getValue(MOVE) < 0.0 ? 1 : 0;
                lift(0, ON_JUMP);
            }
        };

        final long allocated = AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertEquals(STEPS, pressed[0]);
    }
}
