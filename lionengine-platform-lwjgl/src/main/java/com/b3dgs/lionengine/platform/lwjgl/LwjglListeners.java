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
package com.b3dgs.lionengine.platform.lwjgl;

import java.util.Arrays;

/**
 * Listener arrays of the LWJGL platform, replaced at each change and never modified, so that a change made during a
 * delivery takes effect after it (ADR-0060, ADR-0121).
 */
final class LwjglListeners
{
    /**
     * Returns a copy of the listeners with one more at the end.
     *
     * @param <T> The listener type.
     * @param listeners The listeners.
     * @param listener The listener to add.
     * @return The new array.
     */
    static <T> T[] add(T[] listeners, T listener)
    {
        final T[] added = Arrays.copyOf(listeners, listeners.length + 1);
        added[listeners.length] = listener;
        return added;
    }

    /**
     * Returns a copy of the listeners without the first occurrence of one, or the same array if it is not there.
     *
     * @param <T> The listener type.
     * @param listeners The listeners.
     * @param listener The listener to remove.
     * @return The new array, or {@code listeners} if unchanged.
     */
    static <T> T[] remove(T[] listeners, T listener)
    {
        for (int i = 0; i < listeners.length; i++)
        {
            if (listeners[i] == listener)
            {
                final T[] removed = Arrays.copyOf(listeners, listeners.length - 1);
                System.arraycopy(listeners, i + 1, removed, i, listeners.length - i - 1);
                return removed;
            }
        }
        return listeners;
    }

    /**
     * Private constructor.
     */
    private LwjglListeners()
    {
        throw new AssertionError();
    }
}
