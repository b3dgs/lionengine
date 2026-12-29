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

import java.util.LinkedHashMap;
import java.util.Map;

import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.Widget;

/**
 * Creates the pages of a file on a screen: every page first, so that a button may open any of them, then their widgets.
 */
final class PagesBuilder
{
    /** What the game gives. */
    private final PagesContent content;
    /** The pages by id, in the order of the file. */
    private final Map<String, Page> pages = new LinkedHashMap<>();
    /** The widgets by id, in the order of the file. */
    private final Map<String, Widget> widgets = new LinkedHashMap<>();

    /**
     * Creates a builder.
     *
     * @param content What the game gives.
     */
    PagesBuilder(PagesContent content)
    {
        super();
        this.content = content;
    }

    /**
     * Creates the pages.
     *
     * @param screen The screen of the pages.
     * @param definition The pages of the file.
     * @return The pages.
     * @throws IllegalArgumentException If the game does not give what a widget needs, a widget has an id already on
     *             the screen, or one is too narrow for the theme; no widget is left on the screen then.
     */
    Pages create(UiScreen screen, PagesDefinition definition)
    {
        for (final String id : definition.getPageIds())
        {
            pages.put(id, new Page(screen));
        }
        try
        {
            for (int i = 0; i < pages.size(); i++)
            {
                final PageEntry entry = definition.getEntry(i);
                entry.fill(pages.get(entry.id()), this);
            }
        }
        catch (final IllegalArgumentException exception)
        {
            pages.values().forEach(Page::clear);
            throw exception;
        }
        return new Pages(pages, widgets, definition, content);
    }

    /**
     * Returns what the game gives.
     *
     * @return The content.
     */
    PagesContent getContent()
    {
        return content;
    }

    /**
     * Returns a page.
     *
     * @param id The id of the page, {@code null} for none.
     * @return The page, {@code null} for none.
     */
    Page getPage(String id)
    {
        return pages.get(id);
    }

    /**
     * Returns a widget created.
     *
     * @param id The id of the widget.
     * @return The widget.
     */
    Widget getWidget(String id)
    {
        return widgets.get(id);
    }

    /**
     * Adds a widget created.
     *
     * @param widget The widget.
     */
    void add(Widget widget)
    {
        widgets.put(widget.getId(), widget);
    }
}
