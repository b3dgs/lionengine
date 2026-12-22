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

import java.util.Arrays;

/**
 * The connections of a server: those of its players, in the order they joined, and those accepted whose client did not
 * answer its acceptance yet, in acceptance order (REQ-NET-008, REQ-NET-014, REQ-NET-016, ADR-0103, ADR-0466).
 *
 * <p>
 * An accepted connection is pending until its client sends a packet with its session token, which proves that the
 * address of the request receives what the server sends; it then becomes the connection of a player. Both hold a player
 * slot and their name, so that a player who answers always has its place; only the connections of the players are sent
 * anything but their acceptance. Read by index without allocation; a removal shifts the later connections, so that the
 * order is kept. Runtime thread; not thread-safe.
 * </p>
 */
final class Connections
{
    /**
     * Finds a connection in an array.
     *
     * @param items The array.
     * @param count The number of connections used.
     * @param connection The connection.
     * @return Its index, or {@code -1} if absent.
     */
    private static int indexOf(Connection[] items, int count, Connection connection)
    {
        int index = -1;
        for (int i = 0; index < 0 && i < count; i++)
        {
            if (items[i] == connection)
            {
                index = i;
            }
        }
        return index;
    }

    /**
     * Removes the connection of an index, shifting the later ones.
     *
     * @param items The array.
     * @param count The number of connections used, one more than after the removal.
     * @param index The index.
     */
    private static void removeAt(Connection[] items, int count, int index)
    {
        System.arraycopy(items, index + 1, items, index, count - index - 1);
        items[count - 1] = null;
    }

    /**
     * Checks whether a connection of an array has a name.
     *
     * @param items The array.
     * @param count The number of connections used.
     * @param key The name compared for uniqueness.
     * @param except The connection not compared, or {@code null}.
     * @return {@code true} if one has it.
     */
    private static boolean hasName(Connection[] items, int count, String key, Connection except)
    {
        boolean found = false;
        for (int i = 0; !found && i < count; i++)
        {
            found = items[i] != except && key.equals(Names.key(items[i].getName()));
        }
        return found;
    }

    /**
     * Checks whether a connection of an array has a session token.
     *
     * @param items The array.
     * @param count The number of connections used.
     * @param token The token.
     * @return {@code true} if one has it.
     */
    private static boolean hasToken(Connection[] items, int count, long token)
    {
        boolean found = false;
        for (int i = 0; !found && i < count; i++)
        {
            found = items[i].getToken() == token;
        }
        return found;
    }

    /** Connections of the players, the first {@link #size} used. */
    private final Connection[] players;
    /** Connections not answered yet, the first {@link #pendingCount} used. */
    private final Connection[] pending;
    /** Number of players. */
    private int size;
    /** Number of connections not answered yet. */
    private int pendingCount;

    /**
     * Creates an empty list.
     *
     * @param capacity The maximum number of connections, those not answered yet included.
     */
    Connections(int capacity)
    {
        players = new Connection[capacity];
        pending = new Connection[capacity];
    }

    /**
     * Returns the number of players.
     *
     * @return The number of connections of players.
     */
    int size()
    {
        return size;
    }

    /**
     * Returns the connection of a player.
     *
     * @param index The index, in {@code [0, size())}.
     * @return The connection.
     */
    Connection get(int index)
    {
        return players[index];
    }

    /**
     * Returns the number of connections accepted and not answered yet.
     *
     * @return The number of pending connections.
     */
    int getPendingCount()
    {
        return pendingCount;
    }

    /**
     * Returns a connection accepted and not answered yet.
     *
     * @param index The index, in {@code [0, getPendingCount())}.
     * @return The connection.
     */
    Connection getPending(int index)
    {
        return pending[index];
    }

    /**
     * Tells whether every player slot is held.
     *
     * @return {@code true} if no connection can be added.
     */
    boolean isFull()
    {
        return size + pendingCount == players.length;
    }

    /**
     * Checks whether a player, or a connection not answered yet, has a name.
     *
     * @param key The name compared for uniqueness ({@link Names#key(String)}).
     * @param except The connection not compared, or {@code null} to compare each.
     * @return {@code true} if one has it.
     */
    boolean isNameTaken(String key, Connection except)
    {
        return hasName(players, size, key, except) || hasName(pending, pendingCount, key, except);
    }

    /**
     * Checks whether a session token belongs to a connection.
     *
     * @param token The token.
     * @return {@code true} if a connection has it.
     */
    boolean isTokenTaken(long token)
    {
        return hasToken(players, size, token) || hasToken(pending, pendingCount, token);
    }

    /**
     * Finds the connection of a player.
     *
     * @param playerId The player id.
     * @return The connection, or {@code null} if no player has this id.
     */
    Connection find(int playerId)
    {
        Connection found = null;
        for (int i = 0; found == null && i < size; i++)
        {
            if (players[i].getPlayerId() == playerId)
            {
                found = players[i];
            }
        }
        return found;
    }

    /**
     * Adds a connection accepted, not answered yet.
     *
     * @param connection The connection.
     * @throws IllegalStateException If the list is full.
     */
    void add(Connection connection)
    {
        if (isFull())
        {
            throw new IllegalStateException("No connection left");
        }
        pending[pendingCount] = connection;
        pendingCount++;
    }

    /**
     * Makes a pending connection the one of a player, after the others: its client answered.
     *
     * @param connection The connection, pending.
     * @throws IllegalStateException If it is not pending.
     */
    void confirm(Connection connection)
    {
        final int index = indexOf(pending, pendingCount, connection);
        if (index < 0)
        {
            throw new IllegalStateException("Connection not pending");
        }
        removeAt(pending, pendingCount, index);
        pendingCount--;
        players[size] = connection;
        size++;
    }

    /**
     * Removes a connection, of a player or pending, keeping the order of the others.
     *
     * @param connection The connection, ignored if absent.
     */
    void remove(Connection connection)
    {
        final int index = indexOf(players, size, connection);
        final int pendingIndex = indexOf(pending, pendingCount, connection);
        if (index >= 0)
        {
            removeAt(players, size, index);
            size--;
        }
        else if (pendingIndex >= 0)
        {
            removeAt(pending, pendingCount, pendingIndex);
            pendingCount--;
        }
    }

    /**
     * Removes every connection.
     */
    void clear()
    {
        Arrays.fill(players, null);
        Arrays.fill(pending, null);
        size = 0;
        pendingCount = 0;
    }
}
