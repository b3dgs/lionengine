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

import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;

/**
 * Compares JSON values by content, their places in their files ignored (ADR-0349): the parameter objects of a trait in
 * two versions of a definition file.
 */
final class JsonValues
{
    /**
     * Private constructor.
     */
    private JsonValues()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Tells whether two values hold the same content: the same kind, the same text, number or boolean, the same
     * elements in the same order, the same members whatever their order. An integer and a real are different kinds.
     *
     * @param first The first value (never {@code null}).
     * @param second The second value (never {@code null}).
     * @return {@code true} if they hold the same content.
     */
    static boolean same(JsonValue first, JsonValue second)
    {
        if (first.getKind() != second.getKind())
        {
            return false;
        }
        return switch (first.getKind())
        {
            case OBJECT -> sameObject(first.asObject(), second.asObject());
            case ARRAY -> sameArray(first.asArray(), second.asArray());
            case STRING -> first.asString().equals(second.asString());
            case LONG -> first.asLong() == second.asLong();
            case DOUBLE -> Double.compare(first.asDouble(), second.asDouble()) == 0;
            case BOOLEAN -> first.asBoolean() == second.asBoolean();
            default -> true;
        };
    }

    /**
     * Compares two objects.
     *
     * @param first The first object.
     * @param second The second object.
     * @return {@code true} if they have the same members with the same contents.
     */
    private static boolean sameObject(JsonObject first, JsonObject second)
    {
        boolean same = first.size() == second.size();
        for (int i = 0; same && i < first.size(); i++)
        {
            final String key = first.getKey(i);
            same = second.has(key) && same(first.getValue(i), second.get(key));
        }
        return same;
    }

    /**
     * Compares two arrays.
     *
     * @param first The first array.
     * @param second The second array.
     * @return {@code true} if they have the same elements in the same order.
     */
    private static boolean sameArray(JsonArray first, JsonArray second)
    {
        boolean same = first.size() == second.size();
        for (int i = 0; same && i < first.size(); i++)
        {
            same = same(first.get(i), second.get(i));
        }
        return same;
    }
}
