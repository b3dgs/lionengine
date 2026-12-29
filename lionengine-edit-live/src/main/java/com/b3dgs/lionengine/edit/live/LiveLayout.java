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

import java.util.List;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.ui.Label;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.Widget;

/**
 * The places of the interface of the in-game editor in the frame of the game (ADR-0354, ADR-0478): the controls bar at
 * the top left corner, its line of the last refusal below it, then the panel of the inspector down to the bottom of
 * the frame. In the page mode the bar and its line may be at the bottom of the frame instead (ADR-0595).
 *
 * <p>
 * The buttons of the bar are in one row, {@link LiveEditor#BUTTON_WIDTH} pixels wide, in a frame wide enough for all
 * of them; otherwise in two rows, narrower when half of them are still wider than the frame. The rows are
 * {@link LiveEditor#MOUSE_ROW} or {@link LiveEditor#TOUCH_ROW} pixels high, lower only in a frame that could not hold
 * the bar, its line and the {@value #MIN_ROWS} rows of the shortest page; the panel is {@link LiveEditor#PANEL_WIDTH}
 * pixels wide, or as wide as a narrower frame. Immutable.
 * </p>
 */
final class LiveLayout
{
    /** The fewest rows of a page: its first row, a row and the button of the next rows. */
    static final int MIN_ROWS = 3;

    /**
     * Computes the width of a line of buttons.
     *
     * @param buttons The number of buttons.
     * @param width The width of a button, in pixels.
     * @return The width, the spaces between the buttons included, in pixels.
     */
    private static int lineOf(int buttons, int width)
    {
        return buttons * (width + LiveEditor.SPACING) - LiveEditor.SPACING;
    }

    /** {@code true} on touch. */
    private final boolean touch;
    /** The width of the frame, in pixels. */
    private final int width;
    /** The height of the frame, in pixels. */
    private final int height;
    /** The height of a row, in pixels. */
    private final int row;
    /** The number of buttons in a row of the bar. */
    private final int columns;
    /** The width of a button of the bar, in pixels. */
    private final int buttonWidth;
    /** The rows of the bar and of its line, over the panel. */
    private final int header;
    /** The number of rows of a page. */
    private final int capacity;

    /**
     * Creates the layout of an interface.
     *
     * @param frontEnd The front-end of the device.
     * @param width The width of the frame, in pixels.
     * @param height The height of the frame, in pixels.
     * @param buttons The number of buttons of the bar.
     * @throws IllegalArgumentException If a dimension is below {@code 1}.
     */
    LiveLayout(LiveFrontEnd frontEnd, int width, int height, int buttons)
    {
        Checks.positive(width, height, "Frame size");
        touch = frontEnd == LiveFrontEnd.TOUCH;
        this.width = width;
        this.height = height;
        final int lines = lineOf(buttons, LiveEditor.BUTTON_WIDTH) <= width ? 1 : 2;
        columns = (buttons + lines - 1) / lines;
        header = lines + 1;
        final int room = (width + LiveEditor.SPACING) / columns - LiveEditor.SPACING;
        buttonWidth = Math.clamp(room, 1, LiveEditor.BUTTON_WIDTH);
        final int highest = height / (header + MIN_ROWS) - LiveEditor.SPACING;
        row = Math.clamp(highest, 1, touch ? LiveEditor.TOUCH_ROW : LiveEditor.MOUSE_ROW);
        capacity = Math.max(MIN_ROWS, height / getPitch() - header);
    }

    /**
     * Returns the distance between the tops of two rows.
     *
     * @return The height of a row and its space, in pixels.
     */
    private int getPitch()
    {
        return row + LiveEditor.SPACING;
    }

    /**
     * Places the buttons of the bar, then adds its line below them, as wide as them.
     *
     * @param page The page of the bar, holding its buttons.
     * @param status The line of the last refusal.
     */
    void placeBar(Page page, Label status)
    {
        page.grid(0, 0, columns, buttonWidth, row, LiveEditor.SPACING);
        status.setBounds(0, (header - 1) * getPitch(), lineOf(columns, buttonWidth), row);
        page.add(status);
    }

    /**
     * Moves the bar and its line up or down, together.
     *
     * @param page The page of the bar.
     * @param below {@code true} for the bottom of the frame, {@code false} for its top.
     */
    void moveBar(Page page, boolean below)
    {
        final List<Widget> widgets = page.getWidgets();
        final int top = below ? getBottom() : 0;
        final int move = top - widgets.get(0).getY();
        for (int i = 0; i < widgets.size(); i++)
        {
            final Widget widget = widgets.get(i);
            widget.setBounds(widget.getX(), widget.getY() + move, widget.getWidth(), widget.getHeight());
        }
    }

    /**
     * Returns the height of the bar and its line, with the space around them.
     *
     * @return The height of their background, in pixels.
     */
    int getBarHeight()
    {
        return header * getPitch();
    }

    /**
     * Returns the top of a bar at the bottom of the frame.
     *
     * @return The vertical position of its buttons, in pixels, {@code 0} at least.
     */
    int getBottom()
    {
        return Math.max(0, height - getBarHeight() + LiveEditor.SPACING);
    }

    /**
     * Places the widgets of a page in the column of the panel.
     *
     * @param page The page.
     */
    void placePanel(Page page)
    {
        page.column(0, header * getPitch(), Math.min(LiveEditor.PANEL_WIDTH, width), row, LiveEditor.SPACING);
    }

    /**
     * Tells whether the interface is on touch.
     *
     * @return {@code true} on touch: the {@code basic} parameters only.
     */
    boolean isTouch()
    {
        return touch;
    }

    /**
     * Returns the width of the frame.
     *
     * @return The width of the background of the bar, in pixels.
     */
    int getWidth()
    {
        return width;
    }

    /**
     * Returns the number of rows of a page.
     *
     * @return The rows from the top of the panel to the bottom of the frame, at least {@value #MIN_ROWS}.
     */
    int getCapacity()
    {
        return capacity;
    }
}
