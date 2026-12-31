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

import java.util.AbstractCollection;
import java.util.Collection;
import java.util.Deque;
import java.util.Iterator;
import java.util.NoSuchElementException;

/**
 * {@code java.util.ArrayDeque} in the browser. The one of TeaVM 0.17.1 skips elements, then gives {@code null}, after
 * its iterator removed an element of the second half: {@code removeIf} fails too.
 *
 * <p>
 * An iterator throws {@link java.util.ConcurrentModificationException} after any change it did not make. Not
 * serializable.
 * </p>
 *
 * @param <E> The element type.
 * @since 11.0.0
 */
public class TArrayDeque<E> extends AbstractCollection<E> implements Deque<E>, Cloneable
{
    /** Default capacity. */
    private static final int CAPACITY = 16;

    /** Elements. */
    private final DequeItems<E> items;

    /**
     * Creates an empty deque.
     */
    public TArrayDeque()
    {
        this(CAPACITY);
    }

    /**
     * Creates an empty deque.
     *
     * @param numElements The number of elements it holds without growing.
     */
    public TArrayDeque(int numElements)
    {
        super();
        items = new DequeItems<>(numElements);
    }

    /**
     * Creates a deque with the elements of a collection, in the order of its iterator.
     *
     * @param elements The elements, none {@code null}.
     */
    public TArrayDeque(Collection<? extends E> elements)
    {
        this(elements.size());
        for (final E element : elements)
        {
            items.add(items.size(), element);
        }
    }

    @Override
    public void addFirst(E element)
    {
        items.add(0, element);
    }

    @Override
    public void addLast(E element)
    {
        items.add(items.size(), element);
    }

    @Override
    public boolean offerFirst(E element)
    {
        addFirst(element);
        return true;
    }

    @Override
    public boolean offerLast(E element)
    {
        addLast(element);
        return true;
    }

    @Override
    public E removeFirst()
    {
        return check(pollFirst());
    }

    @Override
    public E removeLast()
    {
        return check(pollLast());
    }

    @Override
    public E pollFirst()
    {
        if (items.size() == 0)
        {
            return null;
        }
        return items.remove(0);
    }

    @Override
    public E pollLast()
    {
        if (items.size() == 0)
        {
            return null;
        }
        return items.remove(items.size() - 1);
    }

    @Override
    public E getFirst()
    {
        return check(peekFirst());
    }

    @Override
    public E getLast()
    {
        return check(peekLast());
    }

    @Override
    public E peekFirst()
    {
        if (items.size() == 0)
        {
            return null;
        }
        return items.get(0);
    }

    @Override
    public E peekLast()
    {
        if (items.size() == 0)
        {
            return null;
        }
        return items.get(items.size() - 1);
    }

    @Override
    public boolean removeFirstOccurrence(Object element)
    {
        return removeNext(iterator(), element);
    }

    @Override
    public boolean removeLastOccurrence(Object element)
    {
        return removeNext(descendingIterator(), element);
    }

    @Override
    public boolean add(E element)
    {
        addLast(element);
        return true;
    }

    @Override
    public boolean offer(E element)
    {
        return offerLast(element);
    }

    @Override
    public E remove()
    {
        return removeFirst();
    }

    @Override
    public E poll()
    {
        return pollFirst();
    }

    @Override
    public E element()
    {
        return getFirst();
    }

    @Override
    public E peek()
    {
        return peekFirst();
    }

    @Override
    public void push(E element)
    {
        addFirst(element);
    }

    @Override
    public E pop()
    {
        return removeFirst();
    }

    @Override
    public boolean remove(Object element)
    {
        return removeFirstOccurrence(element);
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Written here rather than inherited, since the monitors of TeaVM call it while a thread goes to sleep: the
     * inherited one calls {@code size()} of any collection, which the compiler takes for a method that may wait as soon
     * as one collection of the application has such a {@code size()}. In WebAssembly {@code Object.wait()} would then
     * keep its monitor for ever.
     * </p>
     */
    @Override
    public boolean isEmpty()
    {
        return items.size() == 0;
    }

    @Override
    public int size()
    {
        return items.size();
    }

    @Override
    public void clear()
    {
        items.clear();
    }

    @Override
    public Iterator<E> iterator()
    {
        return new DequeIterator<>(items, false);
    }

    @Override
    public Iterator<E> descendingIterator()
    {
        return new DequeIterator<>(items, true);
    }

    @Override
    public TArrayDeque<E> clone()
    {
        return new TArrayDeque<>(this);
    }

    /**
     * Removes the first element an iterator gives that is equal to another one.
     *
     * @param iterator The iterator.
     * @param element The element, {@code null} for none.
     * @return <code>true</code> if an element was removed.
     */
    private boolean removeNext(Iterator<E> iterator, Object element)
    {
        while (iterator.hasNext())
        {
            if (iterator.next().equals(element))
            {
                iterator.remove();
                return true;
            }
        }
        return false;
    }

    /**
     * Checks that an element was found.
     *
     * @param element The element, {@code null} if the deque is empty.
     * @return The element.
     */
    private E check(E element)
    {
        if (element == null)
        {
            throw new NoSuchElementException();
        }
        return element;
    }
}
