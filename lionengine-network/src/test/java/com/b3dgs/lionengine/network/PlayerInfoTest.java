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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Test {@link PlayerInfo}, {@link PlayerList}, the property rules, the defaults of {@link PlayerListener} and the
 * delivery of {@link SessionListeners} (REQ-NET-007, REQ-NET-008, ADR-0039 section 6, ADR-0108).
 */
final class PlayerInfoTest
{
    /** Longest key. */
    private static final String LONGEST_KEY = "k".repeat(PlayerInfo.MAX_KEY_LENGTH);
    /** Longest value. */
    private static final String LONGEST_VALUE = "é".repeat(PlayerInfo.MAX_VALUE_LENGTH);

    /**
     * A player: its values, properties in the order their keys were first set, a change keeping its place, a removal
     * shifting the next ones, the limit of 16 and the index checks.
     */
    @Test
    void testPlayerInfo()
    {
        final PlayerInfo player = new PlayerInfo(3, "Ann", true);

        assertEquals(3, player.getId());
        assertEquals("Ann", player.getName());
        assertTrue(player.isHost());
        assertEquals(0.0, player.getRoundTrip());
        assertEquals(0, player.getPropertyCount());
        assertNull(player.getProperty("team"));
        assertFalse(player.hasProperty(null));

        assertNull(player.putProperty("team", "red"));
        assertNull(player.putProperty("ready", ""));
        assertEquals("red", player.putProperty("team", "blue"));

        assertEquals(2, player.getPropertyCount());
        assertEquals("team", player.getPropertyKey(0));
        assertEquals("blue", player.getPropertyValue(0));
        assertEquals("ready", player.getPropertyKey(1));
        assertEquals("", player.getProperty("ready"));
        assertTrue(player.hasProperty("ready"));

        assertEquals("blue", player.removeProperty("team"));
        assertNull(player.removeProperty("team"));
        assertEquals("ready", player.getPropertyKey(0));
        assertEquals(1, player.getPropertyCount());

        assertThrows(IndexOutOfBoundsException.class, () -> player.getPropertyKey(-1));
        assertThrows(IndexOutOfBoundsException.class, () -> player.getPropertyKey(1));
        assertThrows(IndexOutOfBoundsException.class, () -> player.getPropertyValue(1));

        player.setName("Anna");
        player.setRoundTrip(0.25);

        assertEquals("Anna", player.getName());
        assertEquals(0.25, player.getRoundTrip());
    }

    /**
     * At most 16 properties: a new key is refused once full, a set key can still change.
     */
    @Test
    void testPropertyLimit()
    {
        final PlayerInfo player = new PlayerInfo(1, "Ann", false);
        for (int i = 0; i < PlayerInfo.MAX_PROPERTIES; i++)
        {
            assertTrue(player.canPut("k" + i));
            player.putProperty("k" + i, "v");
        }

        assertFalse(player.canPut("other"));
        assertTrue(player.canPut("k0"));
        assertEquals("v", player.putProperty("k0", "w"));
        assertThrows(IllegalStateException.class, () -> player.putProperty("other", "v"));
        assertEquals(PlayerInfo.MAX_PROPERTIES, player.getPropertyCount());
    }

    /**
     * A list: ordered by id whatever the order of addition, found by id, removed keeping the order, cleared, at most
     * 64 players, the index checks.
     */
    @Test
    void testPlayerList()
    {
        final PlayerList list = new PlayerList();
        final PlayerInfo ann = new PlayerInfo(2, "Ann", false);
        list.add(new PlayerInfo(5, "Cid", false));
        list.add(ann);
        list.add(new PlayerInfo(9, "Dan", false));
        list.add(new PlayerInfo(1, "Bob", true));

        assertEquals(4, list.size());
        assertEquals(1, list.get(0).getId());
        assertSame(ann, list.get(1));
        assertEquals(5, list.get(2).getId());
        assertEquals(9, list.get(3).getId());
        assertSame(ann, list.find(2));
        assertTrue(list.has(9));
        assertFalse(list.has(3));
        assertNull(list.find(3));
        assertThrows(IndexOutOfBoundsException.class, () -> list.get(-1));
        assertThrows(IndexOutOfBoundsException.class, () -> list.get(4));

        assertSame(ann, list.remove(2));
        assertNull(list.remove(2));
        assertEquals(5, list.get(1).getId());
        assertEquals(3, list.size());

        list.clear();

        assertEquals(0, list.size());
        for (int i = 1; i <= ServerConfig.HIGHEST_MAX_PLAYERS; i++)
        {
            list.add(new PlayerInfo(i, "P" + i, false));
        }
        assertTrue(list.isFull());
        final PlayerInfo extra = new PlayerInfo(ServerConfig.HIGHEST_MAX_PLAYERS + 1, "X", false);
        assertThrows(IllegalStateException.class, () -> list.add(extra));
    }

    /**
     * The property rules: keys {@code [a-z][a-z0-9_-]*} of 1 to 32 characters; values of at most 128 UTF-16 code
     * units without unpaired surrogate, empty allowed.
     */
    @Test
    void testPropertyRules()
    {
        assertTrue(Names.isPropertyKey("a"));
        assertTrue(Names.isPropertyKey("team-2_b"));
        assertTrue(Names.isPropertyKey(LONGEST_KEY));
        assertFalse(Names.isPropertyKey(LONGEST_KEY + "k"));
        assertFalse(Names.isPropertyKey(null));
        assertFalse(Names.isPropertyKey(""));
        assertFalse(Names.isPropertyKey("2team"));
        assertFalse(Names.isPropertyKey("_team"));
        assertFalse(Names.isPropertyKey("Team"));
        assertFalse(Names.isPropertyKey("te am"));
        assertFalse(Names.isPropertyKey("téam"));
        assertFalse(Names.isPropertyKey("team:red"));

        assertTrue(Names.isPropertyValue(""));
        assertTrue(Names.isPropertyValue(LONGEST_VALUE));
        assertTrue(Names.isPropertyValue("tab\there"));
        assertTrue(Names.isPropertyValue("😀"));
        assertFalse(Names.isPropertyValue(LONGEST_VALUE + "e"));
        assertFalse(Names.isPropertyValue(null));
        assertFalse(Names.isPropertyValue("\uD83D"));
        assertFalse(Names.isPropertyValue("\uDE00x"));
    }

    /**
     * The round trips on the wire are whole microseconds, clamped to an {@code int}.
     */
    @Test
    void testMicros()
    {
        assertEquals(0, Protocol.micros(0.0));
        assertEquals(250_001, Protocol.micros(0.2500006));
        assertEquals(Integer.MAX_VALUE, Protocol.micros(1e9));
        assertEquals(0.25, Protocol.fromMicros(250_000));
    }

    /**
     * The methods of a listener do nothing by default.
     */
    @Test
    void testListenerDefaults()
    {
        final PlayerListener listener = new PlayerListener()
        {
            // Every method by default
        };
        final PlayerInfo player = new PlayerInfo(1, "Ann", false);

        listener.onPlayerJoined(player);
        listener.onPlayerLeft(player, DisconnectReason.QUIT, "");
        listener.onPlayerRenamed(player, "Bob");
        listener.onPropertyChanged(player, "team", null);
        listener.onNameRefused("Bob", RejectReason.NAME_TAKEN);
        listener.onPropertyRefused("team", "red", "");

        assertEquals("Ann", player.getName());
    }

    /**
     * Listeners: registration checks, delivery in registration order, an event caused by a listener delivered after
     * the current one reached every listener, a listener added during a delivery called from the next event, a
     * failure stopping the delivery and dropping the waiting events.
     */
    @Test
    void testSessionListeners()
    {
        final SessionListeners listeners = new SessionListeners();
        final List<String> calls = new ArrayList<>();
        final PlayerInfo ann = new PlayerInfo(1, "Ann", false);
        final PlayerInfo bob = new PlayerInfo(2, "Bob", false);
        final PlayerListener late = new PlayerListener()
        {
            @Override
            public void onPlayerLeft(PlayerInfo player, DisconnectReason reason, String text)
            {
                calls.add("late left " + player.getName());
            }
        };
        final PlayerListener first = new PlayerListener()
        {
            @Override
            public void onPlayerJoined(PlayerInfo player)
            {
                calls.add("first joined " + player.getName());
                listeners.deliver(PlayerEvent.left(player, DisconnectReason.KICKED, "x"));
                listeners.add(late);
            }

            @Override
            public void onPlayerLeft(PlayerInfo player, DisconnectReason reason, String text)
            {
                calls.add("first left " + player.getName());
            }
        };
        final PlayerListener second = new PlayerListener()
        {
            @Override
            public void onPlayerJoined(PlayerInfo player)
            {
                calls.add("second joined " + player.getName());
            }
        };
        final ConnectionListener connection = new ConnectionListener()
        {
            @Override
            public void onConnected()
            {
                calls.add("connected");
            }
        };

        assertThrows(IllegalArgumentException.class, () -> listeners.add((PlayerListener) null));
        assertThrows(IllegalArgumentException.class, () -> listeners.remove(first));
        assertThrows(IllegalArgumentException.class, () -> listeners.remove(connection));

        listeners.add(first);
        listeners.add(second);
        listeners.add(connection);

        assertThrows(IllegalArgumentException.class, () -> listeners.add(first));
        assertThrows(IllegalArgumentException.class, () -> listeners.add(connection));

        listeners.post(PlayerEvent.joined(ann));
        listeners.post(ConnectionEvent.connected());

        assertTrue(calls.isEmpty());

        listeners.flush();

        assertEquals(List.of("first joined Ann",
                             "second joined Ann",
                             "connected",
                             "first left Ann",
                             "late left Ann"),
                     calls);

        calls.clear();
        listeners.remove(first);
        listeners.remove(late);
        listeners.remove(connection);
        listeners.add(new PlayerListener()
        {
            @Override
            public void onPlayerJoined(PlayerInfo player)
            {
                throw new IllegalStateException("Failure");
            }
        });
        listeners.post(PlayerEvent.joined(bob));
        listeners.post(PlayerEvent.joined(ann));

        assertThrows(IllegalStateException.class, listeners::flush);
        assertEquals(List.of("second joined Bob"), calls);

        listeners.flush();

        assertEquals(List.of("second joined Bob"), calls);
    }
}
