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
package com.b3dgs.lionengine.traits;

/**
 * The listeners of a {@link SolidPass}, in registration order, replaced on each change so that a contact in progress
 * walks a stable array.
 */
final class SolidListeners
{
    /** No listener. */
    private static final SolidContactListener[] NO_LISTENERS = new SolidContactListener[0];

    /** The listeners, in registration order, replaced on each change. */
    private SolidContactListener[] listeners = NO_LISTENERS;

    /**
     * Creates the list, empty.
     */
    SolidListeners()
    {
        super();
    }

    /**
     * Tells whether the list is empty.
     *
     * @return {@code true} if there is no listener.
     */
    boolean isEmpty()
    {
        return listeners.length == 0;
    }

    /**
     * Adds a listener at the end of the list; it receives the contacts from the next step.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is {@code null} or already registered.
     */
    void add(SolidContactListener listener)
    {
        if (listener == null || indexOf(listener) >= 0)
        {
            throw new IllegalArgumentException("Solid contact listener is null or already registered");
        }
        final SolidContactListener[] grown = new SolidContactListener[listeners.length + 1];
        System.arraycopy(listeners, 0, grown, 0, listeners.length);
        grown[listeners.length] = listener;
        listeners = grown;
    }

    /**
     * Removes a listener; it receives no contact from the next step.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is not registered.
     */
    void remove(SolidContactListener listener)
    {
        final int index = indexOf(listener);
        if (index < 0)
        {
            throw new IllegalArgumentException("Solid contact listener not registered");
        }
        final SolidContactListener[] shrunk = new SolidContactListener[listeners.length - 1];
        System.arraycopy(listeners, 0, shrunk, 0, index);
        System.arraycopy(listeners, index + 1, shrunk, index, shrunk.length - index);
        listeners = shrunk;
    }

    /**
     * Reports a contact to the listeners.
     *
     * @param mover The mover.
     * @param solid The object.
     * @param side The side of the mover that touches the object.
     */
    void contact(long mover, long solid, MoverSide side)
    {
        for (final SolidContactListener listener : listeners)
        {
            listener.onSolidContact(mover, solid, side);
        }
    }

    /**
     * Reports a crushed mover to the listeners.
     *
     * @param mover The mover.
     * @param solid The object that crushed it.
     */
    void crushed(long mover, long solid)
    {
        for (final SolidContactListener listener : listeners)
        {
            listener.onCrushed(mover, solid);
        }
    }

    /**
     * Returns the position of a listener, by identity.
     *
     * @param listener The listener looked for, possibly {@code null}.
     * @return The position, {@code -1} if absent.
     */
    private int indexOf(SolidContactListener listener)
    {
        for (int i = 0; i < listeners.length; i++)
        {
            if (listeners[i] == listener)
            {
                return i;
            }
        }
        return -1;
    }
}
