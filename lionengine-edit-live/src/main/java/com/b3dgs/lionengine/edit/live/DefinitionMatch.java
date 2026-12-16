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
import java.util.Objects;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.level.LevelObject;

/**
 * Finds the definition an object of a level is of, for the labels of the level mode of a player: the same file and
 * registry id, the one of the same name or text values first, so that a monster of a kind is labelled by the
 * definition of its kind.
 */
final class DefinitionMatch
{
    /**
     * Returns the index of the definition of an object: the same file and registry id, the one of the same name or
     * values first (the kinds of an object of values).
     *
     * @param definitions The definitions.
     * @param object The object.
     * @return The index, {@code -1} if none.
     */
    static int indexOf(List<LevelObject> definitions, LevelObject object)
    {
        int found = -1;
        boolean exact = false;
        for (int i = 0; i < definitions.size() && !exact; i++)
        {
            final LevelObject definition = definitions.get(i);
            if (Objects.equals(definition.file(), object.file()) && Objects.equals(definition.id(), object.id()))
            {
                exact = isSame(definition, object);
                if (found < 0 || exact)
                {
                    found = i;
                }
            }
        }
        return found;
    }

    /**
     * Tells whether an object is of a definition by its name or its values.
     *
     * @param definition The definition.
     * @param object The object.
     * @return {@code true} for the same non-null name, or the same non-null values.
     */
    private static boolean isSame(LevelObject definition, LevelObject object)
    {
        final boolean named = definition.name() != null && definition.name().equals(object.name());
        return named || definition.values() != null && object.values() != null && sameText(definition, object);
    }

    /**
     * Tells whether an object has the text values of a definition: each member of the definition a text that the
     * object has too.
     *
     * @param definition The definition, with values.
     * @param object The object, with values.
     * @return {@code true} if the definition has members and the object has each of them, the same text.
     */
    private static boolean sameText(LevelObject definition, LevelObject object)
    {
        final JsonObject expected = definition.values();
        boolean same = expected.size() > 0;
        for (int i = 0; i < expected.size() && same; i++)
        {
            final JsonValue value = expected.getValue(i);
            final JsonValue other = object.values().get(expected.getKey(i));
            same = value.getKind() == JsonValue.Kind.STRING
                   && other != null
                   && other.getKind() == JsonValue.Kind.STRING
                   && value.asString().equals(other.asString());
        }
        return same;
    }

    /**
     * Private constructor.
     */
    private DefinitionMatch()
    {
        throw new UnsupportedOperationException();
    }
}
