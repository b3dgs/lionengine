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

import java.util.HashMap;
import java.util.Map;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.ui.ChoiceValues;
import com.b3dgs.lionengine.ui.CustomWidget;
import com.b3dgs.lionengine.ui.ListRows;

/**
 * What the game gives to the pages of a file when they are created: the strings of the language, the rows of the lists,
 * the values of the choices whose file has none, and its own widgets (REQ-UI-010, ADR-0594).
 *
 * <p>
 * A text of the file that starts with {@value #KEY_PREFIX} is the key of a text of the strings; two of them stand for
 * one, drawn. Used once or for several files; the pages keep the sources, not this object. Runtime thread only.
 * </p>
 *
 * <p>
 * A game that forgets to give something is told so when it creates the pages. A {@link #createDraft() draft} stands in
 * for what is missing, for a tool or a prototype that shows the pages without the game.
 * </p>
 *
 * @since 11.0.0
 */
public final class PagesContent
{
    /** Start of a text of the file that is a key of the strings. */
    public static final String KEY_PREFIX = "@";

    /** Name of the id of a widget, for the messages. */
    private static final String NAME_ID = "Id";
    /** Name of the rows of a list, for the messages. */
    private static final String NAME_ROWS = "Rows";
    /** Name of the values of a choice, for the messages. */
    private static final String NAME_VALUES = "Values";

    /**
     * Creates a content that stands in for what is not given: a key of the strings is drawn as the key, a list has
     * {@value DraftRows#COUNT} numbered rows, a choice one value and a custom widget is a plain rectangle with its
     * label. What is given is used as in a game.
     *
     * @return The content.
     */
    public static PagesContent createDraft()
    {
        return new PagesContent(true);
    }

    /**
     * Finds what the game gives for a widget.
     *
     * @param <T> The type of what it gives.
     * @param given What it gives, by the id of the widget.
     * @param id The id of the widget.
     * @param name What is needed, for the message.
     * @return What the game gives.
     * @throws IllegalArgumentException If it gives nothing for the widget.
     */
    private static <T> T find(Map<String, T> given, String id, String name)
    {
        final T found = given.get(id);
        if (found == null)
        {
            throw new IllegalArgumentException(name + " not given for the widget: " + id);
        }
        return found;
    }

    /** {@code true} to stand in for what is not given. */
    private final boolean draft;
    /** The rows of the lists. */
    private final Map<String, ListRows> rows = new HashMap<>();
    /** The values of the choices. */
    private final Map<String, ChoiceValues> values = new HashMap<>();
    /** The widgets of the game. */
    private final Map<String, CustomWidget> widgets = new HashMap<>();
    /** The strings, {@code null} for none. */
    private StringTable strings;

    /**
     * Creates a content that gives nothing.
     */
    public PagesContent()
    {
        this(false);
    }

    /**
     * Creates a content that gives nothing yet.
     *
     * @param draft {@code true} to stand in for what is not given.
     */
    private PagesContent(boolean draft)
    {
        super();

        this.draft = draft;
    }

    /**
     * Sets the strings the keys of the file are read in.
     *
     * @param strings The strings of the language of the player (never {@code null}).
     * @return This content.
     * @throws IllegalArgumentException If the strings are {@code null}.
     */
    public PagesContent setStrings(StringTable strings)
    {
        Checks.notNull(strings, "Strings");
        this.strings = strings;
        return this;
    }

    /**
     * Sets the rows of a list.
     *
     * @param id The id of the list in the file (never {@code null}).
     * @param source The rows (never {@code null}).
     * @return This content.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public PagesContent setRows(String id, ListRows source)
    {
        Checks.notNull(id, NAME_ID);
        Checks.notNull(source, NAME_ROWS);
        rows.put(id, source);
        return this;
    }

    /**
     * Sets the values of a choice, used when the file has none.
     *
     * @param id The id of the choice in the file (never {@code null}).
     * @param source The values (never {@code null}).
     * @return This content.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public PagesContent setValues(String id, ChoiceValues source)
    {
        Checks.notNull(id, NAME_ID);
        Checks.notNull(source, NAME_VALUES);
        values.put(id, source);
        return this;
    }

    /**
     * Sets the widget of the game that takes the place of the custom widget of the file with its id.
     *
     * @param widget The widget, in no page (never {@code null}); its label and what else the file states are set by the
     *            creation of the pages.
     * @return This content.
     * @throws IllegalArgumentException If the widget is {@code null}.
     */
    public PagesContent setWidget(CustomWidget widget)
    {
        Checks.notNull(widget, "Widget");
        widgets.put(widget.getId(), widget);
        return this;
    }

    /**
     * Gives a text of the file as drawn.
     *
     * @param text The text of the file.
     * @return The text of the strings for a key, else the text itself; the key itself in a draft whose strings have no
     *         such text.
     * @throws IllegalArgumentException If the text is a key and there are no strings, or they have no such text.
     */
    String toText(String text)
    {
        final String drawn;
        if (!text.startsWith(KEY_PREFIX))
        {
            drawn = text;
        }
        else if (text.startsWith(KEY_PREFIX, 1))
        {
            drawn = text.substring(1);
        }
        else if (draft && !hasText(text.substring(1)))
        {
            drawn = text.substring(1);
        }
        else if (strings == null)
        {
            throw new IllegalArgumentException("Strings not given for the text: " + text);
        }
        else
        {
            drawn = strings.get(text.substring(1));
        }
        return drawn;
    }

    /**
     * Tells whether the strings have a text.
     *
     * @param key The key of the text.
     * @return {@code true} if they have it, not as a plural.
     */
    private boolean hasText(String key)
    {
        return strings != null && strings.has(key) && !strings.isPlural(key);
    }

    /**
     * Returns the rows of a list.
     *
     * @param id The id of the list.
     * @return The rows.
     * @throws IllegalArgumentException If the game gives none.
     */
    ListRows getRows(String id)
    {
        return draft && !rows.containsKey(id) ? DraftRows.create() : find(rows, id, NAME_ROWS);
    }

    /**
     * Returns the values of a choice.
     *
     * @param id The id of the choice.
     * @return The values.
     * @throws IllegalArgumentException If the game gives none.
     */
    ChoiceValues getValues(String id)
    {
        return draft && !values.containsKey(id) ? DraftValue.create() : find(values, id, NAME_VALUES);
    }

    /**
     * Returns a widget of the game.
     *
     * @param id The id of the widget.
     * @return The widget.
     * @throws IllegalArgumentException If the game gives none.
     */
    CustomWidget getWidget(String id)
    {
        return draft && !widgets.containsKey(id) ? DraftWidget.create(id) : find(widgets, id, "Custom widget");
    }
}
