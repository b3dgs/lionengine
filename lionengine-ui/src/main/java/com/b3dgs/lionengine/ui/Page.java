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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Widgets of one screen in order, with an axis or a grid, a wrap flag, links and one focused widget (REQ-UI-002,
 * REQ-UI-008, ADR-0198 decisions 3, 8 and 10, ADR-0201, ADR-0207, ADR-0276, ADR-0281, ADR-0467).
 *
 * <p>
 * A page belongs to the {@link UiScreen} given at its creation: {@link #add(Widget)} refuses an id that a widget of
 * any page of that screen already has, so that every refusal happens while the game builds its menus. The widgets
 * keep the order of their addition, until {@link #clear()} removes them all. Their rectangles are set by the game, or
 * placed one under the other by {@link #column(int, int, int, int, int)}, side by side by {@link #row(int, int, int,
 * int, int)}, or in the cells of a grid by {@link #grid(int, int, int, int, int, int)}; {@link #layout()} places them
 * again after a change.
 * </p>
 *
 * <p>
 * Focus: one focused widget, the first focusable one ({@link Widget#isFocusable()}) each time the screen opens the
 * page, none while the page has no focusable widget (a direction then does nothing). Along the axis ({@link
 * Axis#VERTICAL} by default: {@link Direction#UP} and {@link Direction#DOWN}; {@link Axis#HORIZONTAL}: {@link
 * Direction#LEFT} and {@link Direction#RIGHT}), a direction moves the focus to the previous or next focusable widget in
 * the order of the page, wrapping from one end to the other when the wrap flag is on (the default) and stopping at the
 * ends otherwise. A direction across the axis goes to the focused widget, which changes its value:
 * {@link Direction#LEFT} and {@link Direction#RIGHT} change a {@link Toggle}, a {@link Choice} or a {@link Slider}, so
 * that a value widget changes on a vertical page; {@link Direction#UP} and {@link Direction#DOWN} change none, and a
 * {@link Label} and a {@link Button} have no value. A link ({@link #link(Widget, Direction, Widget)}) overrides both
 * for its widget and direction, for grids and dialogs; a link whose target is not focusable moves nothing. A focused
 * widget made disabled or hidden passes the focus to the next focusable widget in the order of the page, from the end
 * back to the start, or to none, at the next update of the screen; a page without focus takes its first focusable
 * widget there. The game gives it with {@link #setFocus(Widget)}. The pointer gives the focus to the widget it presses,
 * and a hovering mouse to the widget it enters ({@link UiScreen}).
 * </p>
 *
 * <p>
 * Grid ({@link #grid(int, int, int, int, int, int)}, for a command panel): the widget of rank {@code i} in the order of
 * the page is in the cell of column {@code i % columns} and row {@code i / columns}, hidden or not, so that a hidden
 * widget keeps its cell (an empty slot). On a page placed in a grid, every direction moves the focus, from the cell of
 * the focused widget: {@link Direction#LEFT} and {@link Direction#RIGHT} to the nearest focusable widget of the same
 * row, {@link Direction#UP} and {@link Direction#DOWN} to the nearest of the same column, wrapping in the row or the
 * column when the wrap flag is on and stopping at its ends otherwise; the links override them as on any page. No
 * direction goes to a value widget, which changes by {@code confirm} and the pointer only; a {@link ListBox} keeps
 * {@link Direction#UP} and {@link Direction#DOWN} for its selection, and is left by them at its ends by the grid rule.
 * The axis is kept but not read while the page is a grid; placing the page by {@link #column(int, int, int, int, int)}
 * or {@link #row(int, int, int, int, int)} ends the grid.
 * </p>
 *
 * <p>
 * Shortcut codes ({@link Widget#setShortcut(int)}): two widgets of a page never have the same code, whatever their
 * state; a code of the input activates the enabled, visible widget of the top page that has it ({@link UiScreen}).
 * </p>
 *
 * <p>
 * Dialogs (ADR-0467): a page may have a frame ({@link #setFrame(int, int, int, int)}), drawn under its widgets in the
 * frame look of the {@link UiTheme}, and be an overlay ({@link #setOverlay(boolean)}): the page under it in the stack
 * is then still drawn, below it, while only the overlay hears the player.
 * </p>
 *
 * <p>
 * A page owns nothing. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class Page
{
    /** Name of a widget, for the messages. */
    private static final String NAME_WIDGET = "Widget";

    /**
     * Checks a spacing.
     *
     * @param spacing The spacing.
     * @throws IllegalArgumentException If the spacing is negative.
     */
    private static void checkSpacing(int spacing)
    {
        if (spacing < 0)
        {
            throw new IllegalArgumentException("Spacing negative: " + spacing);
        }
    }

    /**
     * Tells whether an index is in a list or the search wraps.
     *
     * @param index The index.
     * @param count The size of the list.
     * @param circular {@code true} if the search wraps.
     * @return {@code true} if the search may read the index.
     */
    private static boolean isReadable(int index, int count, boolean circular)
    {
        return circular || index >= 0 && index < count;
    }

    /** The screen of the page. */
    private final UiScreen screen;
    /** The widgets in order. */
    private final List<Widget> ordered = new ArrayList<>();
    /** Unmodifiable view of the widgets. */
    private final List<Widget> widgets = Collections.unmodifiableList(ordered);
    /** The axis. */
    private Axis axis = Axis.VERTICAL;
    /** The last placement, {@code null} for none. */
    private Placement placement;
    /** The left edge of the frame. */
    private int frameX;
    /** The top edge of the frame. */
    private int frameY;
    /** The width of the frame, {@code 0} for no frame. */
    private int frameWidth;
    /** The height of the frame, {@code 0} for no frame. */
    private int frameHeight;
    /** {@code true} if the page under this one stays drawn. */
    private boolean overlay;
    /** The columns of the grid, {@code 0} for a page not placed in a grid. */
    private int columns;
    /** {@code true} if the focus wraps at the ends. */
    private boolean wrap = true;
    /** The focused widget, {@code null} for none. */
    private Widget focus;

    /**
     * Creates an empty vertical page that wraps, of a screen.
     *
     * @param screen The screen the page belongs to (never {@code null}).
     * @throws IllegalArgumentException If the screen is {@code null}.
     */
    public Page(UiScreen screen)
    {
        super();

        Widget.checkNotNull(screen, "Screen");
        this.screen = screen;
    }

    /**
     * Returns the screen of the page.
     *
     * @return The screen the page belongs to.
     */
    public UiScreen getScreen()
    {
        return screen;
    }

    /**
     * Adds a widget after the others.
     *
     * @param widget The widget (never {@code null}, in no page yet, with an id that no widget of a page of the screen
     *            has; a {@link Button} or an {@link ImageButton} opening a page of the same screen; a shortcut code
     *            that no widget of the page has).
     * @throws IllegalArgumentException If the widget is {@code null}, already in a page, of a duplicate id, a button
     *             opening a page of another screen, of a shortcut code that another widget of the page has
     *             ({@link Widget#setShortcut(int)}), or a {@link Slider} placed before whose track would be narrower
     *             than {@code 1} pixel with the theme of the screen; nothing changes then.
     */
    public void add(Widget widget)
    {
        Widget.checkNotNull(widget, NAME_WIDGET);
        if (widget.getPage() != null)
        {
            throw new IllegalArgumentException("Widget already in a page: " + widget.getId());
        }
        final Page target = widget.target();
        if (target != null && target.getScreen() != screen)
        {
            throw new IllegalArgumentException("Button opens a page of another screen: " + widget.getId());
        }
        checkShortcut(widget, widget.getShortcut());
        if (widget.isPlaced())
        {
            widget.checkWidth(this, widget.getWidth());
        }
        screen.register(widget);
        widget.setPage(this);
        ordered.add(widget);
    }

    /**
     * Removes every widget, for a page rebuilt when its data changes: a list of mods, a shop (ADR-0467). Their ids and
     * their shortcut codes are free again, their links are removed, and each may be added to a page again. The axis,
     * the wrap flag and the last placement are kept, so that {@link #layout()} places the new widgets as the ones
     * before.
     *
     * @throws IllegalStateException If the page is in the stack of its screen: close it first; nothing changes then.
     */
    public void clear()
    {
        if (screen.isOpened(this))
        {
            throw new IllegalStateException("Page to clear is in the stack");
        }
        final int count = ordered.size();
        for (int i = 0; i < count; i++)
        {
            final Widget widget = ordered.get(i);
            screen.unregister(widget);
            widget.detach();
        }
        ordered.clear();
        focus = null;
    }

    /**
     * Returns the widgets.
     *
     * @return A live unmodifiable view of the widgets, in the order of their addition.
     */
    public List<Widget> getWidgets()
    {
        return widgets;
    }

    /**
     * Returns the axis.
     *
     * @return The axis, {@link Axis#VERTICAL} by default.
     */
    public Axis getAxis()
    {
        return axis;
    }

    /**
     * Sets the axis.
     *
     * @param axis The axis (never {@code null}).
     * @throws IllegalArgumentException If the axis is {@code null}.
     */
    public void setAxis(Axis axis)
    {
        Widget.checkNotNull(axis, "Axis");
        this.axis = axis;
    }

    /**
     * Tells whether the focus wraps from one end of the page to the other.
     *
     * @return {@code true} if it wraps, the default.
     */
    public boolean isWrap()
    {
        return wrap;
    }

    /**
     * Sets whether the focus wraps from one end of the page to the other.
     *
     * @param wrap {@code true} to wrap, {@code false} to stop at the ends.
     */
    public void setWrap(boolean wrap)
    {
        this.wrap = wrap;
    }

    /**
     * Sets the frame of the page, drawn under its widgets and over the page under an overlay: the panel of a dialog,
     * the background of a list of options. The pointer over it is over the interface ({@link UiScreen}).
     *
     * @param x The left edge, in pixels of the logical frame relative to the viewport.
     * @param y The top edge, in pixels of the logical frame relative to the viewport, Y down.
     * @param width The width, in pixels (at least {@code 1}).
     * @param height The height, in pixels (at least {@code 1}).
     * @throws IllegalArgumentException If a size is below {@code 1}; nothing changes then.
     */
    public void setFrame(int x, int y, int width, int height)
    {
        Widget.checkSize(width, height);
        frameX = x;
        frameY = y;
        frameWidth = width;
        frameHeight = height;
    }

    /**
     * Removes the frame of the page: a page has none by default.
     */
    public void removeFrame()
    {
        frameWidth = 0;
        frameHeight = 0;
    }

    /**
     * Tells whether the page under this one in the stack is drawn below it.
     *
     * @return {@code true} for an overlay, {@code false} by default.
     */
    public boolean isOverlay()
    {
        return overlay;
    }

    /**
     * Sets whether the page is an overlay, a dialog over the page that opened it: the page under it in the stack is
     * drawn first, two layers below, without focus nor press, and is not updated.
     *
     * @param overlay {@code true} for an overlay, {@code false} to draw this page alone.
     */
    public void setOverlay(boolean overlay)
    {
        this.overlay = overlay;
    }

    /**
     * Draws the frame of the page, if any.
     *
     * @param canvas The canvas.
     */
    void drawFrame(WidgetCanvas canvas)
    {
        canvas.drawFrame(frameX, frameY, frameWidth, frameHeight);
    }

    /**
     * Tells whether a point lies in the frame of the page.
     *
     * @param px The horizontal position, in pixels of the logical frame.
     * @param py The vertical position, in pixels of the logical frame, Y down.
     * @return {@code true} if the page has a frame that holds it, the left and top edges in, the others out.
     */
    boolean isInFrame(double px, double py)
    {
        final double x = px - frameX;
        final double y = py - frameY;
        final boolean horizontal = x >= 0.0 && x < frameWidth;
        return horizontal && y >= 0.0 && y < frameHeight;
    }

    /**
     * Links a widget to another for a direction: the focus goes from the widget to the target in that direction, in
     * place of the axis rule; it moves nothing while the target is not focusable. A new link replaces the previous one.
     *
     * @param widget The widget the focus leaves (never {@code null}, of this page).
     * @param direction The direction (never {@code null}).
     * @param target The widget the focus goes to (never {@code null}, of this page).
     * @throws IllegalArgumentException If an argument is {@code null} or a widget is not of this page; nothing changes
     *             then.
     */
    public void link(Widget widget, Direction direction, Widget target)
    {
        Widget.checkNotNull(widget, NAME_WIDGET);
        Widget.checkNotNull(direction, "Direction");
        Widget.checkNotNull(target, "Target");
        if (widget.getPage() != this || target.getPage() != this)
        {
            throw new IllegalArgumentException("Link to a widget of another page: "
                                               + widget.getId()
                                               + " to "
                                               + target.getId());
        }
        widget.setLink(direction, target);
    }

    /**
     * Places the visible widgets one under the other, in order, each {@code rowHeight + spacing} pixels under the
     * previous one plus its own gap ({@link Widget#setGapBefore(int)}, not read for the first one), of size
     * {@code width} by {@code rowHeight}. A hidden widget keeps its rectangle and takes no row; {@link #layout()} gives
     * it one after showing it. Ends the grid of a page placed in a grid: the focus follows the axis again.
     *
     * @param x The left edge of the widgets, in pixels of the logical frame.
     * @param y The top edge of the first visible widget, in pixels of the logical frame, Y down.
     * @param width The width of each widget, in pixels (at least {@code 1}).
     * @param rowHeight The height of each widget, in pixels (at least {@code 1}).
     * @param spacing The space between two widgets, in pixels (at least {@code 0}).
     * @throws IllegalArgumentException If a size is below {@code 1}, the spacing negative, or the track of a visible
     *             {@link Slider} narrower than {@code 1} pixel at that width; nothing changes then.
     */
    public void column(int x, int y, int width, int rowHeight, int spacing)
    {
        line(new Placement(PlacementKind.COLUMN, x, y, width, rowHeight, spacing));
    }

    /**
     * Places the visible widgets side by side, in order, each {@code columnWidth + spacing} pixels right of the
     * previous one plus its own gap ({@link Widget#setGapBefore(int)}, not read for the first one), of size
     * {@code columnWidth} by {@code height}. A hidden widget keeps its rectangle and takes no column; {@link #layout()}
     * gives it one after showing it. Ends the grid of a page placed in a grid: the focus follows the axis again.
     *
     * @param x The left edge of the first visible widget, in pixels of the logical frame.
     * @param y The top edge of the widgets, in pixels of the logical frame, Y down.
     * @param columnWidth The width of each widget, in pixels (at least {@code 1}).
     * @param height The height of each widget, in pixels (at least {@code 1}).
     * @param spacing The space between two widgets, in pixels (at least {@code 0}).
     * @throws IllegalArgumentException If a size is below {@code 1}, the spacing negative, or the track of a visible
     *             {@link Slider} narrower than {@code 1} pixel at that width; nothing changes then.
     */
    public void row(int x, int y, int columnWidth, int height, int spacing)
    {
        line(new Placement(PlacementKind.ROW, x, y, columnWidth, height, spacing));
    }

    /**
     * Places the widgets again as the last {@link #column(int, int, int, int, int)},
     * {@link #row(int, int, int, int, int)} or {@link #grid(int, int, int, int, int, int)} did, with the widgets the
     * page has and shows now: after a widget was shown, hidden, added, or given another gap (ADR-0467). Does nothing on
     * a page not placed so yet.
     *
     * @throws IllegalArgumentException If the track of a {@link Slider} to place is narrower than {@code 1} pixel at
     *             the width of the placement; nothing changes then.
     */
    public void layout()
    {
        final Placement last = placement;
        if (last != null)
        {
            if (last.kind() == PlacementKind.GRID)
            {
                grid(last.x(), last.y(), columns, last.width(), last.height(), last.spacing());
            }
            else
            {
                line(last);
            }
        }
    }

    /**
     * Places the visible widgets in a line, and keeps the placement.
     *
     * @param next The placement, a column or a row.
     * @throws IllegalArgumentException If a value is invalid, or a visible widget cannot be drawn at the width; nothing
     *             changes then.
     */
    private void line(Placement next)
    {
        Widget.checkSize(next.width(), next.height());
        checkSpacing(next.spacing());
        checkWidths(next.width());
        placement = next;
        columns = 0;
        int left = next.x();
        int top = next.y();
        boolean first = true;
        final int count = ordered.size();
        for (int i = 0; i < count; i++)
        {
            final Widget widget = ordered.get(i);
            if (widget.isVisible())
            {
                final int gap = first ? 0 : widget.getGapBefore();
                first = false;
                if (next.kind() == PlacementKind.COLUMN)
                {
                    top += gap;
                    widget.setBounds(left, top, next.width(), next.height());
                    top += next.height() + next.spacing();
                }
                else
                {
                    left += gap;
                    widget.setBounds(left, top, next.width(), next.height());
                    left += next.width() + next.spacing();
                }
            }
        }
    }

    /**
     * Places every widget in the cells of a grid and moves the focus of the page in two dimensions (the class
     * documentation): the widget of rank {@code i} in the order of the page, hidden or not, at
     * {@code (x + (i % columns) * (cellWidth + spacing), y + (i / columns) * (cellHeight + spacing))}, of size
     * {@code cellWidth} by {@code cellHeight}. A hidden widget keeps its cell, empty while it is hidden. A widget added
     * later has the cell of its rank for the focus, and its rectangle once the page is placed again
     * ({@link #layout()}). The gaps of the widgets are not read.
     *
     * @param x The left edge of the first column, in pixels of the logical frame.
     * @param y The top edge of the first row, in pixels of the logical frame, Y down.
     * @param columns The number of columns (at least {@code 1}).
     * @param cellWidth The width of each widget, in pixels (at least {@code 1}).
     * @param cellHeight The height of each widget, in pixels (at least {@code 1}).
     * @param spacing The space between two columns and between two rows, in pixels (at least {@code 0}).
     * @throws IllegalArgumentException If the columns or a size are below {@code 1}, the spacing negative, or the track
     *             of a {@link Slider}, hidden or not, narrower than {@code 1} pixel at that width; nothing changes
     *             then.
     */
    public void grid(int x, int y, int columns, int cellWidth, int cellHeight, int spacing)
    {
        if (columns < 1)
        {
            throw new IllegalArgumentException("Columns below 1: " + columns);
        }
        Widget.checkSize(cellWidth, cellHeight);
        checkSpacing(spacing);
        final int count = ordered.size();
        for (int i = 0; i < count; i++)
        {
            ordered.get(i).checkWidth(this, cellWidth);
        }
        this.columns = columns;
        placement = new Placement(PlacementKind.GRID, x, y, cellWidth, cellHeight, spacing);
        for (int i = 0; i < count; i++)
        {
            final int left = x + i % columns * (cellWidth + spacing);
            final int top = y + i / columns * (cellHeight + spacing);
            ordered.get(i).setBounds(left, top, cellWidth, cellHeight);
        }
    }

    /**
     * Returns the columns of the grid of the page.
     *
     * @return The columns given to {@link #grid(int, int, int, int, int, int)}, {@code 0} for a page not placed in a
     *         grid (the default, and after {@link #column(int, int, int, int, int)} or
     *         {@link #row(int, int, int, int, int)}).
     */
    public int getColumns()
    {
        return columns;
    }

    /**
     * Returns the focused widget.
     *
     * @return The widget, {@code null} for none: before the page is first opened, or while it has no focusable widget.
     */
    public Widget getFocus()
    {
        return focus;
    }

    /**
     * Gives the focus to the first focusable widget, or to none, when the page is opened.
     */
    void focusFirst()
    {
        focus = search(-1, 1, false);
    }

    /**
     * Gives the focus to a widget of the page, without telling the listener: the option a menu starts on (ADR-0467). To
     * call after the opening of the page, which gives the focus to its first focusable widget; for a page opened by a
     * button, from {@link UiListener#onActivated(Widget)}.
     *
     * @param widget The widget (never {@code null}, of this page); a disabled or hidden one passes the focus on to the
     *            next focusable widget, as when a focused widget becomes so.
     * @throws IllegalArgumentException If the widget is {@code null} or not of this page; nothing changes then.
     */
    public void setFocus(Widget widget)
    {
        Widget.checkNotNull(widget, NAME_WIDGET);
        if (widget.getPage() != this)
        {
            throw new IllegalArgumentException("Focus to a widget of another page: " + widget.getId());
        }
        focus = widget;
        validateFocus();
    }

    /**
     * Returns the widget a shortcut code activates.
     *
     * @param code The code, not {@link Widget#NO_SHORTCUT}.
     * @return The enabled, visible widget of the page that has the code, {@code null} for none.
     */
    Widget getShortcutWidget(int code)
    {
        Widget found = null;
        final int count = ordered.size();
        for (int i = 0; i < count && found == null; i++)
        {
            final Widget widget = ordered.get(i);
            if (widget.getShortcut() == code && widget.isEnabled() && widget.isVisible())
            {
                found = widget;
            }
        }
        return found;
    }

    /**
     * Checks that no other widget of the page has a shortcut code.
     *
     * @param widget The widget given the code.
     * @param code The code, {@link Widget#NO_SHORTCUT} for none, which every widget may have.
     * @throws IllegalArgumentException If another widget of the page has the code.
     */
    void checkShortcut(Widget widget, int code)
    {
        if (code != Widget.NO_SHORTCUT)
        {
            final int count = ordered.size();
            for (int i = 0; i < count; i++)
            {
                final Widget other = ordered.get(i);
                if (other != widget && other.getShortcut() == code)
                {
                    throw new IllegalArgumentException("Duplicate shortcut " + code + ": " + widget.getId());
                }
            }
        }
    }

    /**
     * Returns the visible widget under a point: the last one in the order of the page, drawn last, when several
     * overlap.
     *
     * @param px The horizontal position, in pixels of the logical frame.
     * @param py The vertical position, in pixels of the logical frame, Y down.
     * @return The widget, {@code null} for none.
     */
    Widget getWidgetAt(double px, double py)
    {
        Widget found = null;
        for (int i = ordered.size() - 1; i >= 0 && found == null; i--)
        {
            final Widget widget = ordered.get(i);
            if (widget.isVisible() && widget.contains(px, py))
            {
                found = widget;
            }
        }
        return found;
    }

    /**
     * Gives the focus back to the widget that opened the page above, when that page closes; passes it on if that widget
     * is no longer focusable.
     *
     * @param opener The widget that opened the page above.
     */
    void restoreFocus(Widget opener)
    {
        focus = opener;
        validateFocus();
    }

    /**
     * Passes the focus on from a widget that is no longer focusable, and gives it to the first focusable widget when
     * the page has none.
     */
    void validateFocus()
    {
        if (focus == null)
        {
            focusFirst();
        }
        else if (!focus.isFocusable())
        {
            focus = search(indexOf(focus), 1, true);
        }
    }

    /**
     * Tells whether a direction is across the axis: {@link Direction#LEFT} and {@link Direction#RIGHT} on a
     * {@link Axis#VERTICAL} page, {@link Direction#UP} and {@link Direction#DOWN} on a {@link Axis#HORIZONTAL} one;
     * none on a page placed in a grid, where every direction moves the focus.
     *
     * @param direction The direction.
     * @return {@code true} if across the axis.
     */
    boolean isAcross(Direction direction)
    {
        return columns == 0 && getDelta(direction) == 0;
    }

    /**
     * Checks the width of each visible widget before a page places them.
     *
     * @param width The width given to each.
     * @throws IllegalArgumentException If a widget cannot be drawn at that width.
     */
    private void checkWidths(int width)
    {
        final int count = ordered.size();
        for (int i = 0; i < count; i++)
        {
            final Widget widget = ordered.get(i);
            if (widget.isVisible())
            {
                widget.checkWidth(this, width);
            }
        }
    }

    /**
     * Moves the focus in a direction: the link of the focused widget for that direction, else along the axis.
     *
     * @param direction The direction.
     * @return {@code true} if the focus moved to another widget.
     */
    boolean move(Direction direction)
    {
        final Widget next = findNext(direction);
        final boolean moved = next != null && next != focus;
        if (moved)
        {
            focus = next;
        }
        return moved;
    }

    /**
     * Returns the widget the focus goes to in a direction.
     *
     * @param direction The direction.
     * @return The target of the link of the focused widget if it is focusable, else the previous or next focusable
     *         widget along the axis or in the row or column of a grid; {@code null} for none (no focus, a link to a
     *         widget that is not focusable, a direction across the axis, or an end of a page that does not wrap).
     */
    private Widget findNext(Direction direction)
    {
        Widget next = null;
        if (focus != null)
        {
            final Widget link = focus.getLink(direction);
            if (link == null)
            {
                next = searchFrom(indexOf(focus), direction);
            }
            else if (link.isFocusable())
            {
                next = link;
            }
        }
        return next;
    }

    /**
     * Searches the focusable widget a direction reaches from a widget without link for it.
     *
     * @param index The index of the widget.
     * @param direction The direction.
     * @return The previous or next focusable widget along the axis, or the nearest of the row or column of a grid;
     *         {@code null} for none.
     */
    private Widget searchFrom(int index, Direction direction)
    {
        final Widget found;
        if (columns > 0)
        {
            found = searchGrid(index, direction);
        }
        else
        {
            final int delta = getDelta(direction);
            if (delta == 0)
            {
                found = null;
            }
            else
            {
                found = search(index, delta, wrap);
            }
        }
        return found;
    }

    /**
     * Searches the nearest focusable widget of the row or the column of a widget of a grid, in a direction.
     *
     * @param index The index of the widget.
     * @param direction The direction.
     * @return The widget, {@code null} for none.
     */
    private Widget searchGrid(int index, Direction direction)
    {
        final int count = ordered.size();
        final int row = index / columns;
        final int column = index % columns;
        final Widget found;
        final int horizontal = getDelta(direction, Direction.LEFT, Direction.RIGHT);
        if (horizontal == 0)
        {
            final int rows = (count - column + columns - 1) / columns;
            final int vertical = getDelta(direction, Direction.UP, Direction.DOWN);
            found = searchLine(column, columns, rows, row, vertical, wrap);
        }
        else
        {
            final int first = row * columns;
            found = searchLine(first, 1, Math.min(columns, count - first), column, horizontal, wrap);
        }
        return found;
    }

    /**
     * Returns the step of a direction in the order of the page.
     *
     * @param direction The direction.
     * @return {@code -1} for the previous widget, {@code 1} for the next one, {@code 0} across the axis.
     */
    private int getDelta(Direction direction)
    {
        final int delta;
        if (axis == Axis.VERTICAL)
        {
            delta = getDelta(direction, Direction.UP, Direction.DOWN);
        }
        else
        {
            delta = getDelta(direction, Direction.LEFT, Direction.RIGHT);
        }
        return delta;
    }

    /**
     * Returns the step of a direction for an axis.
     *
     * @param direction The direction.
     * @param previous The direction of the previous widget.
     * @param next The direction of the next widget.
     * @return {@code -1} for the previous widget, {@code 1} for the next one, {@code 0} for another direction.
     */
    private static int getDelta(Direction direction, Direction previous, Direction next)
    {
        int delta = 0;
        if (direction == previous)
        {
            delta = -1;
        }
        else if (direction == next)
        {
            delta = 1;
        }
        return delta;
    }

    /**
     * Searches the first focusable widget from an index, excluded, by steps.
     *
     * @param start The index to start from, excluded.
     * @param delta The step, {@code -1} or {@code 1}.
     * @param circular {@code true} to wrap from one end to the other, reading every other widget once.
     * @return The widget, {@code null} if none.
     */
    private Widget search(int start, int delta, boolean circular)
    {
        return searchLine(0, 1, ordered.size(), start, delta, circular);
    }

    /**
     * Searches the first focusable widget of a line of the page (all of it, a row or a column of a grid) from a
     * position, excluded, by steps.
     *
     * @param first The index of the widget at position {@code 0} of the line.
     * @param stride The difference of index between two positions of the line: {@code 1} in a row, the columns in a
     *            column.
     * @param length The number of positions of the line.
     * @param start The position to start from, excluded.
     * @param delta The step, {@code -1} or {@code 1}.
     * @param circular {@code true} to wrap from one end of the line to the other, reading every other position once.
     * @return The widget, {@code null} if none.
     */
    private Widget searchLine(int first, int stride, int length, int start, int delta, boolean circular)
    {
        Widget found = null;
        int position = start + delta;
        int remaining = length;
        if (circular)
        {
            remaining--;
        }
        while (found == null && remaining > 0 && isReadable(position, length, circular))
        {
            final Widget widget = ordered.get(first + Math.floorMod(position, length) * stride);
            if (widget.isFocusable())
            {
                found = widget;
            }
            position += delta;
            remaining--;
        }
        return found;
    }

    /**
     * Returns the index of a widget of the page.
     *
     * @param widget The widget.
     * @return The index, {@code -1} if not in the page.
     */
    private int indexOf(Widget widget)
    {
        int index = -1;
        final int count = ordered.size();
        for (int i = 0; i < count && index < 0; i++)
        {
            if (ordered.get(i) == widget)
            {
                index = i;
            }
        }
        return index;
    }

    /**
     * The axis of a page: the directions that move the focus from widget to widget.
     *
     * @since 11.0.0
     */
    public enum Axis
    {
        /** Widgets one under the other: {@link Direction#UP} and {@link Direction#DOWN} move the focus. */
        VERTICAL,
        /** Widgets side by side: {@link Direction#LEFT} and {@link Direction#RIGHT} move the focus. */
        HORIZONTAL
    }

    /**
     * How the widgets of a page were placed.
     */
    private enum PlacementKind
    {
        /** One under the other. */
        COLUMN,
        /** Side by side. */
        ROW,
        /** In the cells of a grid, of the columns of the page. */
        GRID
    }

    /**
     * The last placement of the widgets, to do it again.
     *
     * @param kind How they were placed.
     * @param x The left edge of the first widget.
     * @param y The top edge of the first widget.
     * @param width The width of each widget.
     * @param height The height of each widget.
     * @param spacing The space between two widgets.
     */
    private record Placement(PlacementKind kind, int x, int y, int width, int height, int spacing)
    {
        // The values of a call
    }
}
