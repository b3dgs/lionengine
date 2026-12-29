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
import java.util.List;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.ui.UiScreen;

/**
 * The pages of a menu as a file describes them: their widgets, their places, their texts and the pages their buttons
 * open (REQ-UI-010, ADR-0594).
 *
 * <p>
 * A file holds the layout only. The look is the {@link com.b3dgs.lionengine.ui.UiTheme} of the screen, and what a
 * widget does is code: the game finds a widget by its id with {@link Pages#getWidget(String, Class)}, and hears its
 * {@link com.b3dgs.lionengine.ui.UiListener}. A file has the {@link com.b3dgs.lionengine.Configuration#FORMAT}
 * {@value #FORMAT} and the {@link com.b3dgs.lionengine.Configuration#VERSION} {@value #VERSION}:
 * </p>
 *
 * <pre>
 * {
 *   "format": "lionengine.pages",
 *   "version": 1,
 *   "pages": [
 *     {
 *       "id": "title",
 *       "column": {"x": 110, "y": 50, "width": 100, "height": 14, "spacing": 4},
 *       "widgets": [
 *         {"id": "new-game", "label": "@menu.new-game", "button": {}},
 *         {"id": "options", "label": "@menu.options", "button": {"page": "options"}}
 *       ]
 *     },
 *     {
 *       "id": "options",
 *       "widgets": [
 *         {"id": "volume", "label": "VOLUME", "bounds": {"x": 90, "y": 40, "width": 140, "height": 14},
 *          "slider": {"min": 0, "max": 10}}
 *       ]
 *     }
 *   ]
 * }
 * </pre>
 *
 * <p>
 * The members are those of {@link #getSchema()}. A page places its widgets by a {@code column}, a {@code row} or a
 * {@code grid}, or each widget has its {@code bounds}, never both. A widget has the member of its kind, or none for a
 * label. A text that starts with {@value PagesContent#KEY_PREFIX} is a key of the strings. An id given twice, a page or
 * a widget named that is not there, a place missing or given twice, a shortcut that is no input code or is given twice
 * in a page, bounds in the wrong order, and any other member are errors: each a {@link
 * com.b3dgs.lionengine.DefinitionException} giving the file, the line, the column, the JSON path and the field.
 * </p>
 *
 * <p>
 * Immutable: may be shared, and created on several screens.
 * </p>
 *
 * @since 11.0.0
 */
public final class PagesDefinition
{
    /** Kind of a file of pages. */
    public static final String FORMAT = "lionengine.pages";
    /** Newest version of the file. */
    public static final int VERSION = 1;

    /**
     * Returns the schema of the root of a file of pages, the one its reader reads through.
     *
     * <p>
     * The schema is shared with the reader: no parameter may be declared on it. Used by tools that describe the format
     * (the editor), never by the game.
     * </p>
     *
     * @return The schema, the same instance at every call.
     */
    public static Schema getSchema()
    {
        return PagesSchema.SCHEMA;
    }

    /**
     * Reads a file of pages.
     *
     * @param root The parsed file, from {@link com.b3dgs.lionengine.JsonReader} (never {@code null}).
     * @return The pages.
     * @throws IllegalArgumentException If the root is {@code null}.
     * @throws com.b3dgs.lionengine.DefinitionException If the file is not a valid file of pages.
     */
    public static PagesDefinition read(JsonValue root)
    {
        Checks.notNull(root, "Root");
        return new PagesDefinition(root, PagesReader.read(root));
    }

    /** The file. */
    private final JsonValue root;
    /** The pages. */
    private final List<PageEntry> entries;
    /** The ids of the pages. */
    private final List<String> ids;

    /**
     * Creates a definition.
     *
     * @param root The file, read.
     * @param entries The pages, in order.
     */
    private PagesDefinition(JsonValue root, List<PageEntry> entries)
    {
        super();
        this.root = root;
        this.entries = entries;
        final List<String> names = new ArrayList<>();
        entries.forEach(entry -> names.add(entry.id()));
        ids = Collections.unmodifiableList(names);
    }

    /**
     * Returns the ids of the pages.
     *
     * @return The ids, in the order of the file (unmodifiable, at least one).
     */
    public List<String> getPageIds()
    {
        return ids;
    }

    /**
     * Creates the pages on a screen. None is opened: {@link UiScreen#open(com.b3dgs.lionengine.ui.Page)} opens one of
     * {@link Pages#getPage(String)}.
     *
     * @param screen The screen (never {@code null}).
     * @param content What the game gives to the widgets (never {@code null}).
     * @return The pages, with their widgets.
     * @throws IllegalArgumentException If an argument is {@code null}, the content does not give what the file needs (a
     *             text, the rows of a list, the values of a choice, a custom widget), a widget has an id already on the
     *             screen, or it is too narrow for the theme; no widget is left on the screen then.
     */
    public Pages create(UiScreen screen, PagesContent content)
    {
        Checks.notNull(screen, "Screen");
        Checks.notNull(content, "Content");
        return new PagesBuilder(content).create(screen, this);
    }

    /**
     * Returns a page.
     *
     * @param index The index of the page, in the order of the file.
     * @return The page.
     */
    PageEntry getEntry(int index)
    {
        return entries.get(index);
    }

    /**
     * Returns the widgets of a page as the file has them.
     *
     * @param index The index of the page, in the order of the file.
     * @return The widgets, {@code null} if the page has none.
     */
    JsonArray getWidgets(int index)
    {
        final JsonObject page = root.asObject().get(PagesSchema.PAGES.getName()).asArray().get(index).asObject();
        final JsonValue widgets = page.get(PagesSchema.WIDGETS.getName());
        return widgets == null ? null : widgets.asArray();
    }
}
