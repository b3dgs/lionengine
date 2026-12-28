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
package com.b3dgs.lionengine.platform.web;

import java.util.ArrayList;
import java.util.List;

/**
 * Objects named by numbers, as OpenGL names its own: {@code 0} names none, and the number of an object removed is given
 * again. Plain Java.
 *
 * @param <T> The type of the objects.
 */
final class Names<T>
{
    /** Objects by number, {@code null} for a free number. */
    private final List<T> objects = new ArrayList<>();
    /** Free numbers. */
    private final List<Integer> free = new ArrayList<>();

    /**
     * Creates the names.
     */
    Names()
    {
        super();
        objects.add(null);
    }

    /**
     * Names an object.
     *
     * @param object The object, {@code null} if it could not be created.
     * @return Its number, {@code 0} for none.
     */
    int add(T object)
    {
        int name = 0;
        if (object != null && free.isEmpty())
        {
            name = objects.size();
            objects.add(object);
        }
        else if (object != null)
        {
            name = free.remove(free.size() - 1).intValue();
            objects.set(name, object);
        }
        return name;
    }

    /**
     * Returns an object.
     *
     * @param name Its number.
     * @return The object, {@code null} if the number names none.
     */
    T get(int name)
    {
        return name < objects.size() ? objects.get(name) : null;
    }

    /**
     * Frees a number.
     *
     * @param name The number.
     * @return The object it named, {@code null} if none.
     */
    T remove(int name)
    {
        final T object = get(name);
        if (object != null)
        {
            objects.set(name, null);
            free.add(Integer.valueOf(name));
        }
        return object;
    }

    /**
     * Frees every number.
     */
    void clear()
    {
        objects.clear();
        objects.add(null);
        free.clear();
    }
}
