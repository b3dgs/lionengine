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
 * Widgets of one screen in order, with an axis, a wrap flag, links and one focused widget (REQ-UI-002, ADR-0198
 * decisions 3, 8 and 10, ADR-0201, ADR-0207, ADR-0276).
 *
 * <p>
 * A page belongs to the {@link UiScreen} given at its creation: {@link #add(Widget)} refuses an id that a widget of
 * any page of that screen already has, so that every refusal happens while the game builds its menus. The widgets
 * keep the order of their addition. Their rectangles are set by the game, or placed one under the other by
 * {@link #column(int, int, int, int, int)} or side by side by {@link #row(int, int, int, int, int)}.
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
 * widget there. The pointer gives the focus to the widget it presses, and a hovering mouse to the widget it enters
 * ({@link UiScreen}).
 * </p>
 *
 * <p>
 * Shortcut codes ({@link Widget#setShortcut(int)}): two widgets of a page never have the same code, whatever their
 * state; a code of the input activates the enabled, visible widget of the top page that has it ({@link UiScreen}).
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
     * Places the visible widgets one under the other, in order: the widget of rank {@code i} among them at
     * {@code (x, y + i * (rowHeight + spacing))}, of size {@code width} by {@code rowHeight}. A hidden widget keeps its
     * rectangle and takes no row; placing the page again after showing it gives it one.
     *
     * @param x The left edge of the widgets, in pixels of the logical frame.
     * @param y The top edge of the first widget, in pixels of the logical frame, Y down.
     * @param width The width of each widget, in pixels (at least {@code 1}).
     * @param rowHeight The height of each widget, in pixels (at least {@code 1}).
     * @param spacing The space between two widgets, in pixels (at least {@code 0}).
     * @throws IllegalArgumentException If a size is below {@code 1}, the spacing negative, or the track of a visible
     *             {@link Slider} narrower than {@code 1} pixel at that width; nothing changes then.
     */
    public void column(int x, int y, int width, int rowHeight, int spacing)
    {
        Widget.checkSize(width, rowHeight);
        checkSpacing(spacing);
        checkWidths(width);
        int top = y;
        final int count = ordered.size();
        for (int i = 0; i < count; i++)
        {
            final Widget widget = ordered.get(i);
            if (widget.isVisible())
            {
                widget.setBounds(x, top, width, rowHeight);
                top += rowHeight + spacing;
            }
        }
    }

    /**
     * Places the visible widgets side by side, in order: the widget of rank {@code i} among them at
     * {@code (x + i * (columnWidth + spacing), y)}, of size {@code columnWidth} by {@code height}. A hidden widget
     * keeps its rectangle and takes no column; placing the page again after showing it gives it one.
     *
     * @param x The left edge of the first widget, in pixels of the logical frame.
     * @param y The top edge of the widgets, in pixels of the logical frame, Y down.
     * @param columnWidth The width of each widget, in pixels (at least {@code 1}).
     * @param height The height of each widget, in pixels (at least {@code 1}).
     * @param spacing The space between two widgets, in pixels (at least {@code 0}).
     * @throws IllegalArgumentException If a size is below {@code 1}, the spacing negative, or the track of a visible
     *             {@link Slider} narrower than {@code 1} pixel at that width; nothing changes then.
     */
    public void row(int x, int y, int columnWidth, int height, int spacing)
    {
        Widget.checkSize(columnWidth, height);
        checkSpacing(spacing);
        checkWidths(columnWidth);
        int left = x;
        final int count = ordered.size();
        for (int i = 0; i < count; i++)
        {
            final Widget widget = ordered.get(i);
            if (widget.isVisible())
            {
                widget.setBounds(left, y, columnWidth, height);
                left += columnWidth + spacing;
            }
        }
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
     * Gives the focus to a widget of the page, by the pointer.
     *
     * @param widget The focusable widget.
     */
    void setFocus(Widget widget)
    {
        focus = widget;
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
     * {@link Axis#VERTICAL} page, {@link Direction#UP} and {@link Direction#DOWN} on a {@link Axis#HORIZONTAL} one.
     *
     * @param direction The direction.
     * @return {@code true} if across the axis.
     */
    boolean isAcross(Direction direction)
    {
        return getDelta(direction) == 0;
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
     *         widget along the axis; {@code null} for none (no focus, a link to a widget that is not focusable, a
     *         direction across the axis, or an end of a page that does not wrap).
     */
    private Widget findNext(Direction direction)
    {
        Widget next = null;
        if (focus != null)
        {
            final Widget link = focus.getLink(direction);
            final int delta = getDelta(direction);
            if (link == null && delta != 0)
            {
                next = search(indexOf(focus), delta, wrap);
            }
            else if (link != null && link.isFocusable())
            {
                next = link;
            }
        }
        return next;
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
        final int count = ordered.size();
        Widget found = null;
        int index = start + delta;
        int remaining = count;
        if (circular)
        {
            remaining--;
        }
        while (found == null && remaining > 0 && isReadable(index, count, circular))
        {
            final Widget widget = ordered.get(Math.floorMod(index, count));
            if (widget.isFocusable())
            {
                found = widget;
            }
            index += delta;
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
}
