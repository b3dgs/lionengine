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
package com.b3dgs.lionengine.classlib.web.java.util;

import java.util.Objects;

/**
 * Elements of a {@link TArrayDeque}, in an array used as a circle. An element is named by its position from the first
 * one, never by its place in the array. Not mapped as a class of the JDK.
 *
 * @param <E> The element type.
 */
final class DequeItems<E>
{
    /** Smallest length of the array. */
    private static final int LENGTH_MIN = 8;

    /** Elements, {@code null} in a free place. */
    private Object[] items;
    /** Place of the first element in the array. */
    private int first;
    /** Number of elements. */
    private int count;
    /** Number of changes since the creation. */
    private int changes;

    /**
     * Creates the storage, empty.
     *
     * @param capacity The number of elements it holds without growing, the smallest storage below 8.
     */
    DequeItems(int capacity)
    {
        super();
        items = new Object[Math.max(LENGTH_MIN, capacity)];
    }

    /**
     * Adds an element.
     *
     * @param position Its position: 0 for the first one, {@link #size()} for the last one, no other value.
     * @param element The element, not {@code null}.
     */
    void add(int position, E element)
    {
        Objects.requireNonNull(element);
        if (count == items.length)
        {
            grow();
        }
        if (position == 0)
        {
            first = place(items.length - 1);
            items[first] = element;
        }
        else
        {
            items[place(count)] = element;
        }
        count++;
        changes++;
    }

    /**
     * Gives an element.
     *
     * @param position Its position, from 0 included to {@link #size()} excluded.
     * @return The element.
     */
    @SuppressWarnings("unchecked")
    E get(int position)
    {
        return (E) items[place(position)];
    }

    /**
     * Removes an element: the elements of its shorter side move by one place, the ones after it lose one position.
     *
     * @param position Its position, from 0 included to {@link #size()} excluded.
     * @return The element removed.
     */
    E remove(int position)
    {
        final E removed = get(position);
        if (position < count / 2)
        {
            for (int i = position; i > 0; i--)
            {
                items[place(i)] = items[place(i - 1)];
            }
            items[first] = null;
            first = place(1);
        }
        else
        {
            for (int i = position; i < count - 1; i++)
            {
                items[place(i)] = items[place(i + 1)];
            }
            items[place(count - 1)] = null;
        }
        count--;
        changes++;
        return removed;
    }

    /**
     * Removes every element.
     */
    void clear()
    {
        for (int i = 0; i < count; i++)
        {
            items[place(i)] = null;
        }
        first = 0;
        count = 0;
        changes++;
    }

    /**
     * Gives the number of elements.
     *
     * @return The number of elements.
     */
    int size()
    {
        return count;
    }

    /**
     * Gives the number of changes, for an iterator to see a change it did not make.
     *
     * @return The number of changes since the creation.
     */
    int getChanges()
    {
        return changes;
    }

    /**
     * Doubles the array, the first element at its start.
     */
    private void grow()
    {
        final Object[] larger = new Object[items.length * 2];
        for (int i = 0; i < count; i++)
        {
            larger[i] = items[place(i)];
        }
        items = larger;
        first = 0;
    }

    /**
     * Gives the place of a position in the array.
     *
     * @param position The position, from 0 included to the length of the array excluded.
     * @return The place.
     */
    private int place(int position)
    {
        final int place = first + position;
        if (place >= items.length)
        {
            return place - items.length;
        }
        return place;
    }
}
