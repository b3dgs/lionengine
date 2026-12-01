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
package com.b3dgs.lionengine.network;

/**
 * The connections of a server, in acceptance order, in an array sized by the maximum number of players (REQ-NET-008,
 * REQ-NET-016, ADR-0103).
 *
 * <p>
 * Read by index without allocation; a removal shifts the later connections so that the order of acceptance is kept.
 * Runtime thread; not thread-safe.
 * </p>
 */
final class Connections
{
    /** Connections, the first {@link #size} used. */
    private final Connection[] items;
    /** Number of connections. */
    private int size;

    /**
     * Creates an empty list.
     *
     * @param capacity The maximum number of connections.
     */
    Connections(int capacity)
    {
        items = new Connection[capacity];
    }

    /**
     * Returns the number of connections.
     *
     * @return The number of connections.
     */
    int size()
    {
        return size;
    }

    /**
     * Returns a connection.
     *
     * @param index The index, in {@code [0, size())}.
     * @return The connection.
     */
    Connection get(int index)
    {
        return items[index];
    }

    /**
     * Finds the connection of a player.
     *
     * @param playerId The player id.
     * @return The connection, or {@code null} if no connection has this player id.
     */
    Connection find(int playerId)
    {
        Connection found = null;
        for (int i = 0; found == null && i < size; i++)
        {
            if (items[i].getPlayerId() == playerId)
            {
                found = items[i];
            }
        }
        return found;
    }

    /**
     * Adds a connection after the others.
     *
     * @param connection The connection.
     * @throws IllegalStateException If the list is full.
     */
    void add(Connection connection)
    {
        if (size == items.length)
        {
            throw new IllegalStateException("No connection left");
        }
        items[size] = connection;
        size++;
    }

    /**
     * Removes a connection, keeping the order of the others.
     *
     * @param connection The connection, ignored if absent.
     */
    void remove(Connection connection)
    {
        int index = -1;
        for (int i = 0; index < 0 && i < size; i++)
        {
            if (items[i] == connection)
            {
                index = i;
            }
        }
        if (index >= 0)
        {
            System.arraycopy(items, index + 1, items, index, size - index - 1);
            size--;
            items[size] = null;
        }
    }

    /**
     * Removes every connection.
     */
    void clear()
    {
        for (int i = 0; i < size; i++)
        {
            items[i] = null;
        }
        size = 0;
    }
}
