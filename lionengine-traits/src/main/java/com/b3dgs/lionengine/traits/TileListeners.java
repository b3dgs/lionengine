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

import com.b3dgs.lionengine.ListenerArrays;
import com.b3dgs.lionengine.physics.Box;

/**
 * The {@link TileContactListener}s of a {@link TilePushOut}, in registration order, replaced on each change so that a
 * contact in progress walks a stable array (ADR-0136, ADR-0463).
 */
final class TileListeners
{
    /** No listener. */
    private static final TileContactListener[] NO_LISTENERS = new TileContactListener[0];
    /** The name of the listeners in the messages. */
    private static final String LISTENER = "Tile contact";

    /** The shape reported to the listeners. */
    private final Box contact = new Box();
    /** The listeners, in registration order, replaced on each change. */
    private TileContactListener[] listeners = NO_LISTENERS;

    /**
     * Creates the list, empty.
     */
    TileListeners()
    {
        super();
    }

    /**
     * Adds a listener at the end of the list; it receives the contacts from the next one.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is {@code null} or already registered.
     */
    void add(TileContactListener listener)
    {
        listeners = ListenerArrays.add(listeners, listener, LISTENER);
    }

    /**
     * Removes a listener; it receives no contact from the next one.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is not registered.
     */
    void remove(TileContactListener listener)
    {
        listeners = ListenerArrays.remove(listeners, listener, LISTENER);
    }

    /**
     * Returns the found shape to report for a mover put against a bound: the one at that bound, the nearest to its
     * center on the other axis. Searched only for a listener.
     *
     * @param boxes The found shapes.
     * @param vertical {@code true} for a bound on Y (a floor or a ceiling), {@code false} on X (a wall).
     * @param limit The bound the mover was put against, in meters.
     * @param center The center of the mover on the other axis, in meters.
     * @param under The highest top of an accepted shape, in meters, {@link Double#POSITIVE_INFINITY} for every shape.
     * @return The shape, {@code null} without listener or shape at the bound.
     */
    Box find(FoundBoxes boxes, boolean vertical, double limit, double center, double under)
    {
        final int index = listeners.length > 0 ? boxes.nearest(vertical, limit, center, under) : FoundBoxes.NONE;
        return index == FoundBoxes.NONE ? null : boxes.get(index);
    }

    /**
     * Reports a contact to the listeners current at its start.
     *
     * @param id The mover.
     * @param side The side of the mover.
     * @param shape The shape that stopped it, {@code null} to report nothing.
     */
    void contact(long id, MoverSide side, Box shape)
    {
        if (shape != null)
        {
            for (final TileContactListener listener : listeners)
            {
                contact.set(shape);
                listener.onTileContact(id, side, contact);
            }
        }
    }
}
