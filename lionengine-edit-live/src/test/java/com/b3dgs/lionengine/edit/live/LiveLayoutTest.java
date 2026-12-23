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
package com.b3dgs.lionengine.edit.live;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.Widget;

/**
 * Tests of the interface of the in-game editor in frames of several sizes (EDIT-8, ADR-0478): in a frame of 640 by 360
 * the look of ADR-0354; in a narrower one the buttons in two rows, in a lower one fewer rows in a page, every widget
 * inside the frame and reached by the pointer; in a larger one more rows in a page.
 */
final class LiveLayoutTest
{
    /** Width of a small frame. */
    private static final int SMALL_WIDTH = 320;
    /** Height of a small frame. */
    private static final int SMALL_HEIGHT = 180;
    /** Index of the undo button. */
    private static final int UNDO = 5;
    /** Index of the close button. */
    private static final int CLOSE = 8;
    /** Index of the status line of the development profile. */
    private static final int STATUS = 9;
    /** Width of the nine buttons in one row. */
    private static final int ONE_ROW = 592;
    /** Index of the layer of the interface. */
    private static final int LAYER = 20;

    /** The editor and its interface. */
    private final EditorFixture fixture = new EditorFixture();

    /**
     * Closes the editor.
     */
    @AfterEach
    void tearDown()
    {
        fixture.close();
    }

    /**
     * Returns the widgets of the bar.
     *
     * @return The buttons, then the status line.
     */
    private List<Widget> bar()
    {
        return fixture.editor.getInterface().getControls().getPage().getWidgets();
    }

    /**
     * Clicks the center of a widget.
     *
     * @param widget The widget.
     */
    private void click(Widget widget)
    {
        fixture.click(widget.getX() + widget.getWidth() / 2.0, widget.getY() + widget.getHeight() / 2.0);
    }

    /**
     * Checks the rectangle of a widget.
     *
     * @param widget The widget.
     * @param expected The expected left and top edges, width and height.
     */
    private static void assertBounds(Widget widget, int... expected)
    {
        assertEquals(expected[0], widget.getX(), widget.getId());
        assertEquals(expected[1], widget.getY(), widget.getId());
        assertEquals(expected[2], widget.getWidth(), widget.getId());
        assertEquals(expected[3], widget.getHeight(), widget.getId());
    }

    /**
     * Checks that the widgets of the top page of a screen are inside a frame, one below another or side by side.
     *
     * @param screen The screen.
     * @param width The width of the frame.
     * @param height The height of the frame.
     */
    private static void assertInside(UiScreen screen, int width, int height)
    {
        final List<Widget> widgets = screen.getPage().getWidgets();
        assertFalse(widgets.isEmpty());
        for (int i = 0; i < widgets.size(); i++)
        {
            final Widget widget = widgets.get(i);
            final int right = widget.getX() + widget.getWidth();
            final int bottom = widget.getY() + widget.getHeight();
            assertTrue(widget.getX() >= 0 && right <= width, widget.getId());
            assertTrue(widget.getY() >= 0 && bottom <= height, widget.getId());
            if (i + 1 < widgets.size())
            {
                final Widget next = widgets.get(i + 1);
                assertTrue(next.getX() >= right || next.getY() >= bottom, next.getId());
            }
        }
    }

    /**
     * In a frame of 640 by 360, the look of ADR-0354: nine buttons of 64 pixels in a row, the line of the refusal as
     * wide below, a page of 18 rows with a mouse and 8 on touch.
     */
    @Test
    void testReferenceFrame()
    {
        fixture.open(LiveFrontEnd.MOUSE);

        assertBounds(bar().get(0), 0, 0, 64, 16);
        assertBounds(bar().get(CLOSE), 528, 0, 64, 16);
        assertBounds(bar().get(STATUS), 0, 18, ONE_ROW, 16);
        assertEquals(18, new LiveLayout(LiveFrontEnd.MOUSE, 640, 360, ControlsBar.BUTTONS).getCapacity());
        assertEquals(8, new LiveLayout(LiveFrontEnd.TOUCH, 640, 360, ControlsBar.BUTTONS).getCapacity());
    }

    /**
     * Regression: in a frame of 320 by 180, the buttons from UNDO on were outside the screen. They are in two rows
     * inside it, the close button is reached by the pointer, and every page is inside the frame below the bar, the
     * next rows opened by its last row.
     */
    @Test
    void testSmallFrame()
    {
        fixture.open(LiveFrontEnd.MOUSE, SMALL_WIDTH, SMALL_HEIGHT);

        assertInside(fixture.editor.getInterface().getControls(), SMALL_WIDTH, SMALL_HEIGHT);
        assertBounds(bar().get(UNDO), 0, 18, 62, 16);
        assertBounds(bar().get(STATUS), 0, 36, 318, 16);
        fixture.objects.addEffect(LiveTesting.DUST, 7L, 1.0, 5.0);
        fixture.click(fixture.screenX(1.0), fixture.screenY(5.0));
        assertEquals(LiveTesting.DUST, fixture.editor.getShownFile());
        final List<Widget> first = fixture.widgets();
        assertEquals(7, first.size());
        assertEquals(54, first.get(0).getY());
        assertInside(fixture.panel(), SMALL_WIDTH, SMALL_HEIGHT);
        click(first.get(6));
        assertEquals(PageBuilder.BACK, fixture.widgets().get(0).getLabel().toString());
        assertInside(fixture.panel(), SMALL_WIDTH, SMALL_HEIGHT);

        fixture.commands.clear();
        fixture.editor.render(fixture.commands, fixture.getView(), LAYER);
        final RenderCommand command = new RenderCommand();
        fixture.commands.readEntry(0, command);
        assertEquals(SMALL_WIDTH, command.getScaleX());
        assertEquals(54.0F, command.getScaleY());
        click(bar().get(CLOSE));
        assertFalse(fixture.editor.isInterfaceOpen());
    }

    /**
     * On touch in a frame of 320 by 180, which cannot hold two rows of buttons, the line and three rows of 32 pixels,
     * the rows are lower, so that the last row of a page, which opens the next ones, stays inside the frame.
     */
    @Test
    void testSmallTouchFrame()
    {
        fixture.open(LiveFrontEnd.TOUCH, SMALL_WIDTH, SMALL_HEIGHT);
        fixture.objects.addEffect(LiveTesting.DUST, 7L, 1.0, 5.0);
        fixture.tap(fixture.screenX(1.0), fixture.screenY(5.0));

        assertInside(fixture.editor.getInterface().getControls(), SMALL_WIDTH, SMALL_HEIGHT);
        final List<Widget> widgets = fixture.widgets();
        assertEquals(LiveLayout.MIN_ROWS, widgets.size());
        assertEquals(PageBuilder.MORE, widgets.get(2).getLabel().toString());
        assertEquals(28, widgets.get(2).getHeight());
        assertInside(fixture.panel(), SMALL_WIDTH, SMALL_HEIGHT);
    }

    /**
     * In a larger frame, a page holds more rows and the background of the bar is as wide as the frame.
     */
    @Test
    void testLargeFrame()
    {
        fixture.open(LiveFrontEnd.MOUSE, 1280, 720);
        fixture.click(fixture.screenX(5.0), fixture.screenY(1.0));

        assertEquals(LiveTesting.DUST, fixture.editor.getShownFile());
        assertTrue(fixture.widgets().size() > 18);
        assertInside(fixture.panel(), 1280, 720);
        fixture.editor.render(fixture.commands, fixture.getView(), LAYER);
        final RenderCommand command = new RenderCommand();
        fixture.commands.readEntry(0, command);
        assertEquals(1280.0F, command.getScaleX());
    }

    /**
     * The buttons go to two rows only when one row is wider than the frame; a panel is not wider than its frame; a
     * size below 1 is refused before anything opens.
     */
    @Test
    void testLimits()
    {
        assertEquals(18, new LiveLayout(LiveFrontEnd.MOUSE, ONE_ROW, 360, ControlsBar.BUTTONS).getCapacity());
        assertEquals(17, new LiveLayout(LiveFrontEnd.MOUSE, ONE_ROW - 1, 360, ControlsBar.BUTTONS).getCapacity());
        assertEquals(17, new LiveLayout(LiveFrontEnd.MOUSE, 160, 360, PlayerBar.BUTTONS).getCapacity());
        assertEquals(LiveLayout.MIN_ROWS,
                     new LiveLayout(LiveFrontEnd.TOUCH, 1, 1, ControlsBar.BUTTONS).getCapacity());

        assertThrows(IllegalArgumentException.class, () -> fixture.open(LiveFrontEnd.MOUSE, 0, SMALL_HEIGHT));
        assertThrows(IllegalArgumentException.class, () -> fixture.open(LiveFrontEnd.MOUSE, SMALL_WIDTH, 0));
        assertFalse(fixture.editor.isInterfaceOpen());
        assertFalse(fixture.editor.isPaused());

        fixture.open(LiveFrontEnd.MOUSE, 240, 160);
        fixture.objects.addObject(EditorFixture.ALL, 8L, -5.0, 3.0, 1.0, 1.0);
        fixture.click(fixture.screenX(-5.0), fixture.screenY(3.0));
        assertEquals(EditorFixture.ALL, fixture.editor.getShownFile());
        assertInside(fixture.panel(), 240, 160);
        assertInside(fixture.editor.getInterface().getControls(), 240, 160);
    }
}
