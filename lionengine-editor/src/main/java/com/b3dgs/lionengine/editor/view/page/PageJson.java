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
package com.b3dgs.lionengine.editor.view.page;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;

/**
 * Reads and writes the values of a page file the changes need.
 */
final class PageJson
{
    /** The pages of a file. */
    static final String PAGES = "pages";
    /** The widgets of a page. */
    static final String WIDGETS = "widgets";
    /** The id of a page or of a widget. */
    static final String ID = "id";
    /** The left edge. */
    static final String X = "x";
    /** The top edge. */
    static final String Y = "y";
    /** The width. */
    static final String WIDTH = "width";
    /** The height. */
    static final String HEIGHT = "height";
    /** An object without members. */
    static final JsonObject EMPTY = new JsonReader().read("{}", "empty").asObject();

    /**
     * Returns the objects of a list.
     *
     * @param holder The object that holds the list.
     * @param name The member.
     * @return The objects, empty when the list is absent.
     */
    static List<JsonObject> getObjects(JsonObject holder, String name)
    {
        final List<JsonObject> objects = new ArrayList<>();
        final JsonValue value = holder.get(name);
        if (value != null)
        {
            final JsonArray array = value.asArray();
            for (int i = 0; i < array.size(); i++)
            {
                objects.add(array.get(i).asObject());
            }
        }
        return objects;
    }

    /**
     * Returns the first id not used, made of a prefix and a number.
     *
     * @param prefix The start of the id.
     * @param elements The elements that have an id.
     * @return The id.
     */
    static String createId(String prefix, List<JsonObject> elements)
    {
        final Set<String> used = new HashSet<>();
        for (final JsonObject element : elements)
        {
            used.add(getId(element));
        }
        int number = 1;
        while (used.contains(prefix + number))
        {
            number++;
        }
        return prefix + number;
    }

    /**
     * Returns the id of a page or a widget.
     *
     * @param element The page or the widget, of a valid file.
     * @return Its id.
     * @throws IllegalStateException If it has none.
     */
    static String getId(JsonObject element)
    {
        return getPresent(element, ID).asString();
    }

    /**
     * Returns a member a valid file always has.
     *
     * @param object The object.
     * @param name The member.
     * @return Its value.
     * @throws IllegalStateException If it is absent.
     */
    private static JsonValue getPresent(JsonObject object, String name)
    {
        final JsonValue value = object.get(name);
        if (value == null)
        {
            throw new IllegalStateException("Member missing: " + name);
        }
        return value;
    }

    /**
     * Writes a rectangle.
     *
     * @param area The rectangle.
     * @return The object.
     */
    static JsonObject write(PageArea area)
    {
        return EMPTY.with(X, JsonValue.of(area.x()))
                    .with(Y, JsonValue.of(area.y()))
                    .with(WIDTH, JsonValue.of(area.width()))
                    .with(HEIGHT, JsonValue.of(area.height()));
    }

    /**
     * Reads a rectangle.
     *
     * @param object The object that holds it, with other members or not.
     * @return The rectangle.
     */
    static PageArea read(JsonObject object)
    {
        return new PageArea(getInteger(object, X),
                            getInteger(object, Y),
                            getInteger(object, WIDTH),
                            getInteger(object, HEIGHT));
    }

    /**
     * Reads a number.
     *
     * @param object The object.
     * @param name The member, present.
     * @return The number.
     */
    private static int getInteger(JsonObject object, String name)
    {
        return Math.toIntExact(getPresent(object, name).asLong());
    }

    /**
     * Private constructor.
     */
    private PageJson()
    {
        throw new UnsupportedOperationException();
    }
}
