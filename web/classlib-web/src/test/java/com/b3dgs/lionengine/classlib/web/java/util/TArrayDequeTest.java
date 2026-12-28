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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.ConcurrentModificationException;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Random;

import org.junit.jupiter.api.Test;

/**
 * Test the deque of the web against the one of the JDK (ADR-0545).
 */
final class TArrayDequeTest
{
    /** Seed of the operations. */
    private static final long SEED = 42L;
    /** Number of operations. */
    private static final int OPERATIONS = 20_000;
    /** Number of different elements. */
    private static final int VALUES = 12;

    /**
     * Removes with an iterator the elements a set of bits names.
     *
     * @param iterator The iterator.
     * @param removed The bits of the elements to remove.
     * @return The elements given, in their order.
     */
    private static String removeWith(Iterator<Integer> iterator, int removed)
    {
        final StringBuilder given = new StringBuilder();
        while (iterator.hasNext())
        {
            final Integer value = iterator.next();
            given.append(value).append(' ');
            if ((removed >> value.intValue() & 1) == 1)
            {
                iterator.remove();
            }
        }
        return given.toString();
    }

    /**
     * Applies one operation.
     *
     * @param deque The deque.
     * @param operation The operation.
     * @param value The element, or the bits of the elements to remove.
     * @return Its result.
     */
    private static Object apply(Deque<Integer> deque, int operation, int value)
    {
        final Integer element = Integer.valueOf(value % VALUES);
        return switch (operation)
        {
            case 0, 1 -> Boolean.valueOf(deque.offerFirst(element));
            case 2, 3, 4 -> Boolean.valueOf(deque.offer(element));
            case 5 -> deque.pollFirst();
            case 6 -> deque.pollLast();
            case 7 -> Boolean.valueOf(deque.remove(element));
            case 8 -> Boolean.valueOf(deque.removeLastOccurrence(element));
            case 9 -> removeWith(deque.iterator(), value);
            case 10 -> removeWith(deque.descendingIterator(), value);
            default -> deque.peekFirst() + " " + deque.peekLast() + " " + deque.contains(element);
        };
    }

    /**
     * An element removed in the middle hides none of the next ones, wherever the first element is in the array.
     */
    @Test
    void testRemoveInTheMiddle()
    {
        for (int start = 0; start < 20; start++)
        {
            for (int removed = 0; removed < 1 << 7; removed++)
            {
                final Deque<Integer> expected = new ArrayDeque<>();
                final Deque<Integer> deque = new TArrayDeque<>();
                for (final Deque<Integer> current : List.of(expected, deque))
                {
                    for (int i = 0; i < start; i++)
                    {
                        current.add(Integer.valueOf(i));
                        current.remove();
                    }
                    for (int i = 0; i < 7; i++)
                    {
                        current.add(Integer.valueOf(i));
                    }
                }
                final Deque<Integer> reverse = new TArrayDeque<>(deque);
                assertEquals("0 1 2 3 4 5 6 ", removeWith(deque.iterator(), removed));
                assertEquals("6 5 4 3 2 1 0 ", removeWith(reverse.descendingIterator(), removed));
                final int bits = removed;
                expected.removeIf(value -> (bits >> value.intValue() & 1) == 1);
                assertArrayEquals(expected.toArray(), deque.toArray());
                assertArrayEquals(expected.toArray(), reverse.toArray());
            }
        }
    }

    /**
     * The same operations give the same results and leave the same elements as on the deque of the JDK.
     */
    @Test
    void testSameAsJdk()
    {
        final Random random = new Random(SEED);
        final Deque<Integer> expected = new ArrayDeque<>(1);
        final Deque<Integer> deque = new TArrayDeque<>(1);
        for (int i = 0; i < OPERATIONS; i++)
        {
            final int operation = random.nextInt(12);
            final int value = random.nextInt(1 << VALUES) & random.nextInt(1 << VALUES);
            assertEquals(apply(expected, operation, value), apply(deque, operation, value));
            assertEquals(expected.size(), deque.size());
            assertArrayEquals(expected.toArray(), deque.toArray());
        }
    }

    /**
     * The first and the last element, in every form.
     */
    @Test
    void testEnds()
    {
        final TArrayDeque<String> deque = new TArrayDeque<>(List.of("b", "c"));
        deque.push("a");
        assertTrue(deque.offerLast("d"));
        assertEquals("a", deque.element());
        assertEquals("a", deque.peek());
        assertEquals("d", deque.getLast());
        final Deque<String> copy = deque.clone();
        assertEquals("a", deque.pop());
        assertEquals("b", deque.poll());
        assertEquals("d", deque.removeLast());
        assertEquals("[c]", deque.toString());
        deque.clear();
        assertTrue(deque.isEmpty());
        assertEquals("[a, b, c, d]", copy.toString());
    }

    /**
     * An empty deque gives nothing, and {@code null} is no element.
     */
    @Test
    void testEmpty()
    {
        final Deque<String> deque = new TArrayDeque<>();
        assertNull(deque.pollFirst());
        assertNull(deque.pollLast());
        assertNull(deque.peekFirst());
        assertNull(deque.peekLast());
        assertThrows(NoSuchElementException.class, deque::removeFirst);
        assertThrows(NoSuchElementException.class, deque::removeLast);
        assertThrows(NoSuchElementException.class, deque::getFirst);
        assertThrows(NoSuchElementException.class, deque::getLast);
        assertThrows(NullPointerException.class, () -> deque.addFirst(null));
        assertThrows(NullPointerException.class, () -> deque.addLast(null));
        assertFalse(deque.removeFirstOccurrence(null));
        assertFalse(deque.removeLastOccurrence(null));
        assertThrows(NoSuchElementException.class, deque.iterator()::next);
    }

    /**
     * An iterator removes an element once, and refuses to go on after a change it did not make.
     */
    @Test
    void testIteratorRefusals()
    {
        final Deque<String> deque = new TArrayDeque<>(List.of("a", "b"));
        final Iterator<String> iterator = deque.iterator();
        assertThrows(IllegalStateException.class, iterator::remove);
        assertEquals("a", iterator.next());
        iterator.remove();
        assertThrows(IllegalStateException.class, iterator::remove);
        deque.add("c");
        assertThrows(ConcurrentModificationException.class, iterator::next);
        assertEquals("[b, c]", deque.toString());
    }
}
