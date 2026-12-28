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

import java.util.ConcurrentModificationException;
import java.util.Iterator;
import java.util.NoSuchElementException;

/**
 * Iterator over the elements of a {@link TArrayDeque}, in one direction or the other. Not mapped as a class of the JDK.
 *
 * @param <E> The element type.
 */
final class DequeIterator<E> implements Iterator<E>
{
    /** Position when no element can be removed. */
    private static final int NONE = -1;

    /** Elements. */
    private final DequeItems<E> items;
    /** Goes from the last element to the first one. */
    private final boolean descending;
    /** Position of the next element. */
    private int next;
    /** Position of the element given last, {@link #NONE} before the first one and after its removal. */
    private int last = NONE;
    /** Changes of the elements known here. */
    private int changes;

    /**
     * Creates the iterator.
     *
     * @param items The elements.
     * @param descending <code>true</code> to go from the last element to the first one.
     */
    DequeIterator(DequeItems<E> items, boolean descending)
    {
        super();
        this.items = items;
        this.descending = descending;
        changes = items.getChanges();
        if (descending)
        {
            next = items.size() - 1;
        }
    }

    @Override
    public boolean hasNext()
    {
        return next >= 0 && next < items.size();
    }

    @Override
    public E next()
    {
        checkChanges();
        if (!hasNext())
        {
            throw new NoSuchElementException();
        }
        last = next;
        if (descending)
        {
            next--;
        }
        else
        {
            next++;
        }
        return items.get(last);
    }

    @Override
    public void remove()
    {
        if (last == NONE)
        {
            throw new IllegalStateException();
        }
        checkChanges();
        items.remove(last);
        if (!descending)
        {
            next = last;
        }
        last = NONE;
        changes = items.getChanges();
    }

    /**
     * Checks that nothing else changed the elements.
     */
    private void checkChanges()
    {
        if (changes != items.getChanges())
        {
            throw new ConcurrentModificationException();
        }
    }
}
