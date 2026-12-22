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
 * Tests of {@link ListBox} in a {@link UiScreen}: the selection by the keys and the scroll that follows it at both
 * ends, leaving the list at its ends, an empty source, a source that changes, a tap activating a row, the drag distance
 * and the scroll by whole rows (REQ-UI-005, ADR-0198 decision 6, ADR-0216).
 *
 * <p>
 * The page of {@link #setUp()} holds the button {@code top} at {@code (0, 0)} 100 by 10 pixels, the list {@code l} of
 * ten rows of 4 pixels at {@code (0, 10)} 100 by 16 pixels (four visible rows, from {@code y = 10}, 14, 18 and 22),
 * then the button {@code bottom} at {@code (0, 26)} 100 by 10 pixels.
 * </p>
 */
final class ListBoxTest
{
    /** Duration of a step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps of a long hold: two seconds. */
    private static final int LONG_HOLD = 120;
    /** Width of the widgets. */
    private static final int WIDTH = 100;
    /** Height of a button. */
    private static final int BUTTON = 10;
    /** Top edge of the list. */
    private static final int LIST_TOP = 10;
    /** Height of a row of the list. */
    private static final int ROW = 4;
    /** Visible rows of the list. */
    private static final int VISIBLE = 4;
    /** Rows of the source. */
    private static final int COUNT = 10;
    /** Horizontal position of the pointer. */
    private static final double X = 50.0;
    /** Event of the list changed. */
    private static final String CHANGED = "changed:l";
    /** Event of the list activated. */
    private static final String ACTIVATED = "activated:l";
    /** Event of the focus on the list. */
    private static final String FOCUSED = "focused:l";

    /**
     * Returns the vertical position of the pointer in a visible row.
     *
     * @param rank The rank of the row from the top of the list.
     * @return The position, one pixel under the top of the row.
     */
    private static double rowY(int rank)
    {
        return LIST_TOP + rank * ROW + 1.0;
    }

    /** The backend, cache and font. */
    private UiFixture fixture;
    /** The screen. */
    private UiScreen screen;
    /** The listener. */
    private Recorder listener;
    /** The input, reused. */
    private UiInput input;
    /** The source of the list. */
    private Rows rows;
    /** The page. */
    private Page page;
    /** The button above the list. */
    private Button top;
    /** The list. */
    private ListBox list;
    /** The button below the list. */
    private Button bottom;

    /**
     * Creates the screen, its listener and the page of the list between two buttons, opened, focused on {@code top}.
     */
    @BeforeEach
    void setUp()
    {
        fixture = new UiFixture();
        screen = fixture.createScreen();
        listener = new Recorder();
        screen.setListener(listener);
        input = new UiInput();
        rows = new Rows(COUNT);
        page = new Page(screen);
        top = new Button("top", "TOP");
        list = new ListBox("l", rows, ROW);
        bottom = new Button("bottom", "BOTTOM");
        page.add(top);
        page.add(list);
        page.add(bottom);
        top.setBounds(0, 0, WIDTH, BUTTON);
        list.setBounds(0, LIST_TOP, WIDTH, VISIBLE * ROW);
        bottom.setBounds(0, LIST_TOP + VISIBLE * ROW, WIDTH, BUTTON);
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
     * @param held The directions held.
     */
    private void step(Direction... held)
    {
        for (final Direction direction : Direction.values())
        {
            input.setHeld(direction, List.of(held).contains(direction));
        }
        screen.update(input, STEP);
    }

    /**
     * Presses a direction for one step, then releases it for one step.
     *
     * @param direction The direction.
     */
    private void press(Direction direction)
    {
        step(direction);
        step();
    }

    /**
     * Holds a direction from its press for a time, then releases it.
     *
     * @param direction The direction.
     * @param steps The steps after the step of the press.
     */
    private void hold(Direction direction, int steps)
    {
        for (int i = 0; i <= steps; i++)
        {
            step(direction);
        }
        step();
    }

    /**
     * Updates the screen with {@code confirm} pressed.
     */
    private void confirm()
    {
        input.setConfirmPressed(true);
        step();
        input.setConfirmPressed(false);
    }

    /**
     * Updates the screen with the pointer at a position inside the frame and the primary button in a state.
     *
     * @param y The vertical position.
     * @param hover {@code true} for a mouse, {@code false} for a finger.
     * @param pressed {@code true} if pressed in this step.
     * @param held {@code true} if held.
     * @param released {@code true} if released in this step.
     */
    private void pointer(double y, boolean hover, boolean pressed, boolean held, boolean released)
    {
        input.setPointer(X, y, true, hover);
        input.setPrimary(pressed, held, released);
        screen.update(input, STEP);
        input.setPrimary(false, false, false);
    }

    /**
     * Presses the pointer at a position, moves it held through other positions, and releases it at the last one.
     *
     * @param hover {@code true} for a mouse, {@code false} for a finger.
     * @param ys The positions: the press, the moves, the release.
     */
    private void gesture(boolean hover, double... ys)
    {
        pointer(ys[0], hover, true, true, false);
        for (int i = 1; i < ys.length - 1; i++)
        {
            pointer(ys[i], hover, false, true, false);
        }
        pointer(ys[ys.length - 1], hover, false, false, true);
    }

    /**
     * Moves the focus from {@code top} to the list and forgets the events.
     */
    private void focusList()
    {
        press(Direction.DOWN);
        assertSame(list, page.getFocus());
        assertEquals(List.of(FOCUSED), listener.take());
    }

    /**
     * Checks the selection and the first visible row.
     *
     * @param selected The selected row.
     * @param first The first visible row.
     */
    private void assertRows(int selected, int first)
    {
        assertEquals(selected, list.getSelected());
        assertEquals(first, list.getFirstVisible());
    }

    /**
     * The defaults of a list: the first row selected and visible, an empty label, the row height given, the visible
     * rows of its height (none before it is placed), focusable; the text of a row is written by the source into the
     * builder of the list.
     */
    @Test
    void testDefaults()
    {
        assertRows(0, 0);
        assertEquals(ROW, list.getRowHeight());
        assertEquals(VISIBLE, list.getVisibleRows());
        assertSame(rows, list.getRows());
        assertEquals("", list.getLabel().toString());
        assertEquals("", list.getValueText().toString());
        assertTrue(list.isFocusable());
        assertEquals("ROW7", list.getRowText(7).toString());
        assertEquals("ROW3", list.getRowText(3).toString());
        assertEquals(0, new ListBox("unplaced", rows, ROW).getVisibleRows());
    }

    /**
     * A {@code null} id or source, a row height below 1 and a row out of the source are refused, nothing changed.
     */
    @Test
    void testRefusals()
    {
        assertThrows(IllegalArgumentException.class, () -> new ListBox(null, rows, ROW));
        assertThrows(IllegalArgumentException.class, () -> new ListBox("x", null, ROW));
        assertThrows(IllegalArgumentException.class, () -> new ListBox("x", rows, 0));
        assertThrows(IllegalArgumentException.class, () -> list.setSelected(-1));
        assertThrows(IllegalArgumentException.class, () -> list.setSelected(COUNT));
        assertRows(0, 0);
    }

    /**
     * {@code down} moves the selection row by row, told as a change; the first visible row follows once the selection
     * passes the last visible row; a held direction runs to the last row and stops there, with no wrap and no focus
     * move; the same up to the first row.
     */
    @Test
    void testSelectionAndScrollAtBothEnds()
    {
        focusList();

        press(Direction.DOWN);
        press(Direction.DOWN);
        press(Direction.DOWN);
        assertRows(3, 0);
        press(Direction.DOWN);
        assertRows(4, 1);
        assertEquals(List.of(CHANGED, CHANGED, CHANGED, CHANGED), listener.take());

        hold(Direction.DOWN, LONG_HOLD);
        assertRows(COUNT - 1, COUNT - VISIBLE);
        assertEquals(List.of(CHANGED, CHANGED, CHANGED, CHANGED, CHANGED), listener.take());
        assertSame(list, page.getFocus());

        hold(Direction.UP, LONG_HOLD);
        assertRows(0, 0);
        assertEquals(COUNT - 1, listener.take().size());
        assertSame(list, page.getFocus());
    }

    /**
     * At the last row, a new press of {@code down} leaves the list to the next widget, told as a focus move; back in
     * the list, the selection is kept; at the first row, a new press of {@code up} leaves it to the previous widget.
     */
    @Test
    void testLeaveAtEnds()
    {
        focusList();
        list.setSelected(COUNT - 1);

        press(Direction.DOWN);
        assertSame(bottom, page.getFocus());
        assertEquals(List.of("focused:bottom"), listener.take());

        press(Direction.UP);
        assertSame(list, page.getFocus());
        assertRows(COUNT - 1, COUNT - VISIBLE);
        list.setSelected(0);
        press(Direction.UP);
        assertSame(top, page.getFocus());
        assertEquals(List.of(FOCUSED, "focused:top"), listener.take());
    }

    /**
     * A link of the list for a direction applies only at the end of the list: in the middle, the direction moves the
     * selection.
     */
    @Test
    void testLinkAtEnd()
    {
        page.link(list, Direction.DOWN, top);
        focusList();

        press(Direction.DOWN);
        assertRows(1, 0);
        list.setSelected(COUNT - 1);
        press(Direction.DOWN);
        assertSame(top, page.getFocus());
        assertEquals(List.of(CHANGED, "focused:top"), listener.take());
    }

    /**
     * {@code left} and {@code right} change nothing on a vertical page; on a horizontal page they move the focus and
     * {@code up} and {@code down} still move the selection, an end leaving nothing across the axis.
     */
    @Test
    void testAxes()
    {
        focusList();
        press(Direction.RIGHT);
        press(Direction.LEFT);
        assertSame(list, page.getFocus());
        assertEquals(List.of(), listener.take());

        page.setAxis(Page.Axis.HORIZONTAL);
        press(Direction.DOWN);
        assertRows(1, 0);
        press(Direction.RIGHT);
        assertSame(bottom, page.getFocus());
        press(Direction.LEFT);
        press(Direction.UP);
        press(Direction.UP);
        assertRows(0, 0);
        assertSame(list, page.getFocus());
        assertEquals(List.of(CHANGED, "focused:bottom", FOCUSED, CHANGED), listener.take());
    }

    /**
     * {@code confirm} activates the selected row, the game reading it from the list.
     */
    @Test
    void testConfirmActivates()
    {
        focusList();
        press(Direction.DOWN);
        press(Direction.DOWN);
        listener.take();

        confirm();

        assertEquals(List.of(ACTIVATED), listener.take());
        assertRows(2, 0);
    }

    /**
     * An empty source selects nothing; the list still takes the focus, {@code confirm} and a tap activate nothing, and
     * a press of {@code down} leaves it at once; rows given later select the first one.
     */
    @Test
    void testEmptySource()
    {
        rows.setCount(0);
        assertRows(-1, 0);
        focusList();

        confirm();
        gesture(false, rowY(0), rowY(0));
        assertEquals(List.of(), listener.take());
        assertSame(list, page.getFocus());

        press(Direction.DOWN);
        assertSame(bottom, page.getFocus());
        assertEquals(List.of("focused:bottom"), listener.take());
        assertThrows(IllegalArgumentException.class, () -> list.setSelected(0));

        rows.setCount(2);
        assertRows(0, 0);
    }

    /**
     * Rows removed by the game bring the selection to the last row and the first visible row so that the last row is
     * at the bottom, told to no listener.
     */
    @Test
    void testSourceShrinks()
    {
        list.setSelected(COUNT - 1);
        assertRows(COUNT - 1, COUNT - VISIBLE);

        rows.setCount(5);
        step();

        assertRows(4, 1);
        assertEquals(List.of(), listener.take());
    }

    /**
     * A press and a release on one row select it, told as a change, then activate it; on the selected row, they only
     * activate it; a tap in one step activates too. With a mouse and with a finger.
     *
     * @param hover {@code true} for a mouse, {@code false} for a finger.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        true, false
    })
    void testTapActivatesRow(boolean hover)
    {
        gesture(hover, rowY(2), rowY(2));
        assertRows(2, 0);
        assertSame(list, page.getFocus());
        final List<String> events = listener.take();
        assertEquals(List.of(CHANGED, ACTIVATED), events.subList(events.size() - 2, events.size()));

        gesture(hover, rowY(2), rowY(2) + 2.0);
        assertEquals(List.of(ACTIVATED), listener.take());

        pointer(rowY(3), hover, true, false, true);
        assertRows(3, 0);
        assertEquals(List.of(CHANGED, ACTIVATED), listener.take());
    }

    /**
     * A release over another row than the pressed one, below the list or after a press below the last row of the
     * source activates nothing.
     */
    @Test
    void testReleaseElsewhere()
    {
        gesture(false, rowY(1) + 2.0, rowY(2));
        gesture(false, rowY(1), LIST_TOP + VISIBLE * ROW + 1.0);
        rows.setCount(2);
        gesture(false, rowY(3), rowY(3));

        assertRows(0, 0);
        assertEquals(List.of(), listener.take());
    }

    /**
     * A move of 4 pixels from the press is no drag: nothing scrolls and the release back on the pressed row activates
     * it. A move of 5 pixels is a drag: the rows scroll by one row of 4 pixels and the release activates nothing, even
     * back on the pressed row.
     */
    @Test
    void testDragDistance()
    {
        final double press = rowY(3);
        gesture(false, press, press - ListBox.DRAG_DISTANCE, press);
        assertRows(3, 0);
        assertEquals(List.of(CHANGED, ACTIVATED), listener.take());

        pointer(press, false, true, true, false);
        pointer(press - ListBox.DRAG_DISTANCE - 1.0, false, false, true, false);
        assertRows(3, 1);
        pointer(press, false, false, false, true);
        assertRows(3, 0);
        assertEquals(List.of(), listener.take());
    }

    /**
     * A drag scrolls by whole rows, one per row height moved toward zero, clamped to the rows of the source, the step
     * of the release included; the selection stays, even out of view, until a key moves it back into view.
     */
    @Test
    void testWholeRowScrolling()
    {
        final double press = rowY(3);
        pointer(press, false, true, true, false);
        final double[] moves =
        {
            7.0, 8.0, 11.0, 12.0, -3.0, 100.0, 23.0
        };
        final int[] firsts =
        {
            1, 2, 2, 3, 0, COUNT - VISIBLE, 5
        };
        for (int i = 0; i < moves.length; i++)
        {
            pointer(press - moves[i], false, false, true, false);
            assertEquals(firsts[i], list.getFirstVisible(), "move " + moves[i]);
        }
        pointer(press - 9.0, false, false, false, true);
        assertRows(0, 2);
        assertEquals(List.of(), listener.take());

        press(Direction.DOWN);
        assertRows(1, 1);
        assertEquals(List.of(CHANGED), listener.take());
    }

    /**
     * A list lower than one row shows none: the keys still move the selection, the first visible row being the
     * selection, and a tap activates nothing.
     */
    @Test
    void testLowerThanOneRow()
    {
        list.setBounds(0, LIST_TOP, WIDTH, ROW - 1);
        assertEquals(0, list.getVisibleRows());
        focusList();

        press(Direction.DOWN);
        press(Direction.DOWN);
        assertRows(2, 2);
        gesture(false, LIST_TOP + 1.0, LIST_TOP + 1.0);

        assertEquals(List.of(CHANGED, CHANGED), listener.take());
    }

    /**
     * The wheel over an enabled list scrolls its rows by the rows of the step, clamped, the selection kept and nothing
     * told; beside the list, on a disabled one or while a widget is pressed it does nothing (KIT-15, ADR-0467).
     */
    @Test
    void testWheel()
    {
        input.setScroll(2);
        pointer(rowY(0), true, false, false, false);
        listener.take();
        assertEquals(2, list.getFirstVisible());
        assertEquals(0, list.getSelected());
        input.setScroll(Integer.MAX_VALUE);
        pointer(rowY(0), true, false, false, false);
        assertEquals(COUNT - VISIBLE, list.getFirstVisible());
        input.setScroll(-1);
        pointer(rowY(0), false, false, false, false);
        assertEquals(COUNT - VISIBLE - 1, list.getFirstVisible());
        assertEquals(List.of(), listener.take());

        pointer(1.0, true, false, false, false);
        list.setEnabled(false);
        pointer(rowY(0), true, false, false, false);
        list.setEnabled(true);
        input.setScroll(0);
        pointer(rowY(0), true, true, true, false);
        input.setScroll(-1);
        pointer(rowY(0), true, false, true, false);
        assertEquals(COUNT - VISIBLE - 1, list.getFirstVisible());
        assertEquals(-1, input.getScroll());
        input.clear();
        assertEquals(0, input.getScroll());
    }
}
