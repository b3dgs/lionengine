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
package com.b3dgs.lionengine.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests of the {@link Stepper} in a {@link UiScreen}: the keys, the repeat of a held direction, the clamping to the
 * bounds it has, the {@code -} and {@code +} parts under a mouse and a finger, the repeat of a held press, the
 * listener, the layout and the refusals (REQ-UI-005, REQ-EDIT-004, ADR-0198 decisions 5, 6 and 7, ADR-0207,
 * ADR-0347).
 *
 * <p>
 * The page of {@link #setUp()} holds, in a column at {@code (0, 0)} 120 pixels wide with rows of 10 pixels, the
 * steppers {@code u} (no bound, step 1), {@code b} (from 0 to 10, step 2) and {@code l} (from 0, step 0.5). The control
 * of each takes the right half: its {@code -} part runs from {@code x = 60} to {@code 70}, its value text from
 * {@code 70} to {@code 110} and its {@code +} part from {@code 110} to {@code 120}.
 * </p>
 */
final class StepperTest
{
    /** Duration of a step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Width of the column. */
    private static final int WIDTH = 120;
    /** Height of a row. */
    private static final int ROW = 10;
    /** Horizontal position of the pointer over the {@code -} part. */
    private static final double MINUS_X = 65.0;
    /** Horizontal position of the pointer over the value text. */
    private static final double VALUE_X = 90.0;
    /** Horizontal position of the pointer over the {@code +} part. */
    private static final double PLUS_X = 115.0;
    /** Horizontal position of the pointer over the label. */
    private static final double LABEL_X = 10.0;
    /** Vertical position of the pointer over the stepper {@code u}. */
    private static final double ROW_U = 5.0;
    /** Vertical position of the pointer over the stepper {@code b}. */
    private static final double ROW_B = 15.0;
    /** Vertical position of the pointer over the stepper {@code l}. */
    private static final double ROW_L = 25.0;
    /** Vertical position of the pointer below the widgets. */
    private static final double BELOW = 50.0;
    /** Event of the stepper {@code u} changed. */
    private static final String CHANGED_U = "changed:u";
    /** Event of the stepper {@code b} changed. */
    private static final String CHANGED_B = "changed:b";
    /** Event of the stepper {@code l} changed. */
    private static final String CHANGED_L = "changed:l";
    /** Tolerance of the real values. */
    private static final double DELTA = 1.0E-9;

    /** The backend, cache and font. */
    private UiFixture fixture;
    /** The screen. */
    private UiScreen screen;
    /** The listener. */
    private Recorder listener;
    /** The input, reused. */
    private UiInput input;
    /** The page. */
    private Page page;
    /** The stepper without bound. */
    private Stepper unbounded;
    /** The stepper from 0 to 10 by 2. */
    private Stepper bounded;
    /** The stepper from 0 by 0.5. */
    private Stepper lower;

    /**
     * Creates the screen, its listener and the page of the three steppers, opened.
     */
    @BeforeEach
    void setUp()
    {
        fixture = new UiFixture();
        screen = fixture.createScreen();
        listener = new Recorder();
        screen.setListener(listener);
        input = new UiInput();
        page = new Page(screen);
        unbounded = new Stepper("u", "U", 1.0);
        bounded = new Stepper("b", "B", 0.0, 10.0, 2.0);
        lower = new Stepper("l", "L", 0.0, Stepper.NO_MAX, 0.5);
        page.add(unbounded);
        page.add(bounded);
        page.add(lower);
        page.column(0, 0, WIDTH, ROW, 0);
        screen.open(page);
    }

    /**
     * Closes the screen and releases the font: every image is released.
     */
    @AfterEach
    void tearDown()
    {
        screen.close();
        fixture.close();
        assertEquals(0, fixture.getCache().size());
    }

    /**
     * Updates the screen with the directions given held, and no other.
     *
     * @param seconds The duration of the step.
     * @param held The directions held.
     */
    private void step(double seconds, Direction... held)
    {
        for (final Direction direction : Direction.values())
        {
            input.setHeld(direction, List.of(held).contains(direction));
        }
        screen.update(input, seconds);
    }

    /**
     * Presses a direction for one step, then releases it for one step.
     *
     * @param direction The direction.
     */
    private void press(Direction direction)
    {
        step(STEP, direction);
        step(STEP);
    }

    /**
     * Holds a direction from its press for a time, then releases it.
     *
     * @param direction The direction.
     * @param steps The steps of {@link #STEP} after the step of the press.
     */
    private void hold(Direction direction, int steps)
    {
        for (int i = 0; i <= steps; i++)
        {
            step(STEP, direction);
        }
        step(STEP);
    }

    /**
     * Updates the screen with the pointer at a position and the primary button in a state.
     *
     * @param seconds The duration of the step.
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param hover {@code true} for a mouse, {@code false} for a finger.
     * @param buttons The primary button: {@code 'p'} pressed in this step, {@code 'h'} held, {@code 'r'} released in
     *            this step, {@code 'b'} pressed and released in this step, {@code '-'} up.
     */
    private void pointer(double seconds, double x, double y, boolean hover, char buttons)
    {
        input.setPointer(x, y, true, hover);
        input.setPrimary(buttons == 'p' || buttons == 'b', buttons == 'p' || buttons == 'h', buttons == 'r'
                                                                                              || buttons == 'b');
        screen.update(input, seconds);
        input.setPrimary(false, false, false);
    }

    /**
     * Updates the screen with the pointer at a position, a step of {@link #STEP}.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param hover {@code true} for a mouse, {@code false} for a finger.
     * @param buttons The primary button, as {@link #pointer(double, double, double, boolean, char)}.
     */
    private void pointer(double x, double y, boolean hover, char buttons)
    {
        pointer(STEP, x, y, hover, buttons);
    }

    /**
     * Presses and releases the pointer over a position, in two steps.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param hover {@code true} for a mouse, {@code false} for a finger.
     */
    private void click(double x, double y, boolean hover)
    {
        pointer(x, y, hover, 'p');
        pointer(x, y, hover, 'r');
    }

    /**
     * Moves the focus down to a stepper.
     *
     * @param downs The number of presses of {@link Direction#DOWN}.
     */
    private void focus(int downs)
    {
        for (int i = 0; i < downs; i++)
        {
            press(Direction.DOWN);
        }
        listener.take();
    }

    /**
     * The defaults: a value of {@code 0} clamped to the bounds, empty value text, focusable; the bounds and the step
     * given; the value text is never written by the stepper.
     */
    @Test
    void testDefaults()
    {
        assertEquals(0.0, unbounded.getValue(), DELTA);
        assertEquals(Stepper.NO_MIN, unbounded.getMin());
        assertEquals(Stepper.NO_MAX, unbounded.getMax());
        assertEquals(1.0, unbounded.getStep(), DELTA);
        assertEquals("", unbounded.getValueText().toString());
        assertEquals(0.0, bounded.getMin(), DELTA);
        assertEquals(10.0, bounded.getMax(), DELTA);
        assertEquals(2.0, bounded.getStep(), DELTA);
        assertEquals(0.5, lower.getStep(), DELTA);
        assertTrue(bounded.isFocusable());
        assertEquals(5.0, new Stepper("x", "X", 5.0, 9.0, 1.0).getValue(), DELTA);
        assertEquals(-3.0, new Stepper("y", "Y", -9.0, -3.0, 1.0).getValue(), DELTA);
        assertSame(unbounded, page.getFocus());

        unbounded.setValueText("TEXT");
        press(Direction.RIGHT);
        assertEquals("TEXT", unbounded.getValueText().toString());
    }

    /**
     * The game sets the value: clamped to the bounds, no listener told, the value text untouched; a value that is not
     * a number is refused and changes nothing.
     */
    @Test
    void testGameSetsValue()
    {
        bounded.setValueText("TEN");
        bounded.setValue(7.0);
        assertEquals(7.0, bounded.getValue(), DELTA);
        bounded.setValue(99.0);
        assertEquals(10.0, bounded.getValue(), DELTA);
        bounded.setValue(-4.0);
        assertEquals(0.0, bounded.getValue(), DELTA);
        lower.setValue(-1.0);
        assertEquals(0.0, lower.getValue(), DELTA);
        lower.setValue(1.0E9);
        assertEquals(1.0E9, lower.getValue(), DELTA);
        unbounded.setValue(-1.0E9);
        assertEquals(-1.0E9, unbounded.getValue(), DELTA);
        assertThrows(IllegalArgumentException.class, () -> bounded.setValue(Double.NaN));
        assertEquals(0.0, bounded.getValue(), DELTA);
        assertEquals("TEN", bounded.getValueText().toString());
        assertEquals(List.of(), listener.take());
    }

    /**
     * Right steps up and left steps down by the step, each change told once; the value stops at the bounds it has and
     * a move at a bound tells nothing.
     */
    @Test
    void testKeysStepAndClamp()
    {
        focus(1);

        press(Direction.LEFT);
        assertEquals(0.0, bounded.getValue(), DELTA);
        assertEquals(List.of(), listener.take());
        press(Direction.RIGHT);
        press(Direction.RIGHT);
        assertEquals(4.0, bounded.getValue(), DELTA);
        press(Direction.LEFT);
        assertEquals(2.0, bounded.getValue(), DELTA);
        assertEquals(List.of(CHANGED_B, CHANGED_B, CHANGED_B), listener.take());

        bounded.setValue(9.0);
        press(Direction.RIGHT);
        assertEquals(10.0, bounded.getValue(), DELTA);
        press(Direction.RIGHT);
        assertEquals(10.0, bounded.getValue(), DELTA);
        assertEquals(List.of(CHANGED_B), listener.take());
    }

    /**
     * A stepper without bound goes on both ways, a stepper with a minimum only goes up without limit and stops at the
     * minimum going down.
     */
    @Test
    void testUnboundedAndOneBound()
    {
        press(Direction.LEFT);
        press(Direction.LEFT);
        assertEquals(-2.0, unbounded.getValue(), DELTA);
        press(Direction.RIGHT);
        press(Direction.RIGHT);
        press(Direction.RIGHT);
        assertEquals(1.0, unbounded.getValue(), DELTA);
        assertEquals(List.of(CHANGED_U, CHANGED_U, CHANGED_U, CHANGED_U, CHANGED_U), listener.take());

        focus(2);
        press(Direction.LEFT);
        assertEquals(0.0, lower.getValue(), DELTA);
        assertEquals(List.of(), listener.take());
        press(Direction.RIGHT);
        press(Direction.RIGHT);
        press(Direction.RIGHT);
        assertEquals(1.5, lower.getValue(), DELTA);
        assertEquals(List.of(CHANGED_L, CHANGED_L, CHANGED_L), listener.take());

        lower.setValue(Double.MAX_VALUE);
        press(Direction.RIGHT);
        assertEquals(Double.MAX_VALUE, lower.getValue(), DELTA);
        assertEquals(List.of(), listener.take());

        final Stepper huge = new Stepper("huge", "HUGE", Double.MAX_VALUE);
        assertTrue(huge.shift(Direction.RIGHT, true));
        assertFalse(huge.shift(Direction.RIGHT, true));
        assertEquals(Double.MAX_VALUE, huge.getValue(), DELTA);
    }

    /**
     * A held direction repeats at the delay and at each interval of the screen and stops at a bound.
     */
    @Test
    void testKeysRepeat()
    {
        focus(1);

        hold(Direction.RIGHT, 30);
        assertEquals(6.0, bounded.getValue(), DELTA);
        assertEquals(List.of(CHANGED_B, CHANGED_B, CHANGED_B), listener.take());

        hold(Direction.RIGHT, 60);
        assertEquals(10.0, bounded.getValue(), DELTA);
        assertEquals(List.of(CHANGED_B, CHANGED_B), listener.take());

        hold(Direction.LEFT, 120);
        assertEquals(0.0, bounded.getValue(), DELTA);
        assertEquals(List.of(CHANGED_B, CHANGED_B, CHANGED_B, CHANGED_B, CHANGED_B), listener.take());
    }

    /**
     * {@code confirm} does nothing to a stepper, and a link of the focused stepper keeps its direction.
     */
    @Test
    void testConfirmAndLink()
    {
        input.setConfirmPressed(true);
        step(STEP);
        input.setConfirmPressed(false);
        assertEquals(0.0, unbounded.getValue(), DELTA);
        assertEquals(List.of(), listener.take());

        page.link(unbounded, Direction.RIGHT, lower);
        press(Direction.RIGHT);
        assertEquals(0.0, unbounded.getValue(), DELTA);
        assertSame(lower, page.getFocus());
    }

    /**
     * A disabled stepper is skipped by the focus and a hidden one is not pressed.
     */
    @Test
    void testDisabledAndHidden()
    {
        bounded.setEnabled(false);
        press(Direction.DOWN);
        assertSame(lower, page.getFocus());
        bounded.setEnabled(true);
        bounded.setVisible(false);
        pointer(PLUS_X, ROW_B, true, 'b');
        assertEquals(0.0, bounded.getValue(), DELTA);
        assertEquals(List.of("focused:l"), listener.take());
    }

    /**
     * The geometry of the parts: the left edge in and the right edge out, the label and the value text on no part, a
     * row lower than the width of its parts giving square parts.
     */
    @Test
    void testParts()
    {
        assertEquals(60, bounded.getControlX());
        assertEquals(10, bounded.getPartWidth());
        assertEquals(Stepper.NO_PART, bounded.getPartAt(LABEL_X, ROW_B));
        assertEquals(Stepper.NO_PART, bounded.getPartAt(59.9, ROW_B));
        assertEquals(Stepper.MINUS, bounded.getPartAt(60.0, ROW_B));
        assertEquals(Stepper.MINUS, bounded.getPartAt(69.9, ROW_B));
        assertEquals(Stepper.NO_PART, bounded.getPartAt(70.0, ROW_B));
        assertEquals(Stepper.NO_PART, bounded.getPartAt(109.9, ROW_B));
        assertEquals(Stepper.PLUS, bounded.getPartAt(110.0, ROW_B));
        assertEquals(Stepper.PLUS, bounded.getPartAt(119.9, ROW_B));
        assertEquals(Stepper.NO_PART, bounded.getPartAt(120.0, ROW_B));
        assertEquals(Stepper.NO_PART, bounded.getPartAt(PLUS_X, ROW_U));
        assertEquals(Stepper.NO_PART, bounded.getPartAt(PLUS_X, ROW_L));

        final Stepper small = new Stepper("small", "S", 1.0);
        small.setBounds(0, 0, 100, 4);
        assertEquals(4, small.getPartWidth());
        small.setBounds(0, 0, 5, 40);
        assertEquals(1, small.getPartWidth());
        assertEquals(Stepper.MINUS, small.getPartAt(2.5, 20.0));
        assertEquals(Stepper.NO_PART, small.getPartAt(3.5, 20.0));
        assertEquals(Stepper.PLUS, small.getPartAt(4.5, 20.0));
    }

    /**
     * A tap on a part, a press and its release in one step, steps once; a press and a release in two steps steps once
     * at the press and nothing at the release; a press on the label or the value text steps nothing.
     *
     * @param hover {@code true} for a mouse, {@code false} for a finger.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        true, false
    })
    void testPointerParts(boolean hover)
    {
        pointer(PLUS_X, ROW_B, hover, 'b');
        assertEquals(2.0, bounded.getValue(), DELTA);
        assertSame(bounded, page.getFocus());
        listener.take();

        click(PLUS_X, ROW_B, hover);
        assertEquals(4.0, bounded.getValue(), DELTA);
        click(MINUS_X, ROW_B, hover);
        click(MINUS_X, ROW_B, hover);
        click(MINUS_X, ROW_B, hover);
        assertEquals(0.0, bounded.getValue(), DELTA);
        click(LABEL_X, ROW_B, hover);
        click(VALUE_X, ROW_B, hover);
        assertEquals(0.0, bounded.getValue(), DELTA);
        assertEquals(0.0, unbounded.getValue(), DELTA);
        assertEquals(0.0, lower.getValue(), DELTA);
        assertEquals(List.of(CHANGED_B, CHANGED_B, CHANGED_B),
                     listener.take().stream().filter(call -> call.startsWith("changed")).toList());
    }

    /**
     * A held press on a part steps at once, then at the repeat delay and at each repeat interval of the screen, one
     * step per instant even when a step of time reaches several, and none at the release.
     *
     * @param hover {@code true} for a mouse, {@code false} for a finger.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        true, false
    })
    void testPointerRepeat(boolean hover)
    {
        screen.setRepeat(0.5, 0.1);

        pointer(0.25, PLUS_X, ROW_U, hover, 'p');
        assertEquals(1.0, unbounded.getValue(), DELTA);
        pointer(0.25, PLUS_X, ROW_U, hover, 'h');
        assertEquals(1.0, unbounded.getValue(), DELTA);
        pointer(0.25, PLUS_X, ROW_U, hover, 'h');
        assertEquals(2.0, unbounded.getValue(), DELTA);
        pointer(0.1, PLUS_X, ROW_U, hover, 'h');
        assertEquals(3.0, unbounded.getValue(), DELTA);
        pointer(0.3, PLUS_X, ROW_U, hover, 'h');
        assertEquals(6.0, unbounded.getValue(), DELTA);
        pointer(0.05, PLUS_X, ROW_U, hover, 'h');
        assertEquals(6.0, unbounded.getValue(), DELTA);
        pointer(0.05, PLUS_X, ROW_U, hover, 'r');
        assertEquals(6.0, unbounded.getValue(), DELTA);
        pointer(1.0, PLUS_X, ROW_U, hover, '-');
        assertEquals(6.0, unbounded.getValue(), DELTA);
        assertEquals(6, listener.take().stream().filter(call -> call.equals(CHANGED_U)).count());
    }

    /**
     * The repeat of a held press on the {@code -} part steps down and stops at a bound, telling nothing there.
     */
    @Test
    void testPointerRepeatDownClamps()
    {
        bounded.setValue(4.0);
        pointer(MINUS_X, ROW_B, true, 'p');
        for (int i = 0; i < 60; i++)
        {
            pointer(MINUS_X, ROW_B, true, 'h');
        }
        pointer(MINUS_X, ROW_B, true, 'r');

        assertEquals(0.0, bounded.getValue(), DELTA);
        assertEquals(List.of(CHANGED_B, CHANGED_B),
                     listener.take().stream().filter(call -> call.startsWith("changed")).toList());
    }

    /**
     * While the pointer is off the part pressed, even on the other part, nothing steps: the repeat goes on when it
     * comes back, at the next instant.
     */
    @Test
    void testPointerOffPart()
    {
        screen.setRepeat(0.5, 0.1);

        pointer(0.1, PLUS_X, ROW_U, true, 'p');
        assertEquals(1.0, unbounded.getValue(), DELTA);
        pointer(0.5, MINUS_X, ROW_U, true, 'h');
        pointer(0.1, VALUE_X, ROW_U, true, 'h');
        pointer(0.1, PLUS_X, ROW_B, true, 'h');
        assertEquals(1.0, unbounded.getValue(), DELTA);
        pointer(0.05, PLUS_X, ROW_U, true, 'h');
        assertEquals(1.0, unbounded.getValue(), DELTA);
        pointer(0.05, PLUS_X, ROW_U, true, 'h');
        assertEquals(2.0, unbounded.getValue(), DELTA);
        pointer(0.1, PLUS_X, ROW_U, true, 'r');
        assertEquals(2.0, unbounded.getValue(), DELTA);
        assertEquals(0.0, bounded.getValue(), DELTA);
    }

    /**
     * A press on another part of the same stepper after a release steps the other way; a press off the parts does
     * not repeat.
     */
    @Test
    void testPressChangesPart()
    {
        click(PLUS_X, ROW_U, false);
        click(PLUS_X, ROW_U, false);
        click(MINUS_X, ROW_U, false);
        assertEquals(1.0, unbounded.getValue(), DELTA);
        assertEquals(Stepper.MINUS, unbounded.getPressedPart());

        pointer(VALUE_X, ROW_U, false, 'p');
        assertEquals(Stepper.NO_PART, unbounded.getPressedPart());
        for (int i = 0; i < 60; i++)
        {
            pointer(VALUE_X, ROW_U, false, 'h');
        }
        pointer(VALUE_X, ROW_U, false, 'r');
        assertEquals(1.0, unbounded.getValue(), DELTA);
    }

    /**
     * A change of the repeat times while a press is held cannot make a move go back: the repeats already made are kept.
     */
    @Test
    void testRepeatTimesChangedWhileHeld()
    {
        screen.setRepeat(0.1, 0.1);
        pointer(0.0, PLUS_X, ROW_U, true, 'p');
        pointer(0.5, PLUS_X, ROW_U, true, 'h');
        assertEquals(6.0, unbounded.getValue(), DELTA);

        screen.setRepeat(5.0, 5.0);
        pointer(0.5, PLUS_X, ROW_U, true, 'h');
        assertEquals(6.0, unbounded.getValue(), DELTA);
        pointer(0.5, PLUS_X, ROW_U, true, 'r');
        assertEquals(6.0, unbounded.getValue(), DELTA);
    }

    /**
     * Only the stepper pressed steps: a press dragged over another stepper or below the widgets, held long enough to
     * repeat, steps nothing else; a pointer outside the frame steps nothing.
     */
    @Test
    void testOnlyCapturedSteps()
    {
        pointer(PLUS_X, ROW_B, false, 'p');
        pointer(0.5, PLUS_X, ROW_L, false, 'h');
        pointer(0.5, PLUS_X, BELOW, false, 'h');
        assertEquals(2.0, bounded.getValue(), DELTA);
        assertEquals(0.0, lower.getValue(), DELTA);

        input.setPointer(PLUS_X, ROW_B, false, false);
        input.setPrimary(false, true, false);
        screen.update(input, 1.0);
        assertEquals(2.0, bounded.getValue(), DELTA);
        pointer(PLUS_X, ROW_L, false, 'r');
        assertEquals(2.0, bounded.getValue(), DELTA);
        assertEquals(0.0, lower.getValue(), DELTA);
        assertEquals(List.of(CHANGED_B), listener.take());
    }

    /**
     * A stepper whose control would be narrower than 3 pixels is refused when it is placed, nothing changed: by
     * {@code setBounds} in or out of a page, by a column or a row. A control of 3 pixels is accepted.
     */
    @Test
    void testNarrowControlRefused()
    {
        final int narrowest = 5;
        assertThrows(IllegalArgumentException.class, () -> bounded.setBounds(0, 0, narrowest - 1, ROW));
        assertEquals(WIDTH, bounded.getWidth());
        bounded.setBounds(0, 0, narrowest, ROW);
        assertEquals(1, bounded.getPartWidth());
        assertThrows(IllegalArgumentException.class, () -> page.column(0, 0, narrowest - 1, ROW, 0));
        assertEquals(narrowest, bounded.getWidth());
        assertThrows(IllegalArgumentException.class, () -> page.row(0, 0, narrowest - 1, ROW, 0));

        final Stepper loose = new Stepper("loose", "LOOSE", 1.0);
        assertThrows(IllegalArgumentException.class, () -> loose.setBounds(0, 0, narrowest - 1, ROW));
        loose.setBounds(0, 0, narrowest, ROW);
        final Page other = new Page(screen);
        other.add(loose);
        assertEquals(1, other.getWidgets().size());
    }

    /**
     * The refusals of the constructors: a step that is not finite or not above 0, a bound that is not a number, a
     * minimum not below the maximum.
     */
    @Test
    void testRefusals()
    {
        assertThrows(IllegalArgumentException.class, () -> new Stepper("x", "X", 0.0));
        assertThrows(IllegalArgumentException.class, () -> new Stepper("x", "X", -1.0));
        assertThrows(IllegalArgumentException.class, () -> new Stepper("x", "X", Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> new Stepper("x", "X", Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> new Stepper("x", "X", Double.NaN, 5.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> new Stepper("x", "X", 0.0, Double.NaN, 1.0));
        assertThrows(IllegalArgumentException.class, () -> new Stepper("x", "X", 5.0, 5.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> new Stepper("x", "X", 6.0, 5.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> new Stepper("", "X", 1.0));
        assertThrows(IllegalArgumentException.class, () -> new Stepper("x", null, 1.0));
    }
}
