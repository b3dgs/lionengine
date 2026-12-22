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

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests of the value widgets {@link Toggle}, {@link Choice} and {@link Slider} in a {@link UiScreen}: the keys, the
 * repeat, {@code confirm}, the pointer, the slider formula and the listener (REQ-UI-005, ADR-0198 decisions 6, 7 and
 * 12, ADR-0207).
 *
 * <p>
 * The page of {@link #setUp()} holds, in a column at {@code (0, 0)} 120 pixels wide with rows of 10 pixels, the toggle
 * {@code t} ({@code OFF}, {@code ON}), the choice {@code c} ({@code A}, {@code B}, {@code C}) and the slider {@code s}
 * from 0 to 100. The font advances 6 pixels and the padding is 2 pixels, so that the value column of the slider is
 * {@code 3 * 6 + 2 = 20} pixels wide and its track runs from {@code x = 60} over 40 pixels.
 * </p>
 */
final class ValueWidgetsTest
{
    /** Duration of a step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Width of the column. */
    private static final int WIDTH = 120;
    /** Height of a row. */
    private static final int ROW = 10;
    /** Left edge of the track of the slider. */
    private static final double TRACK_X = 60.0;
    /** Width of the track of the slider. */
    private static final double TRACK_WIDTH = 40.0;
    /** Vertical position of the pointer over the toggle. */
    private static final double ROW_T = 5.0;
    /** Vertical position of the pointer over the choice. */
    private static final double ROW_C = 15.0;
    /** Vertical position of the pointer over the slider. */
    private static final double ROW_S = 25.0;
    /** Vertical position of the pointer below the widgets. */
    private static final double BELOW = 50.0;
    /** Event of the slider changed. */
    private static final String CHANGED_S = "changed:s";
    /** Event of the choice changed. */
    private static final String CHANGED_C = "changed:c";
    /** Event of the toggle changed. */
    private static final String CHANGED_T = "changed:t";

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
    /** The toggle. */
    private Toggle toggle;
    /** The choice. */
    private Choice choice;
    /** The slider. */
    private Slider slider;

    /**
     * Creates the screen, its listener and the page of the three value widgets, opened.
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
        toggle = new Toggle("t", "T", "OFF", "ON");
        choice = new Choice("c", "C", "A", "B", "C");
        slider = new Slider("s", "S", 0, 100);
        page.add(toggle);
        page.add(choice);
        page.add(slider);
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
     * Updates the screen with {@code confirm} pressed.
     */
    private void confirm()
    {
        input.setConfirmPressed(true);
        step(STEP);
        input.setConfirmPressed(false);
    }

    /**
     * Updates the screen with the pointer at a position and the primary button in a state.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param hover {@code true} for a mouse, {@code false} for a finger.
     * @param pressed {@code true} if pressed in this step.
     * @param held {@code true} if held.
     * @param released {@code true} if released in this step.
     * @return The returned flag.
     */
    private boolean pointer(double x, double y, boolean hover, boolean pressed, boolean held, boolean released)
    {
        input.setPointer(x, y, true, hover);
        input.setPrimary(pressed, held, released);
        final boolean taken = screen.update(input, STEP);
        input.setPrimary(false, false, false);
        return taken;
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
        pointer(x, y, hover, true, true, false);
        pointer(x, y, hover, false, false, true);
    }

    /**
     * Moves the focus down to a widget.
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
     * The defaults of each widget: a toggle off showing its off text, a choice on its first value, a slider on its
     * minimum of step 1 showing its number.
     */
    @Test
    void testDefaults()
    {
        assertFalse(toggle.isOn());
        assertEquals("OFF", toggle.getValueText().toString());
        assertEquals(0, choice.getIndex());
        assertEquals(3, choice.getCount());
        assertEquals("A", choice.getValueText().toString());
        assertEquals(0, slider.getMin());
        assertEquals(100, slider.getMax());
        assertEquals(1, slider.getStep());
        assertEquals(0, slider.getValue());
        assertEquals("0", slider.getValueText().toString());
        assertTrue(toggle.isFocusable());
        assertTrue(choice.isFocusable());
        assertTrue(slider.isFocusable());
    }

    /**
     * A value set by the game is written in the value text and told to no listener; a slider value is clamped and a
     * choice index out of range is refused.
     */
    @Test
    void testGameSetsValues()
    {
        toggle.setOn(true);
        choice.setIndex(2);
        slider.setValue(-15);
        assertEquals(0, slider.getValue());
        slider.setValue(140);
        assertEquals(100, slider.getValue());
        slider.setValue(-7);
        slider.setValue(42);
        toggle.setOn(false);
        toggle.setOn(true);

        assertTrue(toggle.isOn());
        assertEquals("ON", toggle.getValueText().toString());
        assertEquals("C", choice.getValueText().toString());
        assertEquals(42, slider.getValue());
        assertEquals("42", slider.getValueText().toString());
        assertThrows(IllegalArgumentException.class, () -> choice.setIndex(3));
        assertThrows(IllegalArgumentException.class, () -> choice.setIndex(-1));
        assertEquals(2, choice.getIndex());
        step(STEP);
        assertEquals(List.of(), listener.take());
    }

    /**
     * A text the game sets is replaced by the text of the value at its next change.
     */
    @Test
    void testValueTextReplacedAtChange()
    {
        choice.setValueText("X");
        assertEquals("X", choice.getValueText().toString());
        focus(1);

        press(Direction.RIGHT);

        assertEquals("B", choice.getValueText().toString());
    }

    /**
     * Left and right flip a toggle, once per press: a held direction does not repeat on it; {@code confirm} flips it
     * too, each flip told once.
     */
    @Test
    void testToggleKeys()
    {
        press(Direction.RIGHT);
        assertTrue(toggle.isOn());
        press(Direction.LEFT);
        assertFalse(toggle.isOn());
        assertEquals(List.of(CHANGED_T, CHANGED_T), listener.take());

        hold(Direction.RIGHT, 60);
        assertTrue(toggle.isOn());
        assertEquals(List.of(CHANGED_T), listener.take());

        confirm();
        assertFalse(toggle.isOn());
        assertEquals("OFF", toggle.getValueText().toString());
        assertEquals(List.of(CHANGED_T), listener.take());
        assertSame(toggle, page.getFocus());
    }

    /**
     * Right and {@code confirm} go to the next value of a choice, left to the previous, wrapping at both ends; a held
     * direction repeats.
     */
    @Test
    void testChoiceWraps()
    {
        focus(1);

        press(Direction.LEFT);
        assertEquals(2, choice.getIndex());
        assertEquals("C", choice.getValueText().toString());
        press(Direction.RIGHT);
        assertEquals(0, choice.getIndex());
        confirm();
        assertEquals(1, choice.getIndex());
        assertEquals(List.of(CHANGED_C, CHANGED_C, CHANGED_C), listener.take());

        hold(Direction.RIGHT, 30);
        assertEquals(Math.floorMod(1 + 3, 3), choice.getIndex());
        assertEquals(List.of(CHANGED_C, CHANGED_C, CHANGED_C), listener.take());
    }

    /**
     * A choice of one value never changes and tells nothing; the repeat stops at once on it.
     */
    @Test
    void testChoiceOfOneValue()
    {
        final Page single = new Page(screen);
        final Choice only = new Choice("only", "ONLY", "X");
        single.add(only);
        screen.open(single);

        press(Direction.RIGHT);
        confirm();
        click(0.5, 0.5, true);

        assertEquals(0, only.getIndex());
        assertEquals(List.of(), listener.take());
    }

    /**
     * Left and right change a slider by one step, clamped at both ends without wrap: the repeat stops at an end; one
     * change told per step of value.
     */
    @Test
    void testSliderKeysClamp()
    {
        focus(2);

        press(Direction.LEFT);
        assertEquals(0, slider.getValue());
        assertEquals(List.of(), listener.take());

        hold(Direction.RIGHT, 30);
        assertEquals(3, slider.getValue());
        assertEquals(List.of(CHANGED_S, CHANGED_S, CHANGED_S), listener.take());

        slider.setValue(99);
        hold(Direction.RIGHT, 60);
        assertEquals(100, slider.getValue());
        assertEquals(List.of(CHANGED_S), listener.take());
        assertEquals("100", slider.getValueText().toString());
    }

    /**
     * A step of 5: the keys change the value by 5 and clamp at the maximum, a value off the grid included.
     */
    @Test
    void testSliderStepKeys()
    {
        final Page volume = new Page(screen);
        final Slider music = new Slider("music", "MUSIC", 0, 12, 5);
        volume.add(music);
        volume.column(0, 0, WIDTH, ROW, 0);
        screen.open(volume);

        press(Direction.RIGHT);
        press(Direction.RIGHT);
        assertEquals(10, music.getValue());
        press(Direction.RIGHT);
        assertEquals(12, music.getValue());
        press(Direction.LEFT);
        assertEquals(7, music.getValue());
        assertEquals(List.of("changed:music", "changed:music", "changed:music", "changed:music"), listener.take());
    }

    /**
     * {@code confirm} does nothing to a slider.
     */
    @Test
    void testSliderConfirm()
    {
        focus(2);

        confirm();

        assertEquals(0, slider.getValue());
        assertEquals(List.of(), listener.take());
    }

    /**
     * Up and down still move the focus on a vertical page; on a horizontal page, left and right move the focus and up
     * and down change no value.
     */
    @Test
    void testHorizontalPage()
    {
        page.setAxis(Page.Axis.HORIZONTAL);

        press(Direction.RIGHT);
        assertSame(choice, page.getFocus());
        assertEquals(List.of("focused:c"), listener.take());
        press(Direction.UP);
        press(Direction.DOWN);

        assertEquals(0, choice.getIndex());
        assertEquals(List.of(), listener.take());
    }

    /**
     * A link of the focused widget for a direction across the axis moves the focus instead of changing the value.
     */
    @Test
    void testLinkOverridesValue()
    {
        page.link(toggle, Direction.RIGHT, slider);

        press(Direction.RIGHT);

        assertFalse(toggle.isOn());
        assertSame(slider, page.getFocus());
        assertEquals(List.of("focused:s"), listener.take());
    }

    /**
     * A disabled value widget is skipped by the focus, so that no direction changes it.
     */
    @Test
    void testDisabledSkipped()
    {
        choice.setEnabled(false);

        press(Direction.DOWN);
        press(Direction.RIGHT);

        assertEquals(0, choice.getIndex());
        assertEquals(1, slider.getValue());
        assertEquals(List.of("focused:s", CHANGED_S), listener.take());
    }

    /**
     * A press and a release of the pointer over a toggle flip it and over a choice go to its next value, with a mouse
     * and with a finger; a release elsewhere changes nothing.
     *
     * @param hover {@code true} for a mouse, {@code false} for a finger.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        true, false
    })
    void testPointerToggleChoice(boolean hover)
    {
        click(10.0, ROW_T, hover);
        click(10.0, ROW_C, hover);
        pointer(10.0, ROW_C, hover, true, true, false);
        pointer(10.0, BELOW, hover, false, false, true);

        assertTrue(toggle.isOn());
        assertEquals(1, choice.getIndex());
        final List<String> calls = listener.take();
        assertEquals(List.of(CHANGED_T, CHANGED_C), calls.stream().filter(call -> call.startsWith("changed")).toList());
        assertFalse(calls.contains("activated:t"));
        assertFalse(calls.contains("activated:c"));
    }

    /**
     * The slider formula, step 1: the left end of the track gives the minimum, the right end the maximum, the middle
     * the middle; just before the track and after it the value is clamped.
     *
     * @param hover {@code true} for a mouse, {@code false} for a finger.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        true, false
    })
    void testSliderFormulaEnds(boolean hover)
    {
        slider.setValue(30);
        click(TRACK_X, ROW_S, hover);
        assertEquals(0, slider.getValue());
        click(TRACK_X + TRACK_WIDTH, ROW_S, hover);
        assertEquals(100, slider.getValue());
        click(TRACK_X + TRACK_WIDTH / 2.0, ROW_S, hover);
        assertEquals(50, slider.getValue());
        click(TRACK_X + 10.0, ROW_S, hover);
        assertEquals(25, slider.getValue());
        click(115.0, ROW_S, hover);
        assertEquals(100, slider.getValue());
        click(TRACK_X - 1.0, ROW_S, hover);
        assertEquals(0, slider.getValue());
        assertSame(slider, page.getFocus());
    }

    /**
     * The slider formula with a step of 5 on {@code [0, 100]}: {@code round(offset / 40 * 100 / 5) * 5}, rounded half
     * up, at both ends, the middle, a half step and below it.
     */
    @Test
    void testSliderFormulaStepFive()
    {
        final Page volume = new Page(screen);
        final Slider music = new Slider("music", "MUSIC", 0, 100, 5);
        volume.add(music);
        volume.column(0, 0, WIDTH, ROW, 0);
        screen.open(volume);

        click(TRACK_X, 5.0, true);
        assertEquals(0, music.getValue());
        click(TRACK_X + TRACK_WIDTH, 5.0, true);
        assertEquals(100, music.getValue());
        click(TRACK_X + TRACK_WIDTH / 2.0, 5.0, true);
        assertEquals(50, music.getValue());
        click(TRACK_X + 25.0, 5.0, true);
        assertEquals(65, music.getValue());
        click(TRACK_X + 24.9, 5.0, true);
        assertEquals(60, music.getValue());
        click(TRACK_X + 1.0, 5.0, true);
        assertEquals(5, music.getValue());
        click(TRACK_X + 0.9, 5.0, true);
        assertEquals(0, music.getValue());
    }

    /**
     * The slider formula with a minimum below zero and a range that is not a multiple of the step: the grid starts at
     * the minimum and the maximum is clamped.
     */
    @Test
    void testSliderFormulaOffGrid()
    {
        final Page volume = new Page(screen);
        final Slider tune = new Slider("tune", "TUNE", -10, 10, 3);
        volume.add(tune);
        volume.column(0, 0, WIDTH, ROW, 0);
        screen.open(volume);
        final double trackWidth = WIDTH - 60.0 - 14.0;

        click(TRACK_X, 5.0, true);
        assertEquals(-10, tune.getValue());
        click(TRACK_X + trackWidth, 5.0, true);
        assertEquals(10, tune.getValue());
        click(TRACK_X + trackWidth / 2.0, 5.0, true);
        assertEquals(-1, tune.getValue());
    }

    /**
     * A drag tells one change per change of the value: the moves that keep the value tell nothing, and the value
     * follows the pointer off the slider while the button is held, the release position included.
     *
     * @param hover {@code true} for a mouse, {@code false} for a finger.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        true, false
    })
    void testSliderDrag(boolean hover)
    {
        assertTrue(pointer(TRACK_X + 4.0, ROW_S, hover, true, true, false));
        assertEquals(10, slider.getValue());
        assertTrue(pointer(TRACK_X + 4.1, ROW_S, hover, false, true, false));
        assertTrue(pointer(TRACK_X + 4.15, BELOW, hover, false, true, false));
        assertEquals(10, slider.getValue());
        assertTrue(pointer(TRACK_X + 8.0, BELOW, hover, false, true, false));
        assertEquals(20, slider.getValue());
        assertTrue(pointer(TRACK_X + 8.0, ROW_T, hover, false, true, false));
        assertTrue(pointer(TRACK_X + 12.0, ROW_S, hover, false, false, true));
        assertEquals(30, slider.getValue());
        assertFalse(pointer(TRACK_X + 20.0, BELOW, hover, false, false, false));
        assertEquals(30, slider.getValue());

        final List<String> calls = listener.take();
        assertEquals(List.of(CHANGED_S, CHANGED_S, CHANGED_S),
                     calls.stream().filter(call -> call.startsWith("changed")).toList());
        assertSame(slider, page.getFocus());
        assertFalse(calls.contains("activated:s"));
    }

    /**
     * A tap on the slider, a press and its release in one step, sets the value once; the value does not follow a
     * pointer outside the frame.
     */
    @Test
    void testSliderTapAndOutsideFrame()
    {
        pointer(TRACK_X + 20.0, ROW_S, false, true, false, true);
        assertEquals(50, slider.getValue());
        assertEquals(List.of(CHANGED_S), listener.take());

        pointer(TRACK_X, ROW_S, false, true, true, false);
        assertEquals(0, slider.getValue());
        input.setPointer(TRACK_X + TRACK_WIDTH, ROW_S, false, false);
        input.setPrimary(false, true, false);
        screen.update(input, STEP);
        assertEquals(0, slider.getValue());
        pointer(TRACK_X + TRACK_WIDTH, ROW_S, false, false, false, true);
        assertEquals(100, slider.getValue());
        assertEquals(List.of(CHANGED_S, CHANGED_S), listener.take());
    }

    /**
     * A press left of the track, on the label of the slider, only gives it the focus, whatever the pointer does until
     * its release (KIT-9, ADR-0467); the track is pressed from half a knob left of its left edge.
     *
     * @param hover {@code true} for a mouse, {@code false} for a finger.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        true, false
    })
    void testSliderPressOnLabel(boolean hover)
    {
        slider.setValue(30);
        pointer(10.0, ROW_S, hover, true, true, false);
        assertEquals(30, slider.getValue());
        assertSame(slider, page.getFocus());
        pointer(TRACK_X + 20.0, ROW_S, hover, false, true, false);
        pointer(TRACK_X + 20.0, ROW_S, hover, false, false, true);
        assertEquals(30, slider.getValue());
        assertFalse(listener.take().contains(CHANGED_S));

        pointer(TRACK_X - UiTheme.DEFAULT_KNOB_WIDTH / 2.0 - 0.25, ROW_S, hover, true, false, true);
        assertEquals(30, slider.getValue());
        pointer(TRACK_X - UiTheme.DEFAULT_KNOB_WIDTH / 2.0, ROW_S, hover, true, false, true);
        assertEquals(0, slider.getValue());
        assertEquals(List.of(CHANGED_S), listener.take());
    }

    /**
     * A finger lifted is flagged outside the frame: the slider takes the position it left (KIT-1, ADR-0467).
     */
    @Test
    void testSliderFingerLifted()
    {
        pointer(TRACK_X + 4.0, ROW_S, false, true, true, false);
        input.setPointer(TRACK_X + 20.0, ROW_S, false, false);
        input.setPrimary(false, false, true);
        screen.update(input, STEP);

        assertEquals(50, slider.getValue());
        assertEquals(List.of(CHANGED_S, CHANGED_S), listener.take());
    }

    /**
     * Pressing a toggle and dragging over the slider changes no slider: only the captured widget follows the pointer.
     */
    @Test
    void testOnlyCapturedFollows()
    {
        pointer(10.0, ROW_T, false, true, true, false);
        pointer(TRACK_X + 20.0, ROW_S, false, false, true, false);
        pointer(TRACK_X + 20.0, ROW_S, false, false, false, true);

        assertEquals(0, slider.getValue());
        assertFalse(toggle.isOn());
        assertEquals(List.of(), listener.take());
    }

    /**
     * The refusals of the constructors: a choice without value, with a {@code null} array or text; a slider whose
     * minimum is not below its maximum or whose step is below 1; a toggle without its texts.
     */
    @Test
    void testRefusals()
    {
        assertThrows(IllegalArgumentException.class, () -> new Choice("x", "X"));
        assertThrows(IllegalArgumentException.class, () -> new Choice("x", "X", (CharSequence[]) null));
        assertThrows(IllegalArgumentException.class, () -> new Choice("x", "X", "A", null));
        assertThrows(IllegalArgumentException.class, () -> new Slider("x", "X", 5, 5));
        assertThrows(IllegalArgumentException.class, () -> new Slider("x", "X", 6, 5));
        assertThrows(IllegalArgumentException.class, () -> new Slider("x", "X", 0, 5, 0));
        assertThrows(IllegalArgumentException.class, () -> new Toggle("x", "X", null, "ON"));
        assertThrows(IllegalArgumentException.class, () -> new Toggle("x", "X", "OFF", null));
    }

    /**
     * A choice over a source reads its values at each use: the text of the index, the index brought back when values
     * are removed, an empty text and no step without value (KIT-16, ADR-0467).
     */
    @Test
    void testChoiceSource()
    {
        final List<String> names = new ArrayList<>(List.of("LOW", "MEDIUM", "HIGH"));
        final Choice size = new Choice("size", "SIZE", new ChoiceValues()
        {
            @Override
            public int size()
            {
                return names.size();
            }

            @Override
            public void get(int index, StringBuilder builder)
            {
                builder.append(names.get(index));
            }
        });
        final Page other = openOnly(size);

        assertEquals("LOW", size.getValueText().toString());
        press(Direction.LEFT);
        assertEquals(2, size.getIndex());
        assertEquals("HIGH", size.getValueText().toString());
        names.set(2, "ULTRA");
        assertEquals("ULTRA", size.getValueText().toString());
        names.remove(2);
        assertEquals("MEDIUM", size.getValueText().toString());
        assertEquals(1, size.getIndex());
        size.setIndex(0);
        assertEquals("LOW", size.getValueText().toString());
        assertThrows(IllegalArgumentException.class, () -> size.setIndex(2));
        names.clear();
        press(Direction.RIGHT);
        assertEquals("", size.getValueText().toString());
        assertEquals(0, size.getIndex());
        assertEquals(List.of("changed:size"), listener.take());
        assertSame(size, other.getFocus());
        assertThrows(IllegalArgumentException.class, () -> new Choice("x", "X", (ChoiceValues) null));
    }

    /**
     * A choice whose value the game steps itself keeps no index: each step tells its direction, {@code confirm} and the
     * pointer going to the next value; the text is the one the game gives now (KIT-16, USE-8, ADR-0467).
     */
    @Test
    void testChoiceUncounted()
    {
        final int[] value =
        {
            5
        };
        final Choice volume = new Choice("volume", "VOLUME", new ChoiceValues()
        {
            @Override
            public int size()
            {
                return UNCOUNTED;
            }

            @Override
            public void get(int index, StringBuilder builder)
            {
                assertEquals(0, index);
                builder.append(value[0]);
            }
        });
        openOnly(volume);
        screen.setListener(new UiListener()
        {
            @Override
            public void onStepped(Widget widget, int direction)
            {
                assertSame(volume, widget);
                value[0] += direction;
            }

            @Override
            public void onChanged(Widget widget)
            {
                throw new IllegalStateException("A step is told once: " + widget.getId());
            }
        });

        assertEquals("5", volume.getValueText().toString());
        press(Direction.LEFT);
        press(Direction.LEFT);
        assertEquals("3", volume.getValueText().toString());
        press(Direction.RIGHT);
        input.setConfirmPressed(true);
        screen.update(input, STEP);
        input.setConfirmPressed(false);
        click(10.0, 5.0, false);
        assertEquals("6", volume.getValueText().toString());
        assertEquals(0, volume.getIndex());
        assertEquals(ChoiceValues.UNCOUNTED, volume.getCount());
    }

    /**
     * Opens a page of one widget over the others.
     *
     * @param widget The widget.
     * @return The page.
     */
    private Page openOnly(Widget widget)
    {
        final Page other = new Page(screen);
        other.add(widget);
        other.column(0, 0, WIDTH, ROW, 0);
        screen.open(other);
        return other;
    }

    /**
     * The choice copies its array of values, not the texts.
     */
    @Test
    void testChoiceCopiesArray()
    {
        final CharSequence[] values =
        {
            "A", "B"
        };
        final Choice copy = new Choice("copy", "COPY", values);
        values[0] = "Z";

        assertEquals("A", copy.getValueText().toString());
    }

    /**
     * A slider whose track would be narrower than 1 pixel is refused when it is placed in a page, nothing changed: by
     * {@code setBounds}, by a column or a row, and when added to a page after being placed; placed out of a page, it is
     * checked when added. A track of 1 pixel is accepted.
     */
    @Test
    void testNarrowTrackRefused()
    {
        final int narrowest = 2 * 20 + 1;
        assertThrows(IllegalArgumentException.class, () -> slider.setBounds(0, 0, narrowest - 1, ROW));
        assertEquals(WIDTH, slider.getWidth());
        slider.setBounds(0, 0, narrowest, ROW);
        assertEquals(1, slider.getTrackWidth(screen.getTheme()));
        assertThrows(IllegalArgumentException.class, () -> page.column(0, 0, narrowest - 1, ROW, 0));
        assertEquals(WIDTH, toggle.getWidth());
        assertThrows(IllegalArgumentException.class, () -> page.row(0, 0, narrowest - 1, ROW, 0));
        assertEquals(WIDTH, toggle.getWidth());

        slider.setVisible(false);
        page.column(0, 0, narrowest - 1, ROW, 0);
        assertEquals(narrowest - 1, toggle.getWidth());

        final Slider loose = new Slider("loose", "LOOSE", 0, 100);
        loose.setBounds(0, 0, narrowest - 1, ROW);
        final Page other = new Page(screen);
        assertThrows(IllegalArgumentException.class, () -> other.add(loose));
        assertEquals(List.of(), other.getWidgets());
        loose.setBounds(0, 0, narrowest, ROW);
        other.add(loose);
        final Slider unplaced = new Slider("unplaced", "UNPLACED", 0, 100);
        other.add(unplaced);
        assertEquals(2, other.getWidgets().size());
    }
}
