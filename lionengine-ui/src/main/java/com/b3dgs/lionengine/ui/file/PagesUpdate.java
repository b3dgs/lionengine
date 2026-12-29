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

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.Widget;

/**
 * Gives pages already created what a new content of their file changes in place: the frame, the focus and the placing
 * of a page, the bounds, the space and the texts of a widget (ADR-0595). Only what differs from the
 * content before is set, so that what the game changed since is kept.
 */
final class PagesUpdate
{
    /** The members of a widget that change in place, or that only tell its first state. */
    private static final Set<String> FOLLOWED = Set.of(WidgetSchema.LABEL.getName(),
                                                       WidgetSchema.TOOLTIP.getName(),
                                                       WidgetSchema.BOUNDS.getName(),
                                                       WidgetSchema.GAP.getName(),
                                                       WidgetSchema.ENABLED.getName(),
                                                       WidgetSchema.VISIBLE.getName());

    /**
     * Checks that the new content has the same pages and the same widgets.
     *
     * @param before The content of the pages.
     * @param after The new content.
     * @throws IllegalArgumentException If the pages must be created again.
     */
    private static void check(PagesDefinition before, PagesDefinition after)
    {
        if (!before.getPageIds().equals(after.getPageIds()))
        {
            throw new IllegalArgumentException("Pages added, removed or moved: the menu must be created again");
        }
        for (int i = 0; i < before.getPageIds().size(); i++)
        {
            final boolean placed = before.getEntry(i).layout() == null;
            final boolean same = placed == (after.getEntry(i).layout() == null);
            if (!same || !describe(before.getWidgets(i)).equals(describe(after.getWidgets(i))))
            {
                throw new IllegalArgumentException("Widgets or arrangement changed, the menu must be created again: "
                                                   + before.getPageIds().get(i));
            }
        }
    }

    /**
     * Writes what cannot change in place in the widgets of a page: their ids, their kinds, their shortcuts
     * and their links.
     *
     * @param widgets The widgets of the file, {@code null} for none.
     * @return The text.
     */
    private static String describe(JsonArray widgets)
    {
        final JsonWriter writer = JsonWriter.compact();
        writer.beginArray();
        for (int i = 0; i < (widgets == null ? 0 : widgets.size()); i++)
        {
            final JsonObject widget = widgets.get(i).asObject();
            writer.beginObject();
            for (int j = 0; j < widget.size(); j++)
            {
                if (!FOLLOWED.contains(widget.getKey(j)))
                {
                    writer.name(widget.getKey(j)).value(widget.getValue(j));
                }
            }
            writer.endObject();
        }
        return new String(writer.endArray().toBytes(), StandardCharsets.UTF_8);
    }

    /** The pages. */
    private final Pages pages;
    /** What the game gave to the widgets. */
    private final PagesContent content;

    /**
     * Creates an update.
     *
     * @param pages The pages.
     * @param content What the game gave to the widgets.
     */
    PagesUpdate(Pages pages, PagesContent content)
    {
        super();
        this.pages = pages;
        this.content = content;
    }

    /**
     * Applies a new content.
     *
     * @param before The content of the pages.
     * @param after The new content.
     * @throws IllegalArgumentException If the pages must be created again, a text is not in the strings, or a widget is
     *             too narrow for the theme; nothing is changed then.
     */
    void apply(PagesDefinition before, PagesDefinition after)
    {
        check(before, after);
        checkTexts(after);
        final int count = after.getPageIds().size();
        try
        {
            for (int i = 0; i < count; i++)
            {
                place(before.getEntry(i), after.getEntry(i));
            }
        }
        catch (final IllegalArgumentException exception)
        {
            for (int i = 0; i < count; i++)
            {
                place(after.getEntry(i), before.getEntry(i));
            }
            throw exception;
        }
        for (int i = 0; i < count; i++)
        {
            describe(before.getEntry(i), after.getEntry(i));
        }
    }

    /**
     * Checks that every text is given.
     *
     * @param after The new content.
     * @throws IllegalArgumentException If the strings do not have one.
     */
    private void checkTexts(PagesDefinition after)
    {
        for (int i = 0; i < after.getPageIds().size(); i++)
        {
            for (final WidgetEntry entry : after.getEntry(i).widgets())
            {
                content.toText(entry.label());
                content.toText(entry.tooltip());
            }
        }
    }

    /**
     * Places the widgets of a page.
     *
     * @param before The page as it is.
     * @param after The page to have.
     * @throws IllegalArgumentException If a widget is too narrow for the theme.
     */
    private void place(PageEntry before, PageEntry after)
    {
        boolean moved = !Objects.equals(before.layout(), after.layout());
        for (int i = 0; i < after.widgets().size(); i++)
        {
            final WidgetEntry old = before.widgets().get(i);
            final WidgetEntry entry = after.widgets().get(i);
            final PageBox bounds = entry.bounds();
            final Widget widget = pages.getWidget(entry.id(), Widget.class);
            if (bounds != null && !bounds.equals(old.bounds()))
            {
                widget.setBounds(bounds.x(), bounds.y(), bounds.width(), bounds.height());
            }
            if (entry.gapBefore() != old.gapBefore())
            {
                widget.setGapBefore(entry.gapBefore());
                moved = true;
            }
        }
        if (moved && after.layout() != null)
        {
            after.layout().apply(pages.getPage(after.id()));
        }
    }

    /**
     * Gives a page and its widgets all but their places.
     *
     * @param before The page as it is.
     * @param after The page to have.
     */
    private void describe(PageEntry before, PageEntry after)
    {
        final Page page = pages.getPage(after.id());
        if (after.axis() != before.axis())
        {
            page.setAxis(after.axis());
        }
        if (after.wrap() != before.wrap())
        {
            page.setWrap(after.wrap());
        }
        if (after.overlay() != before.overlay())
        {
            page.setOverlay(after.overlay());
        }
        if (!Objects.equals(before.frame(), after.frame()))
        {
            after.frame(page);
        }
        final List<WidgetEntry> widgets = after.widgets();
        for (int i = 0; i < widgets.size(); i++)
        {
            describe(before.widgets().get(i), widgets.get(i));
        }
    }

    /**
     * Gives a widget its texts.
     *
     * @param before The widget as it is.
     * @param after The widget to have.
     */
    private void describe(WidgetEntry before, WidgetEntry after)
    {
        final Widget widget = pages.getWidget(after.id(), Widget.class);
        if (!after.label().equals(before.label()))
        {
            widget.setLabel(content.toText(after.label()));
        }
        if (!after.tooltip().equals(before.tooltip()))
        {
            widget.setTooltip(content.toText(after.tooltip()));
        }
    }
}
