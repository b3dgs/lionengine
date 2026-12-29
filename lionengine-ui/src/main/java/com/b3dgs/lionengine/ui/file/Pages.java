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
package com.b3dgs.lionengine.ui.file;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.Widget;

/**
 * The pages a {@link PagesDefinition} created on a screen, found by the ids of the file (REQ-UI-010, ADR-0594), which
 * follow a change of the file ({@link #follow(PagesDefinition)}, ADR-0595).
 *
 * <p>
 * They are pages and widgets as those made in code: the game opens them on their screen, sets their values and their
 * actions, and may add, change or clear them; a change of a page made after is not followed here. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class Pages
{
    /** The pages by id. */
    private final Map<String, Page> pagesById;
    /** The widgets by id. */
    private final Map<String, Widget> widgets;
    /** Applies a new content. */
    private final PagesUpdate update;
    /** The content they have. */
    private PagesDefinition current;

    /**
     * Creates the pages.
     *
     * @param pages The pages by id, in the order of the file; copied.
     * @param widgets The widgets by id, in the order of the file; copied.
     * @param definition The file they were created from.
     * @param content What the game gave to the widgets.
     */
    Pages(Map<String, Page> pages, Map<String, Widget> widgets, PagesDefinition definition, PagesContent content)
    {
        super();
        pagesById = Collections.unmodifiableMap(new LinkedHashMap<>(pages));
        this.widgets = Collections.unmodifiableMap(new LinkedHashMap<>(widgets));
        current = definition;
        update = new PagesUpdate(this, content);
    }

    /**
     * Returns the ids of the pages.
     *
     * @return The ids, in the order of the file (unmodifiable).
     */
    public Set<String> getPageIds()
    {
        return pagesById.keySet();
    }

    /**
     * Returns a page.
     *
     * @param id The id of the page in the file (never {@code null}).
     * @return The page.
     * @throws IllegalArgumentException If the id is {@code null} or of no page of the file.
     */
    public Page getPage(String id)
    {
        return find(pagesById, id, "Page");
    }

    /**
     * Returns a widget of a type.
     *
     * @param <T> The type of the widget.
     * @param id The id of the widget in the file (never {@code null}).
     * @param type The type of the widget (never {@code null}), {@link Widget} for any.
     * @return The widget.
     * @throws IllegalArgumentException If an argument is {@code null}, the id is of no widget of the file, or the
     *             widget is of another type.
     */
    public <T extends Widget> T getWidget(String id, Class<T> type)
    {
        Checks.notNull(type, "Type");
        final Widget widget = find(widgets, id, "Widget");
        if (!type.isInstance(widget))
        {
            throw new IllegalArgumentException("Widget " + id + " is a " + widget.getClass().getSimpleName());
        }
        return type.cast(widget);
    }

    /**
     * Gives these pages a new content of their file, on the same pages and the same widgets: the pages opened stay
     * opened, the focus and the values of the widgets stay (ADR-0595). For a menu laid out while the game runs.
     *
     * <p>
     * Followed: the axis, the wrap, the overlay, the frame and the placing of a page; the bounds, the space before, the
     * label and the tooltip of a widget. Only what differs from the content before is set: a label the
     * game changed stays until the file gives another. Being enabled and visible is the first state of a widget: a
     * change of it is not applied. A page or a widget added, removed, moved in the order or of another kind, other
     * links, another shortcut, or a page that begins or ceases to place its widgets need the menu to be created again.
     * </p>
     *
     * @param definition The new content (never {@code null}).
     * @throws IllegalArgumentException If the definition is {@code null}, needs the menu to be created again, has a
     *             text that is not in the strings, or a widget too narrow for the theme; nothing is changed then.
     */
    public void follow(PagesDefinition definition)
    {
        Checks.notNull(definition, "Definition");
        update.apply(current, definition);
        current = definition;
    }

    /**
     * Finds an element.
     *
     * @param <T> The type of the elements.
     * @param elements The elements by id.
     * @param id The id.
     * @param name What the element is, for the message.
     * @return The element.
     * @throws IllegalArgumentException If the id is {@code null} or of no element.
     */
    private static <T> T find(Map<String, T> elements, String id, String name)
    {
        Checks.notNull(id, "Id");
        final T element = elements.get(id);
        if (element == null)
        {
            throw new IllegalArgumentException(name + " not in the file: " + id);
        }
        return element;
    }
}
