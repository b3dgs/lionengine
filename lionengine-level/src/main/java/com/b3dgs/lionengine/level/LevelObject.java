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
package com.b3dgs.lionengine.level;

import java.util.Objects;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.RegistryIds;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * An object placed in an object layer of a level (ADR-0380, decision 8 of the level format): its definition, its
 * position and its values over the definition, as data; a level creates no object.
 *
 * <p>
 * The definition is an object definition file ({@code lionengine.object}) by resource key, or a registry id of the
 * object kinds of the game ({@code namespace:name}), never both. For a file, the values hold by trait id the parameters
 * that differ from the file ({@code {"game:health": {"points": 5}}}); for a registry id, the parameters its factory
 * reads. The level does not know the definitions: the values are checked by the check the reader is given
 * ({@link ValuesCheck}), and by the builder of the objects. The values read from a level file are its JSON object as
 * read, located in the file, so that a later error about a value names the level file, its line and its path; two
 * objects are equal when their values have the same content.
 * </p>
 *
 * <p>
 * Units: meters from the origin of the level, the bottom-left corner of its cell {@code (0, 0)}, Y up. Immutable: any
 * thread may read it.
 * </p>
 *
 * @param file The key of the object definition file, {@code null} for an object of a registry id.
 * @param id The registry id of the object kind, {@code namespace:name}, {@code null} for an object of a file.
 * @param name The name of the object, not unique (a game finds the objects of a name), {@code null} if none.
 * @param x The horizontal position, in meters from the left of the level.
 * @param y The vertical position, in meters from the bottom of the level, Y up.
 * @param values The values over the definition, an empty object if none.
 * @since 11.0.0
 */
public record LevelObject(ResourceKey file, String id, String name, double x, double y, JsonObject values)
{
    /** Multiplier of the hash of a component. */
    private static final int HASH = 31;

    /**
     * Creates an object.
     *
     * @param file The key of the object definition file, {@code null} for an object of a registry id.
     * @param id The registry id of the object kind, {@code namespace:name}, {@code null} for an object of a file.
     * @param name The name of the object, {@code null} if none, else not empty.
     * @param x The horizontal position, in meters from the left of the level.
     * @param y The vertical position, in meters from the bottom of the level, Y up.
     * @param values The values over the definition, kept as given; {@code null} for none, an empty object.
     * @throws IllegalArgumentException If both or none of {@code file} and {@code id} are given, the id is not of the
     *             form {@code namespace:name}, the name is empty, or a position is not finite.
     */
    public LevelObject
    {
        final boolean hasFile = file != null;
        if (hasFile == (id != null))
        {
            throw new IllegalArgumentException("An object has a file or a registry id: " + file + ", " + id);
        }
        if (id != null && !RegistryIds.isValid(id))
        {
            throw new IllegalArgumentException("Invalid registry id: " + id);
        }
        if (name != null)
        {
            LevelChecks.checkName(name, "Name");
        }
        Checks.finite(x, "X");
        Checks.finite(y, "Y");
        if (values == null)
        {
            values = JsonContent.EMPTY;
        }
    }

    @Override
    public boolean equals(Object object)
    {
        boolean equal = object == this;
        if (!equal && object instanceof final LevelObject other)
        {
            equal = Objects.equals(file, other.file)
                    && Objects.equals(id, other.id)
                    && Objects.equals(name, other.name)
                    && Double.compare(x, other.x) == 0;
            equal = equal && Double.compare(y, other.y) == 0 && JsonContent.same(values, other.values);
        }
        return equal;
    }

    @Override
    public int hashCode()
    {
        int hash = Objects.hash(file, id, name);
        hash = HASH * hash + Double.hashCode(x);
        hash = HASH * hash + Double.hashCode(y);
        return HASH * hash + JsonContent.hash(values);
    }
}
