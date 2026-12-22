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
package com.b3dgs.lionengine;

import java.util.Arrays;

/**
 * Lists of listeners held in arrays, for a class that calls them on a path run at each step or frame (ADR-0463,
 * REQ-PERF-001): in registration order, copied at each change. A delivery that iterates the array it started with
 * tolerates a listener added or removed by a callback, and allocates nothing.
 *
 * <pre>
 * private CollisionListener[] listeners = new CollisionListener[0];
 * ...
 * listeners = ListenerArrays.add(listeners, listener, "Collision");
 * </pre>
 *
 * <p>
 * Stateless; safe to use from several threads on distinct arrays.
 * </p>
 *
 * @since 11.0.0
 */
public final class ListenerArrays
{
    /**
     * Returns a list with a listener added at its end.
     *
     * @param <T> The listener type.
     * @param listeners The list (never {@code null}), unchanged.
     * @param listener The listener.
     * @param name The name of the kind of listener that starts the message of the exception.
     * @return The new list.
     * @throws IllegalArgumentException If the listener is {@code null} or already in the list, by identity.
     */
    public static <T> T[] add(T[] listeners, T listener, String name)
    {
        if (listener == null || indexOf(listeners, listener) >= 0)
        {
            throw new IllegalArgumentException(name + " listener is null or already registered");
        }
        final T[] grown = Arrays.copyOf(listeners, listeners.length + 1);
        grown[listeners.length] = listener;
        return grown;
    }

    /**
     * Returns a list without a listener.
     *
     * @param <T> The listener type.
     * @param listeners The list (never {@code null}), unchanged.
     * @param listener The listener.
     * @param name The name of the kind of listener that starts the message of the exception.
     * @return The new list.
     * @throws IllegalArgumentException If the listener is not in the list, {@code null} included.
     */
    public static <T> T[] remove(T[] listeners, T listener, String name)
    {
        final int index = indexOf(listeners, listener);
        if (index < 0)
        {
            throw new IllegalArgumentException(name + " listener not registered");
        }
        final T[] shrunk = Arrays.copyOf(listeners, listeners.length - 1);
        System.arraycopy(listeners, index + 1, shrunk, index, shrunk.length - index);
        return shrunk;
    }

    /**
     * Returns the position of a listener, by identity.
     *
     * @param <T> The listener type.
     * @param listeners The list.
     * @param listener The listener looked for, possibly {@code null}.
     * @return The position, {@code -1} if absent.
     */
    private static <T> int indexOf(T[] listeners, T listener)
    {
        int index = -1;
        for (int i = 0; i < listeners.length && index < 0; i++)
        {
            if (listeners[i] == listener)
            {
                index = i;
            }
        }
        return index;
    }

    /**
     * Private constructor.
     */
    private ListenerArrays()
    {
        throw new UnsupportedOperationException();
    }
}
