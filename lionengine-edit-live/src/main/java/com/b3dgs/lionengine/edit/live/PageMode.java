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

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.page.PageArea;
import com.b3dgs.lionengine.edit.page.PageEdits;
import com.b3dgs.lionengine.edit.page.PageHandle;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.ui.Direction;
import com.b3dgs.lionengine.ui.ListBox;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.UiInput;
import com.b3dgs.lionengine.ui.Widget;
import com.b3dgs.lionengine.ui.file.Pages;

/**
 * The page mode of the interface of the in-game editor: the widgets of the interface page the game shows are selected,
 * moved and resized where they are drawn (ADR-0595, in-game-editor.md).
 *
 * <p>
 * Active when the game set its pages on its {@link LiveObjects} before opening the interface, in the development
 * profile only, while one of them is the page open on its screen. The rectangle dragged is posted once, at the release;
 * a direction moves the selected widget by one pixel. The widget itself moves when the game follows the file
 * ({@link PagesReloader}). Runtime thread only; allocates only while a drag moves and when the selection changes.
 * </p>
 */
final class PageMode
{
    /** Side of the square drawn on a handle, in pixels. */
    static final int HANDLE_SIZE = 3;
    /** Distance at which an edge is held with a mouse, in pixels. */
    private static final double MOUSE_REACH = 3.0;
    /** Distance at which an edge is held on touch, in pixels. */
    private static final double TOUCH_REACH = 8.0;
    /** Positions of the handles on an axis: the first edge, the middle, the second edge. */
    private static final int STOPS = 3;
    /** Member of the pages of a file. */
    private static final String PAGE_LIST = "pages";
    /** Member of the widgets of a page. */
    private static final String WIDGET_LIST = "widgets";
    /** Separator of the texts of the selection. */
    private static final String SPACE = " ";

    /**
     * Returns the rectangle of a widget.
     *
     * @param widget The widget.
     * @return Its rectangle.
     */
    private static PageArea areaOf(Widget widget)
    {
        return new PageArea(widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight());
    }

    /**
     * Tells whether a rectangle is the one of a widget.
     *
     * @param area The rectangle.
     * @param widget The widget.
     * @return {@code true} if they are the same.
     */
    private static boolean isAreaOf(PageArea area, Widget widget)
    {
        final boolean placed = area.x() == widget.getX() && area.y() == widget.getY();
        return placed && area.width() == widget.getWidth() && area.height() == widget.getHeight();
    }

    /**
     * Finds an element by its id.
     *
     * @param parent The object that holds the list.
     * @param name The name of the list.
     * @param id The id.
     * @return Its index.
     * @throws IllegalArgumentException If the list has no such element.
     */
    private static int find(JsonObject parent, String name, String id)
    {
        final JsonValue list = parent.get(name);
        final int count = list == null ? 0 : list.asArray().size();
        for (int i = 0; i < count; i++)
        {
            final JsonValue other = list.asArray().get(i).asObject().get("id");
            if (other != null && id.equals(other.asString()))
            {
                return i;
            }
        }
        throw new IllegalArgumentException("Not in the file any more: " + id);
    }

    /** The editor. */
    private final LiveEditor editor;
    /** The key of the pages, {@code null} when the mode is off. */
    private final ResourceKey key;
    /** The ids of the pages. */
    private final String[] ids;
    /** The pages. */
    private final Page[] pages;
    /** The distance at which an edge is held, in pixels. */
    private final double reach;
    /** The places of the interface. */
    private final LiveLayout layout;
    /** The index of the page shown by the game, {@code -1} if it shows none of them. */
    private int open = -1;
    /** The selected widget, {@code null} if none. */
    private Widget selected;
    /** The rectangle outlined, {@code null} without selection. */
    private PageArea area;
    /** The rectangle of the widget at the press. */
    private PageArea start;
    /** What the press holds, {@code null} when nothing is pressed. */
    private PageHandle handle;
    /** The horizontal position of the press, in pixels. */
    private double pressX;
    /** The vertical position of the press, in pixels. */
    private double pressY;
    /** The horizontal position of the last drag, in pixels. */
    private double lastX;
    /** The vertical position of the last drag, in pixels. */
    private double lastY;
    /** {@code true} once the press moved beyond the drag distance. */
    private boolean dragging;
    /** The direction held, {@code null} if none. */
    private Direction held;
    /** {@code true} if the last change was a move by a direction of the same widget. */
    private boolean nudged;
    /** {@code true} if the controls bar is to be at the bottom of the frame. */
    private boolean below;
    /** The text of the selection. */
    private String text = "";

    /**
     * Creates the mode, on when the game set its pages and the editor is not the one of a player.
     *
     * @param editor The editor.
     * @param objects What the game exposes, with its pages.
     * @param layout The places of the interface.
     */
    PageMode(LiveEditor editor, LiveObjects objects, LiveLayout layout)
    {
        super();
        this.editor = editor;
        this.layout = layout;
        final Pages source = editor.getChanges().getPlayer() == null ? objects.getPages() : null;
        key = source == null ? null : objects.getPagesKey();
        ids = source == null ? new String[0] : source.getPageIds().toArray(new String[0]);
        pages = new Page[ids.length];
        for (int i = 0; i < ids.length; i++)
        {
            pages[i] = source.getPage(ids[i]);
        }
        reach = layout.isTouch() ? TOUCH_REACH : MOUSE_REACH;
    }

    /**
     * Follows the page the game shows and the input of a step, before a press is given to {@link #press}.
     *
     * @param input The input of the step.
     * @param free {@code true} if the inspector shows nothing, so that the directions and the buttons are not its own.
     */
    void update(UiInput input, boolean free)
    {
        open = findOpen();
        if (selected != null && !isShown(selected))
        {
            clear();
        }
        final boolean moved = dragging;
        drag(input);
        if (free && open >= 0 && handle == null)
        {
            command(input);
        }
        follow(moved);
        if (!input.isPrimaryHeld())
        {
            below = free && open >= 0 && cover(0) > cover(layout.getBottom());
        }
    }

    /**
     * Outlines the selected widget where it is, but during a drag and at its release: the menu follows the change
     * at the next turn.
     *
     * @param moved {@code true} if the outline was dragged before this step.
     */
    private void follow(boolean moved)
    {
        if (selected != null && !dragging && !moved && !isAreaOf(area, selected))
        {
            outline(areaOf(selected));
        }
    }

    /**
     * Finds the page the game shows.
     *
     * @return Its index, {@code -1} if none.
     */
    private int findOpen()
    {
        int found = -1;
        for (int i = 0; i < pages.length; i++)
        {
            if (pages[i].getScreen().getPage() == pages[i])
            {
                found = i;
            }
        }
        return found;
    }

    /**
     * Tells whether the game shows a widget.
     *
     * @param widget The widget.
     * @return {@code true} if it is visible on the page open.
     */
    private boolean isShown(Widget widget)
    {
        return open >= 0 && widget.getPage() == pages[open] && widget.isVisible();
    }

    /**
     * Counts the widgets the controls bar hides at a place, the selected one more than all the others.
     *
     * @param top The top of the bar, in pixels.
     * @return The count.
     */
    private int cover(int top)
    {
        final List<Widget> widgets = pages[open].getWidgets();
        final int bottom = top + layout.getBarHeight();
        int count = 0;
        for (int i = 0; i < widgets.size(); i++)
        {
            final Widget widget = widgets.get(i);
            if (widget.isVisible() && widget.getY() < bottom && widget.getY() + widget.getHeight() > top)
            {
                count += widget == selected ? widgets.size() : 1;
            }
        }
        return count;
    }

    /**
     * Tells whether the menu open is mirrored: its places in the file are then on the other side of the frame.
     *
     * @return {@code true} if it is.
     */
    private boolean isMirrored()
    {
        return open >= 0 && pages[open].getScreen().isMirrored();
    }

    /**
     * Turns a position of the pointer from the frame to the page open.
     *
     * @param px The horizontal position in the frame, in pixels.
     * @return The position in the page, just below the mirrored one, so that the first pixel of a widget is in it.
     */
    private double turnX(double px)
    {
        double x = px;
        if (isMirrored())
        {
            x = Math.nextDown(pages[open].getScreen().mirrorX(0, 0) - px);
        }
        return x;
    }

    /**
     * Takes a press that no screen took: holds the selected widget, or selects the one under the pointer.
     *
     * @param px The horizontal position of the pointer, in pixels.
     * @param y The vertical position of the pointer, in pixels.
     * @return {@code true} if a widget is held; the selection is cleared otherwise.
     */
    boolean press(double px, double y)
    {
        if (open >= 0)
        {
            final double x = turnX(px);
            handle = selected == null ? null : PageHandle.find(area, x, y, reach);
            if (handle == null)
            {
                select(pick(x, y));
                handle = selected == null ? null : PageHandle.find(area, x, y, reach);
            }
            start = area;
            pressX = x;
            pressY = y;
            lastX = x;
            lastY = y;
        }
        return handle != null;
    }

    /**
     * Finds the widget under the pointer.
     *
     * @param x The horizontal position, in pixels.
     * @param y The vertical position, in pixels.
     * @return The last visible widget of the page that holds it, {@code null} if none.
     */
    private Widget pick(double x, double y)
    {
        final List<Widget> widgets = pages[open].getWidgets();
        Widget found = null;
        for (int i = 0; i < widgets.size(); i++)
        {
            final Widget widget = widgets.get(i);
            final boolean across = x >= widget.getX() && x < widget.getX() + widget.getWidth();
            if (across && y >= widget.getY() && y < widget.getY() + widget.getHeight() && widget.isVisible())
            {
                found = widget;
            }
        }
        return found;
    }

    /**
     * Follows the pointer of a press: the outline once beyond the drag distance, the change at the release.
     *
     * @param input The input of the step.
     */
    private void drag(UiInput input)
    {
        if (handle != null)
        {
            final double x = turnX(input.getPointerX());
            final double y = input.getPointerY();
            if (Double.compare(x, lastX) != 0 || Double.compare(y, lastY) != 0)
            {
                drag(x, y);
            }
            if (!input.isPrimaryHeld())
            {
                release();
            }
        }
    }

    /**
     * Moves the outline with the pointer.
     *
     * @param x The horizontal position of the pointer, in pixels.
     * @param y The vertical position of the pointer, in pixels.
     */
    private void drag(double x, double y)
    {
        lastX = x;
        lastY = y;
        final double distance = Math.max(Math.abs(x - pressX), Math.abs(y - pressY));
        dragging = dragging || distance > ListBox.DRAG_DISTANCE;
        if (dragging)
        {
            final PageArea moved = start.drag(handle, x - pressX, y - pressY, 1);
            if (!moved.equals(area))
            {
                outline(moved);
            }
        }
    }

    /**
     * Ends the press: a drag posts the new rectangle.
     */
    private void release()
    {
        if (dragging && !area.equals(start))
        {
            place(start, area, false);
        }
        handle = null;
        dragging = false;
    }

    /**
     * Applies the buttons and the directions: the next widget, no selection, or the selected widget moved by a pixel.
     *
     * @param input The input of the step.
     */
    private void command(UiInput input)
    {
        final Direction before = held;
        held = null;
        for (int i = 0; i < LiveInterface.DIRECTIONS.size(); i++)
        {
            if (input.isHeld(LiveInterface.DIRECTIONS.get(i)))
            {
                held = LiveInterface.DIRECTIONS.get(i);
            }
        }
        if (input.isConfirmPressed())
        {
            select(next());
        }
        else if (input.isBackPressed())
        {
            clear();
        }
        else if (selected != null && held != null && held != before)
        {
            nudge();
        }
    }

    /**
     * Moves the selected widget by a pixel in the direction held.
     */
    private void nudge()
    {
        final PageArea from = areaOf(selected);
        final int across = towards(Direction.RIGHT) - towards(Direction.LEFT);
        final int x = from.x() + (isMirrored() ? -across : across);
        final int y = from.y() + towards(Direction.DOWN) - towards(Direction.UP);
        place(from, new PageArea(x, y, from.width(), from.height()), nudged);
        nudged = true;
    }

    /**
     * Tells whether a direction is the one held.
     *
     * @param direction The direction.
     * @return {@code 1} if it is, {@code 0} otherwise.
     */
    private int towards(Direction direction)
    {
        return held == direction ? 1 : 0;
    }

    /**
     * Finds the visible widget after the selected one, the first one after the last.
     *
     * @return The widget, {@code null} if the page shows none.
     */
    private Widget next()
    {
        final List<Widget> widgets = pages[open].getWidgets();
        final int count = widgets.size();
        final int from = selected == null ? -1 : widgets.indexOf(selected);
        Widget found = null;
        for (int i = 1; found == null && i <= count; i++)
        {
            final Widget widget = widgets.get((from + i) % count);
            if (widget.isVisible())
            {
                found = widget;
            }
        }
        return found;
    }

    /**
     * Selects a widget.
     *
     * @param widget The widget, {@code null} for none.
     */
    private void select(Widget widget)
    {
        clear();
        if (widget != null)
        {
            selected = widget;
            outline(areaOf(widget));
        }
    }

    /**
     * Clears the selection and the press.
     */
    void clear()
    {
        selected = null;
        area = null;
        handle = null;
        dragging = false;
        nudged = false;
        text = "";
    }

    /**
     * Sets the rectangle outlined and its text.
     *
     * @param next The rectangle.
     */
    private void outline(PageArea next)
    {
        area = next;
        text = selected.getId() + SPACE + next.x() + "," + next.y() + SPACE + next.width() + "X" + next.height();
    }

    /**
     * Posts a new rectangle of the selected widget.
     *
     * @param from Its rectangle.
     * @param to The new one.
     * @param merge {@code true} to make one undo step with the change before.
     */
    private void place(PageArea from, PageArea to, boolean merge)
    {
        nudged = false;
        try
        {
            final EditDocument document = editor.getDocument(key);
            final JsonObject root = document.getRoot();
            final int page = find(root, PAGE_LIST, ids[open]);
            final JsonArray list = root.get(PAGE_LIST).asArray();
            final int widget = find(list.get(page).asObject(), WIDGET_LIST, selected.getId());
            editor.post(key, PageEdits.of(document, page).place(widget, from, to), merge);
        }
        catch (final DefinitionException | ResourceException | IllegalArgumentException exception)
        {
            editor.report(key, exception);
        }
    }

    /**
     * Outlines the selected widget with its handles. Allocates nothing.
     *
     * @param commands The command buffer of the frame.
     * @param shapes The shapes of the outline, with their layer.
     */
    void draw(CommandBuffer commands, Shapes shapes)
    {
        if (area != null)
        {
            final int left = selected.getPage().getScreen().mirrorX(area.x(), area.width());
            shapes.color(ObjectPicker.OUTLINE);
            shapes.rectangle(commands, (float) left, (float) area.y(), (float) area.width(), (float) area.height());
            final int right = area.width() - HANDLE_SIZE;
            final int bottom = area.height() - HANDLE_SIZE;
            for (int i = 0; i < STOPS * STOPS; i++)
            {
                if (i != STOPS + 1)
                {
                    final int x = left + right * (i % STOPS) / 2;
                    final int y = area.y() + bottom * (i / STOPS) / 2;
                    shapes.fillRectangle(commands, (float) x, (float) y, HANDLE_SIZE, HANDLE_SIZE);
                }
            }
        }
    }

    /**
     * Returns the file of the selected widget.
     *
     * @return The key of the pages, {@code null} if no widget is selected.
     */
    ResourceKey getShown()
    {
        return selected == null ? null : key;
    }

    /**
     * Returns the text of the selection.
     *
     * @return The id and the rectangle of the selected widget, empty if none; the same instance until it changes.
     */
    String getText()
    {
        return text;
    }

    /**
     * Tells where the controls bar hides less.
     *
     * @return {@code true} for the bottom of the frame.
     */
    boolean isBarBelow()
    {
        return below;
    }
}
