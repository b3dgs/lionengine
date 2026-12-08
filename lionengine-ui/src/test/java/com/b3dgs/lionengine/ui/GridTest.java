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

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Tests of the grid placement of {@link Page} and of its focus in two dimensions in {@link UiScreen}: the cells of a 3
 * by 3 grid with a hidden widget keeping its cell, the directions moving the focus in the row and the column with wrap
 * on and off, a partial last row, a link overriding them, value widgets changed by {@code confirm} only, a list keeping
 * {@link Direction#UP} and {@link Direction#DOWN}, the end of the grid by a column, the refusals, and no allocation per
 * update (REQ-UI-008, ADR-0272 decision 10, ADR-0281).
 *
 * <p>
 * The grid of {@link #grid(String...)} has 3 columns of cells of 32 by 32 pixels, 6 pixels apart, from
 * {@code (10, 20)}: {@code a b c} on the first row, {@code d e f} on the second, {@code g h i} on the third.
 * </p>
 */
final class GridTest
{
    /** Duration of a step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Left edge of the grid. */
    private static final int LEFT = 10;
    /** Top edge of the grid. */
    private static final int TOP = 20;
    /** Columns of the grid. */
    private static final int COLUMNS = 3;
    /** Size of a cell. */
    private static final int CELL = 32;
    /** Space between two cells. */
    private static final int SPACING = 6;
    /** Ids of the nine buttons of the full grid. */
    private static final String[] NINE =
    {
        "a", "b", "c", "d", "e", "f", "g", "h", "i"
    };
    /** Steps of the allocation test. */
    private static final int STEPS = 1000;
    /** Tolerance of the allocation test, in bytes. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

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

    /**
     * Creates the screen, its listener and an empty page.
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
     * Adds one button per id to the page, places it in the grid and opens it.
     *
     * @param ids The ids of the buttons.
     */
    private void grid(String... ids)
    {
        for (final String id : ids)
        {
            page.add(new Button(id, id));
        }
        page.grid(LEFT, TOP, COLUMNS, CELL, CELL, SPACING);
        screen.open(page);
    }

    /**
     * Returns a widget of the page.
     *
     * @param id The id of the widget.
     * @return The widget.
     */
    private Widget get(String id)
    {
        return page.getWidgets().stream().filter(widget -> widget.getId().equals(id)).findFirst().orElseThrow();
    }

    /**
     * Presses a direction for one step, then releases it in the next.
     *
     * @param direction The direction.
     */
    private void press(Direction direction)
    {
        input.setHeld(direction, true);
        screen.update(input, STEP);
        input.setHeld(direction, false);
        screen.update(input, STEP);
    }

    /**
     * Presses directions one after the other and returns the id of the focused widget.
     *
     * @param directions The directions.
     * @return The id of the focused widget after them.
     */
    private String focusAfter(Direction... directions)
    {
        for (final Direction direction : directions)
        {
            press(direction);
        }
        return page.getFocus().getId();
    }

    /**
     * Gives the focus to a widget by a hovering mouse.
     *
     * @param id The id of the focusable widget.
     */
    private void focus(String id)
    {
        final Widget widget = get(id);
        input.setPointer(widget.getX() + 1.0, widget.getY() + 1.0, true, true);
        screen.update(input, STEP);
        input.setPointer(0.0, 0.0, false, false);
        screen.update(input, STEP);
        assertSame(widget, page.getFocus());
        listener.take();
    }

    /**
     * Every widget, the hidden one included, is placed in the cell of its rank, row by row; the page knows its columns.
     */
    @Test
    void testCells()
    {
        for (final String id : NINE)
        {
            page.add(new Button(id, id));
        }
        get("e").setVisible(false);
        assertEquals(0, page.getColumns());

        page.grid(LEFT, TOP, COLUMNS, CELL, CELL, SPACING);

        assertEquals(COLUMNS, page.getColumns());
        final List<Widget> widgets = page.getWidgets();
        for (int i = 0; i < widgets.size(); i++)
        {
            final Widget widget = widgets.get(i);
            assertEquals(LEFT + i % COLUMNS * (CELL + SPACING), widget.getX(), widget.getId());
            assertEquals(TOP + i / COLUMNS * (CELL + SPACING), widget.getY(), widget.getId());
            assertEquals(CELL, widget.getWidth());
            assertEquals(CELL, widget.getHeight());
        }
        assertEquals(48, get("e").getX());
        assertEquals(58, get("e").getY());
        assertEquals(86, get("i").getX());
        assertEquals(96, get("i").getY());
    }

    /**
     * A grid of other cell sizes and no spacing places its cells side by side.
     */
    @Test
    void testCellsNoSpacing()
    {
        page.add(new Button("a", "A"));
        page.add(new Button("b", "B"));
        page.add(new Button("c", "C"));

        page.grid(0, 0, 2, 20, 10, 0);

        assertEquals(20, get("b").getX());
        assertEquals(0, get("b").getY());
        assertEquals(0, get("c").getX());
        assertEquals(10, get("c").getY());
        assertEquals(20, get("c").getWidth());
        assertEquals(10, get("c").getHeight());
    }

    /**
     * With wrap on, the directions move in the row and the column and wrap in them, skipping the hidden widget; each
     * move is told.
     */
    @Test
    void testWrap()
    {
        grid(NINE);
        get("e").setVisible(false);

        assertEquals("b", focusAfter(Direction.RIGHT));
        assertEquals(List.of("focused:b"), listener.take());
        assertEquals("c", focusAfter(Direction.RIGHT));
        assertEquals("a", focusAfter(Direction.RIGHT));
        assertEquals("c", focusAfter(Direction.LEFT));
        assertEquals("i", focusAfter(Direction.UP));
        assertEquals("f", focusAfter(Direction.UP));
        assertEquals("d", focusAfter(Direction.LEFT));
        assertEquals("f", focusAfter(Direction.RIGHT));
        assertEquals("i", focusAfter(Direction.DOWN));
        assertEquals("c", focusAfter(Direction.DOWN));
        assertEquals("b", focusAfter(Direction.LEFT));
        assertEquals("h", focusAfter(Direction.DOWN));
        assertEquals("b", focusAfter(Direction.DOWN));
        assertEquals("h", focusAfter(Direction.UP));
    }

    /**
     * With wrap off, the directions stop at the ends of the row and the column, telling nothing.
     */
    @Test
    void testNoWrap()
    {
        grid(NINE);
        page.setWrap(false);
        get("e").setVisible(false);

        assertEquals("a", focusAfter(Direction.LEFT));
        assertEquals("a", focusAfter(Direction.UP));
        assertEquals(List.of(), listener.take());
        assertEquals("c", focusAfter(Direction.RIGHT, Direction.RIGHT, Direction.RIGHT));
        assertEquals("i", focusAfter(Direction.DOWN, Direction.DOWN, Direction.DOWN));
        assertEquals("g", focusAfter(Direction.LEFT, Direction.LEFT, Direction.LEFT));
        assertEquals("a", focusAfter(Direction.UP, Direction.UP, Direction.UP));
        focus("b");
        assertEquals("h", focusAfter(Direction.DOWN));
        assertEquals("h", focusAfter(Direction.DOWN));
        assertEquals("b", focusAfter(Direction.UP));
        assertEquals("b", focusAfter(Direction.UP));
    }

    /**
     * A held direction repeats along the row and stops at its end without wrap.
     */
    @Test
    void testRepeatStopsAtEnd()
    {
        grid(NINE);
        page.setWrap(false);
        input.setHeld(Direction.RIGHT, true);
        screen.update(input, STEP);

        screen.update(input, 1.0);

        assertSame(get("c"), page.getFocus());
        assertEquals(List.of("focused:b", "focused:c"), listener.take());
    }

    /**
     * A partial last row and the columns it leaves short: the focus wraps in the widgets they hold.
     */
    @Test
    void testPartialRow()
    {
        grid("a", "b", "c", "d", "e", "f", "g", "h");

        focus("f");
        assertEquals("c", focusAfter(Direction.DOWN));
        assertEquals("f", focusAfter(Direction.UP));
        assertEquals("c", focusAfter(Direction.DOWN));
        focus("h");
        assertEquals("g", focusAfter(Direction.RIGHT));
        assertEquals("h", focusAfter(Direction.LEFT));
        assertEquals("b", focusAfter(Direction.DOWN));
    }

    /**
     * A row or a column without another focusable widget keeps the focus, with wrap on.
     */
    @Test
    void testAlone()
    {
        grid("a", "b", "c", "d");
        get("b").setEnabled(false);
        get("c").setVisible(false);
        get("d").setEnabled(false);

        assertEquals("a", focusAfter(Direction.RIGHT, Direction.LEFT, Direction.DOWN, Direction.UP));
        assertEquals(List.of(), listener.take());
    }

    /**
     * A link of the game overrides the grid for its widget and direction, the other directions keeping the grid; a
     * link to a widget that is not focusable moves nothing.
     */
    @Test
    void testLinkOverrides()
    {
        grid(NINE);
        page.link(get("a"), Direction.RIGHT, get("i"));
        page.link(get("i"), Direction.UP, get("e"));
        get("e").setEnabled(false);

        assertEquals("i", focusAfter(Direction.RIGHT));
        assertEquals(List.of("focused:i"), listener.take());
        assertEquals("i", focusAfter(Direction.UP));
        assertEquals(List.of(), listener.take());
        assertEquals("g", focusAfter(Direction.RIGHT));
        assertEquals("a", focusAfter(Direction.DOWN));
    }

    /**
     * On a grid no direction changes a value: the directions move the focus from a toggle and a slider, and
     * {@code confirm} flips the toggle.
     */
    @Test
    void testValueWidgets()
    {
        final Toggle toggle = new Toggle("toggle", "T", "OFF", "ON");
        page.add(toggle);
        final Slider slider = new Slider("slider", "S", 0, 10);
        page.add(slider);
        page.add(new Button("ok", "OK"));
        page.grid(0, 0, COLUMNS, 64, 10, 0);
        screen.open(page);

        assertEquals("slider", focusAfter(Direction.RIGHT));
        assertEquals(0, slider.getValue());
        assertEquals("toggle", focusAfter(Direction.LEFT));
        assertEquals("ok", focusAfter(Direction.LEFT));
        assertEquals("toggle", focusAfter(Direction.RIGHT));
        assertFalse(toggle.isOn());
        assertEquals(List.of("focused:slider", "focused:toggle", "focused:ok", "focused:toggle"), listener.take());

        input.setConfirmPressed(true);
        screen.update(input, STEP);
        input.setConfirmPressed(false);

        assertTrue(toggle.isOn());
        assertEquals(List.of("changed:toggle"), listener.take());
    }

    /**
     * A list of a grid keeps {@link Direction#UP} and {@link Direction#DOWN} for its selection and is left by a new
     * press at its ends by the grid rule; {@link Direction#LEFT} and {@link Direction#RIGHT} leave it in its row.
     */
    @Test
    void testList()
    {
        final ListBox list = new ListBox("list", new Rows(3), 10);
        page.add(list);
        page.add(new Button("right", "R"));
        page.add(new Button("below", "B"));
        page.grid(0, 0, 2, 60, 30, 0);
        screen.open(page);

        assertEquals("list", focusAfter(Direction.DOWN, Direction.DOWN));
        assertEquals(2, list.getSelected());
        assertEquals("below", focusAfter(Direction.DOWN));
        assertEquals("list", focusAfter(Direction.UP));
        assertEquals(2, list.getSelected());
        assertEquals("list", focusAfter(Direction.UP, Direction.UP));
        assertEquals(0, list.getSelected());
        assertEquals("below", focusAfter(Direction.UP));
        assertEquals("list", focusAfter(Direction.DOWN));
        assertEquals("right", focusAfter(Direction.RIGHT));
        assertEquals("list", focusAfter(Direction.LEFT));
        assertEquals(0, list.getSelected());
    }

    /**
     * Placing the page in a column or a row ends the grid: the axis rule comes back, and a direction across the axis
     * changes a value again.
     */
    @Test
    void testColumnEndsGrid()
    {
        final Toggle toggle = new Toggle("toggle", "T", "OFF", "ON");
        page.add(toggle);
        page.add(new Button("ok", "OK"));
        page.grid(0, 0, 2, 64, 10, 0);
        screen.open(page);

        page.column(0, 0, 64, 10, 0);

        assertEquals(0, page.getColumns());
        assertEquals("toggle", focusAfter(Direction.RIGHT));
        assertTrue(toggle.isOn());
        assertEquals("ok", focusAfter(Direction.DOWN));

        page.grid(0, 0, 2, 64, 10, 0);

        assertEquals("toggle", focusAfter(Direction.RIGHT));

        page.row(0, 0, 64, 10, 0);

        assertEquals(0, page.getColumns());
        assertEquals("toggle", focusAfter(Direction.RIGHT));
        assertFalse(toggle.isOn());
    }

    /**
     * Columns or a cell size below {@code 1}, a negative spacing and a slider too narrow, even hidden, are refused,
     * nothing changed.
     */
    @Test
    void testRefused()
    {
        final Button button = new Button("a", "A");
        page.add(button);
        final Slider slider = new Slider("slider", "S", 0, 100);
        page.add(slider);
        slider.setVisible(false);

        assertThrows(IllegalArgumentException.class, () -> page.grid(0, 0, 0, CELL, CELL, 0));
        assertThrows(IllegalArgumentException.class, () -> page.grid(0, 0, 1, 0, CELL, 0));
        assertThrows(IllegalArgumentException.class, () -> page.grid(0, 0, 1, CELL, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> page.grid(0, 0, 1, CELL, CELL, -1));
        assertThrows(IllegalArgumentException.class, () -> page.grid(LEFT, TOP, 1, CELL, CELL, 0));

        assertEquals(0, page.getColumns());
        assertEquals(0, button.getX());
        assertEquals(1, button.getWidth());
    }

    /**
     * Moving the focus of a grid in every direction allocates nothing: at least one allocation per step would be at
     * least 16 bytes per step.
     */
    @Test
    void testNoAllocation()
    {
        grid(NINE);
        get("e").setVisible(false);
        screen.setListener(null);
        final Direction[] directions = Direction.values();
        final int[] result = new int[1];
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < STEPS; i++)
            {
                final Direction direction = directions[i / 2 % directions.length];
                input.setHeld(direction, i % 2 == 0);
                page.setWrap(i % 64 < 32);
                screen.update(input, STEP);
                result[0] += page.getFocus().getId().length();
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(result[0] > 0);
    }
}
