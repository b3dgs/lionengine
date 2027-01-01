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
package com.b3dgs.lionengine.input.touch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerFilter;
import com.b3dgs.lionengine.input.SwipeDirection;
import com.b3dgs.lionengine.input.TouchAreas;
import com.b3dgs.lionengine.input.TouchSlide;
import com.b3dgs.lionengine.input.TouchStick;

/**
 * Test the ways to play by touch: {@link TouchDrag}, {@link TouchSwipes} and {@link Thumbs} (REQ-IN-022, ADR-0640).
 */
final class TouchPlayTest
{
    /** Tolerance of the values. */
    private static final double EPSILON = 1E-9;
    /** A finger. */
    private static final int FINGER = 1;
    /** Another finger. */
    private static final int OTHER = 2;
    /** Every finger plays. */
    private static final PointerFilter EVERY = pointer -> true;
    /** Width of the frame. */
    private static final double WIDTH = 320.0;
    /** Height of the frame. */
    private static final double HEIGHT = 180.0;
    /** Digital action. */
    private static final Action JUMP = Action.digital(0, "jump");
    /** Horizontal action. */
    private static final Action MOVE = Action.analog(1, "move");
    /** Bindings of the tests. */
    private static final Bindings BINDINGS = new BindingsBuilder().bind(JUMP, Key.SPACE).bind(MOVE, Key.RIGHT).build();

    /** The state of the fingers. */
    private final InputState state = new InputState(BINDINGS);

    /**
     * Moves a finger, and runs one step.
     *
     * @param pointer The pointer.
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param touching {@code true} while it touches.
     */
    private void step(int pointer, double x, double y, boolean touching)
    {
        final boolean inside = touching && x >= 0.0 && x < WIDTH && y >= 0.0 && y < HEIGHT;
        state.setPointer(pointer, x, y, inside, touching);
        state.advance();
    }

    /**
     * Checks the move of a drag.
     *
     * @param drag The drag.
     * @param x The horizontal move.
     * @param y The vertical move.
     */
    private void check(TouchDrag drag, double x, double y)
    {
        drag.update(state, EVERY);

        assertEquals(x, drag.getMoveX(), EPSILON);
        assertEquals(y, drag.getMoveY(), EPSILON);
    }

    /**
     * Test the drag: nothing at the landing, the way of the finger times the gain, the last way at the lift, and a
     * second finger that goes on without a jump.
     */
    @Test
    void testDrag()
    {
        final TouchDrag drag = new TouchDrag(2.0);
        check(drag, 0.0, 0.0);
        assertFalse(drag.isHeld());

        step(FINGER, 200.0, 100.0, true);
        check(drag, 0.0, 0.0);
        assertTrue(drag.isHeld());
        assertTrue(drag.wasStarted());

        step(FINGER, 203.0, 96.0, true);
        check(drag, 6.0, -8.0);
        assertFalse(drag.wasStarted());

        step(OTHER, 20.0, 20.0, true);
        check(drag, 0.0, 0.0);

        step(FINGER, 204.0, 96.0, false);
        check(drag, 2.0, 0.0);
        assertTrue(drag.isHeld());

        step(OTHER, 21.0, 20.0, true);
        check(drag, 2.0, 0.0);

        step(OTHER, 21.0, 20.0, false);
        check(drag, 0.0, 0.0);
        assertFalse(drag.isHeld());
    }

    /**
     * Test the drag of a finger the filter refuses, and the refusals.
     */
    @Test
    void testDragFilter()
    {
        final TouchDrag drag = new TouchDrag(1.0);
        step(FINGER, 200.0, 100.0, true);
        drag.update(state, pointer -> false);
        assertFalse(drag.isHeld());

        drag.update(state, EVERY);
        assertTrue(drag.isHeld());
        drag.reset();
        assertFalse(drag.isHeld());

        assertThrows(IllegalArgumentException.class, () -> drag.setGain(0.0));
        assertThrows(IllegalArgumentException.class, () -> drag.update(null, EVERY));
        assertThrows(IllegalArgumentException.class, () -> drag.update(state, null));
    }

    /**
     * Moves a finger and checks the turn of the step.
     *
     * @param swipes The swipes.
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param turn The turn expected.
     */
    private void check(TouchSwipes swipes, double x, double y, SwipeDirection turn)
    {
        step(FINGER, x, y, true);
        swipes.update(state, EVERY);

        assertEquals(turn, swipes.getTurn());
    }

    /**
     * Test the turns of a finger that is not lifted, told once each.
     */
    @Test
    void testSwipes()
    {
        final TouchSwipes swipes = new TouchSwipes();
        check(swipes, 100.0, 100.0, SwipeDirection.NONE);
        check(swipes, 111.0, 100.0, SwipeDirection.NONE);
        check(swipes, 112.0, 100.0, SwipeDirection.RIGHT);
        check(swipes, 130.0, 100.0, SwipeDirection.NONE);
        check(swipes, 131.0, 88.0, SwipeDirection.UP);
        assertEquals(SwipeDirection.UP, swipes.getDirection());
        check(swipes, 131.0, 100.0, SwipeDirection.DOWN);
        check(swipes, 119.0, 100.0, SwipeDirection.LEFT);

        step(OTHER, 50.0, 50.0, true);
        swipes.update(state, EVERY);
        step(OTHER, 30.0, 50.0, false);
        swipes.update(state, EVERY);
        assertEquals(SwipeDirection.LEFT, swipes.getTurn(), "The last finger leads, its last way counts");

        swipes.reset();
        assertEquals(SwipeDirection.NONE, swipes.getTurn());
        assertEquals(SwipeDirection.NONE, swipes.getDirection());
        assertThrows(IllegalArgumentException.class, () -> new TouchSwipes(0.0));
    }

    /**
     * Test the two thumbs, each on its half and beside the frame, then swapped.
     */
    @Test
    void testThumbs()
    {
        final Thumbs thumbs = new Thumbs(state, WIDTH, HEIGHT);
        final TouchStick stick = thumbs.addStick(MOVE, null, 20.0);
        final TouchSlide slide = thumbs.addSlide(JUMP, 24.0);
        final TouchAreas areas = state.getTouchAreas();
        areas.setEnabled(true);
        assertSame(stick, areas.getStick(0));
        assertEquals(25.0, stick.getCenterX(), EPSILON);
        assertEquals(WIDTH - 30.0, slide.getCenterX(), EPSILON);
        assertEquals(HEIGHT - 30.0, slide.getCenterY(), EPSILON);

        step(FINGER, -40.0, 100.0, true);
        step(OTHER, WIDTH + 40.0, HEIGHT, true);
        step(FINGER, -20.0, 100.0, true);
        assertEquals(1.0, state.getValue(MOVE), EPSILON);
        assertTrue(state.isDown(JUMP));

        step(FINGER, 0.0, 0.0, false);
        step(OTHER, 0.0, 0.0, false);
        thumbs.setLeftHanded(true);
        step(FINGER, 20.0, 100.0, true);
        assertTrue(state.isDown(JUMP));
        assertFalse(stick.isHeld());
    }

    /**
     * Test the band at the top, left to the game, and another size of the frame.
     */
    @Test
    void testThumbsLayout()
    {
        final Thumbs thumbs = new Thumbs(state, WIDTH, HEIGHT);
        thumbs.addSlide(JUMP, 24.0);
        state.getTouchAreas().setEnabled(true);
        thumbs.setTop(40.0);
        step(FINGER, 300.0, 39.0, true);
        assertFalse(state.isDown(JUMP));
        assertTrue(state.getTouchAreas().isFree(FINGER));

        step(FINGER, 300.0, 39.0, false);
        thumbs.resize(100.0, 100.0);
        step(FINGER, 60.0, 10.0, true);
        assertTrue(state.isDown(JUMP));

        assertThrows(IllegalArgumentException.class, () -> thumbs.setTop(100.0));
        assertThrows(IllegalStateException.class, () -> thumbs.addSlide(JUMP, 24.0));
        assertThrows(IllegalArgumentException.class, () -> new Thumbs(state, 0.0, 1.0));
    }
}
