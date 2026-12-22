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

import com.b3dgs.lionengine.graphics.TextAlign;

/**
 * A scrolling list of rows of a fixed height, read from a {@link ListRows} source of the game, with one selected row
 * (REQ-UI-005, ADR-0198 decision 6, ADR-0216).
 *
 * <p>
 * Rows: the source gives their number and the text of each, written into a builder the list owns, so that nothing is
 * allocated. The list shows {@code floor(height / rowHeight)} rows from its first visible row, one under the other
 * from the top of its rectangle; a list lower than one row shows none. Scrolling is by whole rows only, so that no row
 * is clipped. The selection is one row, {@code -1} while the source is empty; it is the first row when the list is
 * created over rows or the source gets its first rows. The selection and the first visible row are brought back into
 * the source each time the list reads them (an update or a frame of its screen, {@link #getSelected()},
 * {@link #getFirstVisible()}, {@link #setSelected(int)}): the selection to the last row when rows were removed, the
 * first visible row so that the last row is at the bottom at most; none of these is told to the listener.
 * </p>
 *
 * <p>
 * Keys: while the list has the focus, {@link Direction#UP} and {@link Direction#DOWN} move the selection to the
 * previous or next row, whatever the axis of the page, without wrapping, and the first visible row follows the
 * selection so that it stays visible; each move tells the listener ({@link UiListener#onChanged(Widget)}). A held
 * direction repeats through the rows and stops at the first or last row; a new press of the direction at that end
 * leaves the list by the rule of the page: the link of the list for that direction, else the previous or next widget
 * along the axis, with the wrap of the page. An empty list is left at the first press. {@code confirm} activates the
 * selected row ({@link UiListener#onActivated(Widget)}, the game reading {@link #getSelected()}); nothing on an empty
 * list. {@link Direction#LEFT} and {@link Direction#RIGHT} move the focus on a horizontal page, and change nothing on a
 * vertical one.
 * </p>
 *
 * <p>
 * Pointer: a primary press on the list captures it (the rules of {@link UiScreen}) and records the row under the
 * pointer. A release over the same row, the pointer having moved {@value #DRAG_DISTANCE} pixels or less vertically
 * from the press, selects that row (told as a change when it was not selected) then activates it; a release over
 * another row, below the last row or off the list does nothing. Once the pointer has moved more than
 * {@value #DRAG_DISTANCE} pixels vertically from the press with the button held, the gesture is a drag until the
 * release: the rows follow the pointer by whole rows, the first visible row being the one at the press plus
 * {@code (int) ((pressY - pointerY) / rowHeight)} (one row per row height moved, toward zero), clamped; a drag
 * activates nothing, keeps the selection, which may leave the view until the next move by a key, and tells nothing. The
 * wheel over an enabled list ({@link UiInput#setScroll(int)}) scrolls its rows as a drag does, by the rows of the step,
 * clamped; it does nothing while a widget is pressed (ADR-0467).
 * </p>
 *
 * <p>
 * Drawing ({@link UiScreen#render(com.b3dgs.lionengine.render.CommandBuffer, int)}): the fill of the state of the list
 * over its rectangle, then, for each visible row, the selection color of the theme over the selected row
 * ({@link UiTheme#getSelectionColor()}) and the text of the row at the padding from the left edge, centered vertically
 * in the row; the selected row in the text color of the state of the list, the others in the normal text color, or the
 * disabled one for a disabled list. A scroll bar ({@link #setScrollBar(boolean)}, off by default) shows the place of
 * the rows shown while the source has more: at the right edge, over the fills, a track of the width of a knob of the
 * theme times the scale in the track color, and a knob in the knob color, as high as the share of the rows shown and at
 * least as high as wide. The label and the value text of a list are not drawn: the game may keep its own text there.
 * The list owns nothing but its builder; the source stays the game's. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class ListBox extends Widget
{
    /** Vertical distance the pointer moves beyond, from its press, to drag the rows, in pixels. */
    public static final int DRAG_DISTANCE = 4;

    /** Characters reserved in the builder of the rows: it grows once for a longer row. */
    private static final int TEXT_CAPACITY = 64;
    /** Empty label. */
    private static final String EMPTY = "";

    /** The source of the rows. */
    private final ListRows rows;
    /** The height of a row, in pixels. */
    private final int rowHeight;
    /** The builder the source writes the text of a row into. */
    private final StringBuilder text = new StringBuilder(TEXT_CAPACITY);
    /** The selected row, {@code -1} for none. */
    private int selected = -1;
    /** The first visible row. */
    private int first;
    /** The vertical position of the pointer at the press. */
    private double pressY;
    /** The row under the pointer at the press, {@code -1} for none. */
    private int pressRow = -1;
    /** The first visible row at the press. */
    private int pressFirst;
    /** {@code true} if the scroll bar is drawn while rows are out of view. */
    private boolean scrollBar;
    /** {@code true} once the pointer of the press moved beyond the drag distance. */
    private boolean dragging;

    /**
     * Creates an enabled, visible list with an empty label at {@code (0, 0)} of size {@code 1} by {@code 1}, to place
     * before it is drawn, selecting the first row of a source that has rows.
     *
     * @param id The id, unique in the screen (never {@code null}, not empty).
     * @param rows The source of the rows, read at each update and frame (never {@code null}).
     * @param rowHeight The height of a row, in pixels (at least {@code 1}).
     * @throws IllegalArgumentException If the id is {@code null} or empty, the source {@code null} or the row height
     *             below {@code 1}.
     */
    public ListBox(String id, ListRows rows, int rowHeight)
    {
        super(id, EMPTY);

        checkNotNull(rows, "Rows");
        if (rowHeight < 1)
        {
            throw new IllegalArgumentException("Row height below 1: " + rowHeight);
        }
        this.rows = rows;
        this.rowHeight = rowHeight;
        sync();
    }

    /**
     * Returns the source of the rows.
     *
     * @return The source given at creation.
     */
    public ListRows getRows()
    {
        return rows;
    }

    /**
     * Returns the height of a row.
     *
     * @return The height, in pixels, at least {@code 1}.
     */
    public int getRowHeight()
    {
        return rowHeight;
    }

    /**
     * Returns the number of rows the rectangle shows.
     *
     * @return {@code floor(height / rowHeight)}, {@code 0} for a list lower than one row.
     */
    public int getVisibleRows()
    {
        return getHeight() / rowHeight;
    }

    /**
     * Returns the selected row, brought back into the source first.
     *
     * @return The index of the selected row, {@code -1} while the source is empty.
     */
    public int getSelected()
    {
        sync();
        return selected;
    }

    /**
     * Returns the first visible row, brought back into the source first.
     *
     * @return The index of the row drawn at the top of the list, {@code 0} while the source is empty.
     */
    public int getFirstVisible()
    {
        sync();
        return first;
    }

    /**
     * Selects a row and scrolls so that it is visible; the listener is not told.
     *
     * @param index The index of the row, in {@code [0, size())} of the source.
     * @throws IllegalArgumentException If the index is out of the rows (every index of an empty source); nothing
     *             changes then.
     */
    public void setSelected(int index)
    {
        final int count = rows.size();
        if (index < 0 || index >= count)
        {
            throw new IllegalArgumentException("Row out of the list: " + index + " of " + count);
        }
        sync();
        selected = index;
        follow();
    }

    /**
     * Sets whether a scroll bar is drawn while the source has more rows than the list shows (ADR-0467). It shows the
     * place only: the rows scroll by a drag, the wheel and the keys.
     *
     * @param shown {@code true} to draw it, {@code false}, the default, for none.
     */
    public void setScrollBar(boolean shown)
    {
        scrollBar = shown;
    }

    /**
     * Tells whether a scroll bar is drawn while the source has more rows than the list shows.
     *
     * @return {@code true} if it is.
     */
    public boolean hasScrollBar()
    {
        return scrollBar;
    }

    /**
     * Returns the text of a row, written by the source into the builder of the list.
     *
     * @param index The index of the row, in the source.
     * @return The builder of the list, holding the text until the next call.
     */
    CharSequence getRowText(int index)
    {
        text.setLength(0);
        rows.get(index, text);
        return text;
    }

    /**
     * Returns the row under a vertical position.
     *
     * @param py The vertical position, in pixels of the logical frame, Y down.
     * @return The index of the visible row under it, {@code -1} above the list, below its last visible row or below the
     *         last row of the source.
     */
    int getRowAt(double py)
    {
        final double offset = py - getY();
        final int rank = (int) Math.floor(offset / rowHeight);
        final int index = first + rank;
        int row = -1;
        if (offset >= 0.0 && rank < getVisibleRows() && index < rows.size())
        {
            row = index;
        }
        return row;
    }

    @Override
    boolean canFocus()
    {
        return true;
    }

    @Override
    void activate(UiScreen screen)
    {
        sync();
        if (selected >= 0)
        {
            screen.activated(this);
        }
    }

    @Override
    boolean selects(Direction direction)
    {
        return direction == Direction.UP || direction == Direction.DOWN;
    }

    @Override
    boolean shift(Direction direction, boolean pressed)
    {
        sync();
        int next = selected;
        if (direction == Direction.UP && selected > 0)
        {
            next = selected - 1;
        }
        else if (direction == Direction.DOWN && selected >= 0 && selected < rows.size() - 1)
        {
            next = selected + 1;
        }
        return select(next);
    }

    @Override
    void pressAt(double px, double py)
    {
        sync();
        pressY = py;
        pressFirst = first;
        pressRow = getRowAt(py);
        dragging = false;
    }

    @Override
    boolean drag(double px, double py, UiTheme theme)
    {
        if (!dragging && Math.abs(py - pressY) > DRAG_DISTANCE)
        {
            dragging = true;
        }
        if (dragging)
        {
            sync();
            final int moved = (int) ((pressY - py) / rowHeight);
            first = Math.clamp((long) pressFirst + moved, 0, getMaxFirst(rows.size()));
        }
        return false;
    }

    @Override
    void scroll(int rowCount)
    {
        sync();
        first = Math.clamp((long) first + rowCount, 0, getMaxFirst(rows.size()));
    }

    @Override
    void releaseAt(UiScreen screen, double px, double py)
    {
        sync();
        final int row = getRowAt(py);
        if (!dragging && row >= 0 && row == pressRow)
        {
            if (select(row))
            {
                screen.changed(this);
            }
            screen.activated(this);
        }
    }

    @Override
    void draw(WidgetCanvas canvas, WidgetState state)
    {
        final UiTheme theme = canvas.getTheme();
        final int top = getFirstVisible();
        final int shown = Math.min(getVisibleRows(), rows.size() - top);
        final int left = getX() + theme.getPadding();
        WidgetState others = WidgetState.NORMAL;
        if (state == WidgetState.DISABLED)
        {
            others = state;
        }
        for (int rank = 0; rank < shown; rank++)
        {
            final int index = top + rank;
            final int rowTop = getY() + rank * rowHeight;
            int color = theme.getTextColor(others);
            if (index == selected)
            {
                canvas.fill(getX(), rowTop, getWidth(), rowHeight, theme.getSelectionColor());
                color = theme.getTextColor(state);
            }
            canvas.drawText(getRowText(index), left, canvas.getTextTop(rowTop, rowHeight), TextAlign.LEFT, color);
        }
        if (scrollBar)
        {
            drawScrollBar(canvas, theme);
        }
    }

    /**
     * Draws the scroll bar at the right edge while some rows are out of view: the track, then the knob at the place of
     * the rows shown.
     *
     * @param canvas The canvas.
     * @param theme The theme.
     */
    private void drawScrollBar(WidgetCanvas canvas, UiTheme theme)
    {
        final int count = rows.size();
        final int last = getMaxFirst(count);
        if (last > 0)
        {
            final int height = getHeight();
            final int width = theme.getKnobWidth() * theme.getScale();
            final int left = getX() + getWidth() - width;
            final int least = Math.min(width, height);
            final int share = (int) ((long) height * getShownRows() / count);
            final int knob = Math.max(least, share);
            final long place = (long) (height - knob) * first / last;
            canvas.fill(left, getY(), width, height, theme.getTrackColor());
            canvas.fill(left, getY() + (int) place, width, knob, theme.getKnobColor());
        }
    }

    /**
     * Brings the selection and the first visible row back into the source.
     */
    private void sync()
    {
        final int count = rows.size();
        if (count <= 0)
        {
            selected = -1;
            first = 0;
        }
        else
        {
            selected = Math.clamp(selected, 0, count - 1);
            first = Math.clamp(first, 0, getMaxFirst(count));
        }
    }

    /**
     * Returns the number of rows the scroll keeps in view: the visible rows, at least one.
     *
     * @return The number of rows, at least {@code 1}.
     */
    private int getShownRows()
    {
        return Math.max(1, getVisibleRows());
    }

    /**
     * Returns the last first visible row, the last row of the source being at the bottom.
     *
     * @param count The number of rows of the source.
     * @return The highest first visible row, at least {@code 0}.
     */
    private int getMaxFirst(int count)
    {
        return Math.max(0, count - getShownRows());
    }

    /**
     * Scrolls so that the selected row is visible.
     */
    private void follow()
    {
        final int shown = getShownRows();
        if (selected < first)
        {
            first = selected;
        }
        else if (selected >= first + shown)
        {
            first = selected - shown + 1;
        }
    }

    /**
     * Selects a row when it is not selected, and scrolls so that it is visible.
     *
     * @param next The row, at least {@code 0} when it differs from the selection.
     * @return {@code true} if the selection changed.
     */
    private boolean select(int next)
    {
        final boolean changed = next != selected;
        if (changed)
        {
            selected = next;
            follow();
        }
        return changed;
    }
}
