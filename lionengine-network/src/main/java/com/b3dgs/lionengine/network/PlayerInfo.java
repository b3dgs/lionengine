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
 * A player of a session, the same on every peer (REQ-NET-007, REQ-NET-008, ADR-0039 section 6, ADR-0108).
 *
 * <ul>
 * <li>Id: from {@code 1}, never reused in a session; {@link #SERVER_ID} is the server, never a player.</li>
 * <li>Name: 1 to {@value ServerConfig#MAX_NAME_LENGTH} UTF-16 code units after trimming, without control character,
 * unique ignoring case with {@link java.util.Locale#ROOT}.</li>
 * <li>Host flag: the player joined through a transport added with
 * {@link NetworkServer#addHostTransport(Transport)}, the host's own player.</li>
 * <li>Round trip: in seconds, the value the server broadcasts once per second (whole microseconds), {@code 0} before
 * the first broadcast that includes the player.</li>
 * <li>Properties: at most {@value #MAX_PROPERTIES} text pairs, in the order their keys were first set; a key matches
 * {@code [a-z][a-z0-9_-]*} with at most {@value #MAX_KEY_LENGTH} characters; a value has 0 to
 * {@value #MAX_VALUE_LENGTH} UTF-16 code units without unpaired surrogate.</li>
 * </ul>
 *
 * <p>
 * Owned by its session ({@link NetworkServer#getPlayers()}, {@link NetworkClient#getPlayers()}) and updated in place
 * during its {@code update()}, or by the server administration calls: the name after a rename, the properties after
 * each change, the round trip once per second. Read without allocation. Once the player left, the instance keeps its
 * last values. Runtime thread; not thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class PlayerInfo
{
    /** Player id of the server, sender of the server messages; never the id of a player. */
    public static final int SERVER_ID = 0;
    /** Maximum number of properties of a player. */
    public static final int MAX_PROPERTIES = 16;
    /** Longest property key, in characters. */
    public static final int MAX_KEY_LENGTH = 32;
    /** Longest property value, in UTF-16 code units. */
    public static final int MAX_VALUE_LENGTH = 128;

    /** Error message of an index out of range. */
    private static final String ERROR_INDEX = "Property index out of [0, count): ";

    /** Property keys, the first {@link #count} used. */
    private final String[] keys = new String[MAX_PROPERTIES];
    /** Property values, by index of their key. */
    private final String[] values = new String[MAX_PROPERTIES];
    /** Id. */
    private final int id;
    /** {@code true} for a player of the host. */
    private final boolean host;
    /** Name. */
    private String name;
    /** Round trip, in seconds. */
    private double roundTrip;
    /** Number of properties. */
    private int count;

    /**
     * Creates a player without property and with a round trip of {@code 0}.
     *
     * @param id The id, from {@code 1}.
     * @param name The valid name, trimmed.
     * @param host {@code true} for a player of the host.
     */
    PlayerInfo(int id, String name, boolean host)
    {
        this.id = id;
        this.name = name;
        this.host = host;
    }

    /**
     * Returns the id.
     *
     * @return The id, from {@code 1}, never reused in the session.
     */
    public int getId()
    {
        return id;
    }

    /**
     * Returns the name.
     *
     * @return The name, trimmed, 1 to {@value ServerConfig#MAX_NAME_LENGTH} UTF-16 code units.
     */
    public String getName()
    {
        return name;
    }

    /**
     * Tells whether the player is the host's own player.
     *
     * @return {@code true} if the player joined through a host transport.
     */
    public boolean isHost()
    {
        return host;
    }

    /**
     * Returns the round trip broadcast by the server.
     *
     * @return The round trip, in seconds, {@code 0} before the first broadcast.
     */
    public double getRoundTrip()
    {
        return roundTrip;
    }

    /**
     * Returns the number of properties.
     *
     * @return The number, in {@code [0, MAX_PROPERTIES]}.
     */
    public int getPropertyCount()
    {
        return count;
    }

    /**
     * Returns the key of a property, in the order the keys were first set.
     *
     * @param index The index, in {@code [0, getPropertyCount())}.
     * @return The key.
     * @throws IndexOutOfBoundsException If the index is out of range.
     */
    public String getPropertyKey(int index)
    {
        checkIndex(index);
        return keys[index];
    }

    /**
     * Returns the value of a property, in the order the keys were first set.
     *
     * @param index The index, in {@code [0, getPropertyCount())}.
     * @return The value.
     * @throws IndexOutOfBoundsException If the index is out of range.
     */
    public String getPropertyValue(int index)
    {
        checkIndex(index);
        return values[index];
    }

    /**
     * Tells whether a property is set.
     *
     * @param key The key (may be {@code null}).
     * @return {@code true} if the player has a property with this key.
     */
    public boolean hasProperty(String key)
    {
        return indexOf(key) >= 0;
    }

    /**
     * Returns the value of a property.
     *
     * @param key The key (may be {@code null}).
     * @return The value, or {@code null} if the player has no property with this key.
     */
    public String getProperty(String key)
    {
        final int index = indexOf(key);
        String value = null;
        if (index >= 0)
        {
            value = values[index];
        }
        return value;
    }

    /**
     * Sets the name.
     *
     * @param value The valid name, trimmed.
     */
    void setName(String value)
    {
        name = value;
    }

    /**
     * Sets the round trip.
     *
     * @param value The round trip, in seconds.
     */
    void setRoundTrip(double value)
    {
        roundTrip = value;
    }

    /**
     * Tells whether a property can be set: its key is set already, or a place is left.
     *
     * @param key The key.
     * @return {@code true} if {@link #putProperty(String, String)} can set it.
     */
    boolean canPut(String key)
    {
        return count < MAX_PROPERTIES || indexOf(key) >= 0;
    }

    /**
     * Sets a property, after the others when its key is new.
     *
     * @param key The valid key.
     * @param value The valid value.
     * @return The previous value, or {@code null} if the key is new.
     * @throws IllegalStateException If the key is new and {@value #MAX_PROPERTIES} properties are set.
     */
    String putProperty(String key, String value)
    {
        final int index = indexOf(key);
        String previous = null;
        if (index >= 0)
        {
            previous = values[index];
            values[index] = value;
        }
        else
        {
            if (count == MAX_PROPERTIES)
            {
                throw new IllegalStateException("No property left");
            }
            keys[count] = key;
            values[count] = value;
            count++;
        }
        return previous;
    }

    /**
     * Removes a property, keeping the order of the others.
     *
     * @param key The key.
     * @return The removed value, or {@code null} if the player has no property with this key.
     */
    String removeProperty(String key)
    {
        final int index = indexOf(key);
        String previous = null;
        if (index >= 0)
        {
            previous = values[index];
            System.arraycopy(keys, index + 1, keys, index, count - index - 1);
            System.arraycopy(values, index + 1, values, index, count - index - 1);
            count--;
            keys[count] = null;
            values[count] = null;
        }
        return previous;
    }

    /**
     * Finds a property.
     *
     * @param key The key (may be {@code null}).
     * @return Its index, or {@code -1} if absent.
     */
    private int indexOf(String key)
    {
        int index = -1;
        for (int i = 0; index < 0 && i < count; i++)
        {
            if (keys[i].equals(key))
            {
                index = i;
            }
        }
        return index;
    }

    /**
     * Checks a property index.
     *
     * @param index The index.
     * @throws IndexOutOfBoundsException If out of {@code [0, count)}.
     */
    private void checkIndex(int index)
    {
        if (index < 0 || index >= count)
        {
            throw new IndexOutOfBoundsException(ERROR_INDEX + index);
        }
    }
}
