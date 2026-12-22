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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * What a game built from its files and a reloader updates: the objects of the game by the key of the file each was
 * built from, compared by identity, in the order they were added (ADR-0468). Runtime thread only.
 *
 * @param <T> The type of the objects.
 */
final class ReloadTargets<T>
{
    /** The objects, by the key of their file. */
    private final Map<ResourceKey, List<T>> targets = new HashMap<>();
    /** What an object is, for the messages, such as {@code Emitter}. */
    private final String name;

    /**
     * Creates an empty registry.
     *
     * @param name What an object is, for the messages, capitalized, such as {@code Emitter}.
     */
    ReloadTargets(String name)
    {
        this.name = name;
    }

    /**
     * Adds an object built from a file.
     *
     * @param key The key of the file.
     * @param target The object.
     * @throws IllegalArgumentException If an argument is {@code null}, or the object is already added for the key.
     */
    void add(ResourceKey key, T target)
    {
        check(key, target);
        final List<T> list = targets.computeIfAbsent(key, file -> new ArrayList<>());
        if (indexOf(list, target) >= 0)
        {
            throw new IllegalArgumentException(name + " already added for " + key);
        }
        list.add(target);
    }

    /**
     * Forgets an object.
     *
     * @param key The key of its file.
     * @param target The object.
     * @return {@code true} if it was added for the key.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    boolean remove(ResourceKey key, T target)
    {
        check(key, target);
        final List<T> list = get(key);
        final int index = indexOf(list, target);
        if (index >= 0)
        {
            list.remove(index);
        }
        return index >= 0;
    }

    /**
     * Returns the objects of a file.
     *
     * @param key The key of the file.
     * @return The objects added for it and not removed, empty if none; not to be changed.
     */
    List<T> get(ResourceKey key)
    {
        return targets.getOrDefault(key, List.of());
    }

    /**
     * Returns the number of objects of a file.
     *
     * @param key The key of the file.
     * @return The number of objects added for it and not removed.
     */
    int count(ResourceKey key)
    {
        return get(key).size();
    }

    /**
     * Finds an object in a list, by identity.
     *
     * @param <T> The type of the objects.
     * @param list The list.
     * @param target The object.
     * @return Its index, {@code -1} if absent.
     */
    private static <T> int indexOf(List<T> list, T target)
    {
        int index = -1;
        for (int i = 0; index < 0 && i < list.size(); i++)
        {
            if (list.get(i) == target)
            {
                index = i;
            }
        }
        return index;
    }

    /**
     * Checks a key and an object.
     *
     * @param key The key.
     * @param target The object.
     * @throws IllegalArgumentException If one is {@code null}.
     */
    private void check(ResourceKey key, T target)
    {
        if (key == null || target == null)
        {
            throw new IllegalArgumentException("Key and " + name.toLowerCase(Locale.ROOT) + " must not be null");
        }
    }
}
