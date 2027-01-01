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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Test the {@link TouchSlide} of the areas of an {@link InputState}: the press, the slides, the delay, the taps shorter
 * than a step, the fingers in turn, the borders, its switch and the rebinding (REQ-IN-022, ADR-0640).
 */
final class TouchSlideTest
{
    /** Finger of the tests: a touch without the left button. */
    private static final int FINGER = 1;
    /** Another finger. */
    private static final int OTHER = 2;
    /** Action of the press. */
    private static final Action HIT = Action.digital(0, "hit");
    /** Action of the slide up. */
    private static final Action JUMP = Action.digital(1, "jump");
    /** Action of the slide down, analog. */
    private static final Action BRAKE = Action.analog(2, "brake");
    /** Bindings of the tests. */
    private static final Bindings BINDINGS = new BindingsBuilder().bind(HIT, Key.X)
                                                                  .bind(JUMP, Key.SPACE)
                                                                  .bind(BRAKE, Key.DOWN)
                                                                  .build();

    /** State under test. */
    private final InputState state = new InputState(BINDINGS);
    /** Its areas. */
    private final TouchAreas areas = state.getTouchAreas();
    /** Slide on the right of a frame of 200 by 100, and 50 pixels beside it. */
    private final TouchSlide slide = areas.addSlide(HIT, 100.0, 0.0, 150.0, 100.0);

    /**
     * Turns the areas on, with an action up and one down.
     */
    @BeforeEach
    void beforeEach()
    {
        slide.setAction(SwipeDirection.UP, JUMP);
        slide.setAction(SwipeDirection.DOWN, BRAKE);
        slide.setDistance(10.0);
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
     * Test the press, held from the step of the landing until the finger is lifted.
     */
    @Test
    void testPress()
    {
        step(FINGER, 150.0, 50.0, true);

        assertTrue(state.wasPressed(HIT));
        assertTrue(state.isDown(HIT));
        assertTrue(slide.isHeld());
        assertTrue(slide.isHeld(SwipeDirection.NONE));
        assertFalse(areas.isFree(FINGER));

        step(FINGER, 20.0, 50.0, true);

        assertTrue(state.isDown(HIT), "The finger is kept out of the zone, no action to the left");

        step(FINGER, 20.0, 50.0, false);

        assertTrue(state.wasReleased(HIT));
        assertFalse(slide.isHeld());
        assertFalse(slide.isHeld(SwipeDirection.NONE));
    }

    /**
     * Test the slides: each one releases what was held, and the way back is as short.
     */
    @Test
    void testSlides()
    {
        step(FINGER, 150.0, 50.0, true);
        step(FINGER, 150.0, 41.0, true);

        assertFalse(state.isDown(JUMP));

        step(FINGER, 150.0, 40.0, true);

        assertTrue(state.wasPressed(JUMP));
        assertTrue(state.wasReleased(HIT));
        assertFalse(state.isDown(HIT));
        assertTrue(slide.isHeld(SwipeDirection.UP));

        step(FINGER, 150.0, 5.0, true);

        assertTrue(state.isDown(JUMP));

        step(FINGER, 150.0, 30.0, true);

        assertTrue(state.wasReleased(JUMP));
        assertEquals(1.0, state.getValue(BRAKE));
        assertTrue(slide.isHeld(SwipeDirection.DOWN));

        step(FINGER, 150.0, 30.0, false);

        assertEquals(0.0, state.getValue(BRAKE));
    }

    /**
     * Test a slow slide along a diagonal: the start follows the finger, and the direction is still taken.
     */
    @Test
    void testDiagonal()
    {
        step(FINGER, 150.0, 90.0, true);
        for (int i = 1; i <= 20; i++)
        {
            step(FINGER, 150.0 + i, 90.0 - 1.1 * i, true);
        }

        assertTrue(state.isDown(JUMP));
    }

    /**
     * Test a tap shorter than a step: the action is down in one step, by a finger and by the first one, whose button
     * tells its touch.
     */
    @Test
    void testShortTap()
    {
        state.setPointer(FINGER, 150.0, 50.0, true);
        state.setPointer(FINGER, 150.0, 50.0, false);
        state.advance();

        assertTrue(state.isDown(HIT));
        assertTrue(state.wasPressed(HIT));
        assertTrue(slide.isHeld());

        state.advance();

        assertFalse(state.isDown(HIT));
        assertTrue(state.wasReleased(HIT));

        state.setPointer(0, 150.0, 50.0, true);
        state.press(PointerButton.LEFT);
        state.release(PointerButton.LEFT);
        state.setPointer(0, 150.0, 50.0, false);
        state.advance();

        assertTrue(state.wasPressed(HIT));
    }

    /**
     * Test the delay: a slide does not press first, a tap presses when it ends, a finger that stays presses later.
     */
    @Test
    void testPressDelay()
    {
        slide.setPressDelay(3);
        step(FINGER, 150.0, 50.0, true);
        step(FINGER, 150.0, 30.0, true);

        assertFalse(state.isDown(HIT));
        assertFalse(state.wasReleased(HIT));
        assertTrue(state.isDown(JUMP));

        step(FINGER, 150.0, 30.0, false);
        step(FINGER, 150.0, 50.0, true);

        assertFalse(state.isDown(HIT));

        step(FINGER, 150.0, 50.0, false);

        assertTrue(state.isDown(HIT));

        state.advance();

        assertFalse(state.isDown(HIT));

        step(FINGER, 150.0, 50.0, true);
        state.advance();
        state.advance();

        assertFalse(state.isDown(HIT));

        state.advance();

        assertTrue(state.isDown(HIT));
    }

    /**
     * Test two thumbs in turn: the one that lands presses again, the other no longer counts.
     */
    @Test
    void testTurns()
    {
        step(FINGER, 150.0, 50.0, true);
        step(OTHER, 170.0, 50.0, true);

        assertTrue(state.wasPressed(HIT));
        assertTrue(state.wasReleased(HIT));
        assertTrue(state.isDown(HIT));

        step(FINGER, 150.0, 50.0, false);

        assertTrue(state.isDown(HIT));

        step(OTHER, 170.0, 50.0, false);

        assertFalse(state.isDown(HIT));
    }

    /**
     * Test a finger beside the frame, which counts once the borders do.
     */
    @Test
    void testBorders()
    {
        state.setPointer(FINGER, 220.0, 50.0, false, true);
        state.advance();

        assertFalse(areas.isBorders());
        assertFalse(state.isPointerTouching(FINGER));
        assertFalse(state.isDown(HIT));

        state.setPointer(FINGER, 220.0, 50.0, false, false);
        areas.setBorders(true);
        state.setPointer(FINGER, 220.0, 50.0, false, true);
        state.advance();

        assertTrue(areas.isBorders());
        assertFalse(state.isPointerInside(FINGER));
        assertTrue(state.isPointerTouching(FINGER));
        assertTrue(state.wasPointerLanded(FINGER));
        assertEquals(220.0, state.getLandingX(FINGER));
        assertEquals(50.0, state.getLandingY(FINGER));
        assertTrue(state.isDown(HIT));

        state.setPointer(FINGER, 220.0, 50.0, false, false);
        state.advance();

        assertFalse(state.isPointerTouching(FINGER));
        assertFalse(state.isDown(HIT));
    }

    /**
     * Test the switches: the action held is released, and the finger does not count until it lands again.
     */
    @Test
    void testSwitch()
    {
        step(FINGER, 150.0, 50.0, true);
        slide.setEnabled(false);
        state.advance();

        assertFalse(slide.isEnabled());
        assertTrue(state.wasReleased(HIT));

        slide.setEnabled(true);
        state.advance();

        assertFalse(state.isDown(HIT));
    }

    /**
     * Test an area over the zone, which takes the finger that lands on it.
     */
    @Test
    void testAreaOver()
    {
        areas.add(JUMP, 180.0, 0.0, 20.0, 20.0);
        step(FINGER, 190.0, 10.0, true);

        assertTrue(state.isDown(JUMP));
        assertFalse(slide.isHeld());
    }

    /**
     * Test the rebinding: what is held stays held while the bindings declare it, and is forgotten otherwise.
     */
    @Test
    void testRebind()
    {
        step(FINGER, 150.0, 50.0, true);
        state.setBindings(new BindingsBuilder().bind(HIT, Key.A).bind(JUMP, Key.B).bind(BRAKE, Key.C).build());
        state.advance();

        assertTrue(state.isDown(HIT));

        state.setBindings(new BindingsBuilder().bind(JUMP, Key.B).build());
        state.advance();

        assertFalse(slide.isHeld());

        state.setBindings(BINDINGS);
        state.advance();

        assertFalse(state.isDown(HIT));
    }

    /**
     * Test the actions, the place at rest and the refusals.
     */
    @Test
    void testSettings()
    {
        assertSame(slide, areas.getSlide(0));
        assertEquals(1, areas.getSlideCount());
        assertSame(HIT, slide.getAction(SwipeDirection.NONE));
        assertNull(slide.getAction(SwipeDirection.LEFT));
        assertEquals(50.0, slide.getRadius());
        assertEquals(175.0, slide.getCenterX());

        slide.setRest(160.0, 60.0);

        assertEquals(160.0, slide.getCenterX());
        assertEquals(60.0, slide.getCenterY());

        final Action unknown = Action.digital(9, "unknown");

        assertThrows(IllegalArgumentException.class, () -> areas.getSlide(1));
        assertThrows(IllegalArgumentException.class, () -> areas.getSlide(-1));
        assertThrows(IllegalArgumentException.class, () -> areas.addSlide(unknown, 0.0, 0.0, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> slide.setAction(SwipeDirection.UP, unknown));
        assertThrows(IllegalArgumentException.class, () -> slide.setDistance(0.0));
        assertThrows(IllegalArgumentException.class, () -> slide.setPressDelay(-1));

        slide.setAction(SwipeDirection.NONE, null);
        step(FINGER, 150.0, 50.0, true);

        assertFalse(state.isDown(HIT));
        assertTrue(slide.isHeld());
    }

    /**
     * Test the reach of an area: where a finger holds it, larger than what is drawn.
     */
    @Test
    void testReach()
    {
        final int pause = areas.add(JUMP, 80.0, 0.0, 10.0, 10.0);
        areas.setReach(pause, 70.0, 0.0, 30.0, 30.0);
        step(FINGER, 72.0, 25.0, true);

        assertTrue(areas.isHeld(pause));
        assertEquals(pause, areas.find(72.0, 25.0));
        assertEquals(80.0, areas.getX(pause));
        assertEquals(10.0, areas.getWidth(pause));

        areas.setBounds(pause, 80.0, 0.0, 10.0, 10.0);
        state.advance();

        assertFalse(areas.isHeld(pause));
    }
}
