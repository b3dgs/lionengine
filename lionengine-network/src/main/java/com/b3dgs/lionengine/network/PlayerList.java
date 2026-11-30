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
 * The players of a session, ordered by id, the same on every peer (REQ-NET-007, ADR-0039 section 6, ADR-0108).
 *
 * <p>
 * A read-only view owned by its session ({@link NetworkServer#getPlayers()}, {@link NetworkClient#getPlayers()}),
 * changed during its {@code update()} or by the server administration calls, each change reported to the
 * {@link PlayerListener}s of the session. On a client it fills after the acceptance, from the reliable messages of the
 * server, and empties when the connection ends. Read by index without allocation; at most
 * {@value ServerConfig#HIGHEST_MAX_PLAYERS} players. Runtime thread; not thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class PlayerList
{
    /** Error message of an index out of range. */
    private static final String ERROR_INDEX = "Player index out of [0, size()): ";

    /** Players, the first {@link #size} used, ordered by id. */
    private final PlayerInfo[] players = new PlayerInfo[ServerConfig.HIGHEST_MAX_PLAYERS];
    /** Number of players. */
    private int size;

    /**
     * Creates an empty list.
     */
    PlayerList()
    {
        super();
    }

    /**
     * Returns the number of players.
     *
     * @return The number, in {@code [0, 64]}.
     */
    public int size()
    {
        return size;
    }

    /**
     * Returns a player, ordered by id.
     *
     * @param index The index, in {@code [0, size())}.
     * @return The player.
     * @throws IndexOutOfBoundsException If the index is out of range.
     */
    public PlayerInfo get(int index)
    {
        if (index < 0 || index >= size)
        {
            throw new IndexOutOfBoundsException(ERROR_INDEX + index);
        }
        return players[index];
    }

    /**
     * Tells whether a player is in the list.
     *
     * @param playerId The player id.
     * @return {@code true} if a player of the list has this id.
     */
    public boolean has(int playerId)
    {
        return indexOf(playerId) >= 0;
    }

    /**
     * Finds a player.
     *
     * @param playerId The player id.
     * @return The player, or {@code null} if no player of the list has this id.
     */
    public PlayerInfo find(int playerId)
    {
        final int index = indexOf(playerId);
        PlayerInfo player = null;
        if (index >= 0)
        {
            player = players[index];
        }
        return player;
    }

    /**
     * Tells whether the list is full.
     *
     * @return {@code true} if it holds {@value ServerConfig#HIGHEST_MAX_PLAYERS} players.
     */
    boolean isFull()
    {
        return size == players.length;
    }

    /**
     * Adds a player at the place of its id.
     *
     * @param player The player, whose id is not in the list.
     * @throws IllegalStateException If the list is full.
     */
    void add(PlayerInfo player)
    {
        if (isFull())
        {
            throw new IllegalStateException("No player left");
        }
        int index = size;
        while (index > 0 && players[index - 1].getId() > player.getId())
        {
            index--;
        }
        System.arraycopy(players, index, players, index + 1, size - index);
        players[index] = player;
        size++;
    }

    /**
     * Removes a player, keeping the order of the others.
     *
     * @param playerId The player id.
     * @return The removed player, or {@code null} if no player of the list has this id.
     */
    PlayerInfo remove(int playerId)
    {
        final int index = indexOf(playerId);
        PlayerInfo player = null;
        if (index >= 0)
        {
            player = players[index];
            System.arraycopy(players, index + 1, players, index, size - index - 1);
            size--;
            players[size] = null;
        }
        return player;
    }

    /**
     * Removes every player.
     */
    void clear()
    {
        for (int i = 0; i < size; i++)
        {
            players[i] = null;
        }
        size = 0;
    }

    /**
     * Finds a player.
     *
     * @param playerId The player id.
     * @return Its index, or {@code -1} if absent.
     */
    private int indexOf(int playerId)
    {
        int index = -1;
        for (int i = 0; index < 0 && i < size; i++)
        {
            if (players[i].getId() == playerId)
            {
                index = i;
            }
        }
        return index;
    }
}
