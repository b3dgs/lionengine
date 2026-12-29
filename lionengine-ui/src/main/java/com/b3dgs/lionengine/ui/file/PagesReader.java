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

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.input.InputCodes;
import com.b3dgs.lionengine.ui.Direction;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.Widget;

/**
 * Reads a file of pages, with the checks no constraint of its schema states.
 */
final class PagesReader
{
    /** The ids of the pages of the file. */
    private final Set<String> pageIds;
    /** The ids of the widgets read. */
    private final Set<String> widgetIds = new HashSet<>();

    /**
     * Creates a reader of one file.
     *
     * @param pageIds The ids of the pages of the file.
     */
    PagesReader(Set<String> pageIds)
    {
        super();
        this.pageIds = pageIds;
    }

    /**
     * Reads a file.
     *
     * @param root The parsed file.
     * @return The pages, in order.
     * @throws com.b3dgs.lionengine.DefinitionException If the file is not valid.
     */
    static List<PageEntry> read(JsonValue root)
    {
        return read(new Configuration(root.asObject()));
    }

    /**
     * Reads a file.
     *
     * @param file The object of the file.
     * @return The pages, in order.
     * @throws com.b3dgs.lionengine.DefinitionException If the file is not valid.
     */
    static List<PageEntry> read(Configuration file)
    {
        PagesSchema.HEADER.read(file);
        final List<Configuration> pages = PagesSchema.PAGES.read(file);
        final PagesReader reader = new PagesReader(readIds(pages, PagesSchema.PAGE_ID, new HashSet<>()));
        final List<PageEntry> entries = new ArrayList<>();
        for (final Configuration page : pages)
        {
            entries.add(reader.readPage(page));
        }
        file.checkAllRead();
        return Collections.unmodifiableList(entries);
    }

    /**
     * Reads the ids of objects, before the objects themselves, which may name one another.
     *
     * @param entries The objects.
     * @param member The member that holds the id.
     * @param known The ids already read in the file, completed.
     * @return The ids of these objects.
     * @throws com.b3dgs.lionengine.DefinitionException If an id is already there.
     */
    private static Set<String> readIds(List<Configuration> entries, Parameter<String> member, Set<String> known)
    {
        final Set<String> ids = new HashSet<>();
        for (final Configuration entry : entries)
        {
            final String id = member.read(entry);
            if (!known.add(id))
            {
                throw entry.createError(member.getName(), "Id given twice: " + id);
            }
            ids.add(id);
        }
        return ids;
    }

    /**
     * Checks that a page a button opens is in the file.
     *
     * @param entry The object that names it.
     * @param name The name of its member.
     * @param id The id of the page, {@code null} for none.
     * @throws com.b3dgs.lionengine.DefinitionException If the page is not in the file.
     */
    void checkPage(Configuration entry, String name, String id)
    {
        if (id != null && !pageIds.contains(id))
        {
            throw entry.createError(name, "Page not in the file: " + id);
        }
    }

    /**
     * Reads a page.
     *
     * @param page The object of the page.
     * @return The page.
     */
    PageEntry readPage(Configuration page)
    {
        final String id = PagesSchema.PAGE_ID.read(page);
        final Page.Axis axis = Page.Axis.valueOf(PagesSchema.AXIS.read(page).toUpperCase(Locale.ROOT));
        final boolean wrap = PagesSchema.WRAP.readBoolean(page);
        final boolean overlay = PagesSchema.OVERLAY.readBoolean(page);
        final PageBox frame = PageBox.read(PagesSchema.FRAME.read(page));
        final PageLayout layout = PageLayout.read(page);
        final List<Configuration> objects = PagesSchema.WIDGETS.read(page);
        final List<WidgetEntry> widgets = readWidgets(objects, layout != null);
        return new PageEntry(id, axis, wrap, overlay, frame, layout, widgets);
    }

    /**
     * Reads the widgets of a page.
     *
     * @param objects Their objects.
     * @param placed {@code true} if the page places them.
     * @return The widgets, in order.
     */
    private List<WidgetEntry> readWidgets(List<Configuration> objects, boolean placed)
    {
        final Set<String> ids = readIds(objects, WidgetSchema.ID, widgetIds);
        final Set<Integer> shortcuts = new HashSet<>();
        final List<WidgetEntry> widgets = new ArrayList<>();
        for (final Configuration object : objects)
        {
            widgets.add(readWidget(object, placed, ids, shortcuts));
        }
        return Collections.unmodifiableList(widgets);
    }

    /**
     * Reads a widget.
     *
     * @param object Its object.
     * @param placed {@code true} if the page places it.
     * @param ids The ids of the widgets of the page.
     * @param shortcuts The shortcuts already read in the page.
     * @return The widget.
     */
    WidgetEntry readWidget(Configuration object, boolean placed, Set<String> ids, Set<Integer> shortcuts)
    {
        final PageBox bounds = PageBox.read(WidgetSchema.BOUNDS.read(object));
        if (placed && bounds != null)
        {
            throw object.createError(WidgetSchema.BOUNDS.getName(), "Bounds in a page that places its widgets");
        }
        if (!placed && bounds == null)
        {
            throw object.createError(WidgetSchema.BOUNDS.getName(), "Bounds missing in a page without layout");
        }
        return new WidgetEntry(WidgetSchema.ID.read(object),
                               WidgetSchema.LABEL.read(object),
                               bounds,
                               WidgetSchema.TOOLTIP.read(object),
                               readShortcut(object, shortcuts),
                               WidgetSchema.ENABLED.readBoolean(object),
                               WidgetSchema.VISIBLE.readBoolean(object),
                               WidgetSchema.GAP.readInt(object),
                               readLinks(object, ids),
                               WidgetKinds.read(object, this));
    }

    /**
     * Reads the shortcut of a widget.
     *
     * @param object The object of the widget.
     * @param shortcuts The shortcuts already read in the page.
     * @return The input code, {@link Widget#NO_SHORTCUT} for none.
     */
    private static int readShortcut(Configuration object, Set<Integer> shortcuts)
    {
        final String name = WidgetSchema.SHORTCUT.read(object);
        int code = Widget.NO_SHORTCUT;
        if (name != null)
        {
            if (!InputCodes.isName(name))
            {
                throw object.createError(WidgetSchema.SHORTCUT.getName(), "Not the name of an input code: " + name);
            }
            code = InputCodes.getCode(name);
            if (!shortcuts.add(Integer.valueOf(code)))
            {
                throw object.createError(WidgetSchema.SHORTCUT.getName(), "Shortcut given twice in the page: " + name);
            }
        }
        return code;
    }

    /**
     * Reads the links of a widget.
     *
     * @param object The object of the widget.
     * @param ids The ids of the widgets of the page.
     * @return The ids of the targets, by direction.
     */
    private static Map<Direction, String> readLinks(Configuration object, Set<String> ids)
    {
        final Map<Direction, String> links = new EnumMap<>(Direction.class);
        final Map<String, String> targets = WidgetSchema.LINKS.read(object);
        if (targets != null)
        {
            for (final Map.Entry<String, String> target : targets.entrySet())
            {
                if (!ids.contains(target.getValue()))
                {
                    throw object.createError(WidgetSchema.LINKS.getName(),
                                             "Widget not in the page: " + target.getValue());
                }
                links.put(Direction.valueOf(target.getKey().toUpperCase(Locale.ROOT)), target.getValue());
            }
        }
        return links;
    }
}
