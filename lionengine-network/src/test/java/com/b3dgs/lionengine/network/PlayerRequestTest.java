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
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Test the properties and the names of the players: set and removed by the server, requested by the players and
 * checked by the {@link PropertyValidator} or like a join, refusals told to the requester alone, and every limit
 * (REQ-NET-008, REQ-NET-009, ADR-0039 section 6, ADR-0108).
 */
final class PlayerRequestTest
{
    /** Steps that deliver everything over a loopback network. */
    private static final int SETTLE = 3;
    /** Longest key. */
    private static final String LONGEST_KEY = "k".repeat(PlayerInfo.MAX_KEY_LENGTH);
    /** Longest value. */
    private static final String LONGEST_VALUE = "é".repeat(PlayerInfo.MAX_VALUE_LENGTH);
    /** A text of 129 characters. */
    private static final String LONG_TEXT = "t".repeat(Protocol.MAX_TEXT + 1);
    /** Property key of the tests. */
    private static final String TEAM = "team";
    /** Property key of the tests. */
    private static final String READY = "ready";

    /** Rig. */
    private SessionRig rig;
    /** Server. */
    private NetworkServer server;
    /** Events of the server. */
    private PlayerLog serverLog;
    /** Events of Ann. */
    private PlayerLog annLog;
    /** Events of Bob. */
    private PlayerLog bobLog;
    /** Ann, player 1. */
    private NetworkClient ann;
    /** Bob, player 2. */
    private NetworkClient bob;

    /**
     * Joins Ann and Bob, each with a listener of every event.
     */
    @BeforeEach
    void before()
    {
        rig = new SessionRig();
        server = rig.getServer();
        serverLog = new PlayerLog();
        server.addPlayerListener(serverLog);
        annLog = new PlayerLog();
        ann = join("Ann", annLog);
        bobLog = new PlayerLog();
        bob = join("Bob", bobLog);
        serverLog.clear();
        annLog.clear();
        bobLog.clear();
    }

    /**
     * Closes the rig.
     */
    @AfterEach
    void after()
    {
        rig.close();
    }

    /**
     * Joins a client and lets its list arrive.
     *
     * @param name The player name.
     * @param log The listener of every event of the client.
     * @return The client.
     */
    private NetworkClient join(String name, PlayerLog log)
    {
        final NetworkClient client = rig.client(rig.clientConfig(name));
        client.addConnectionListener(log);
        client.addPlayerListener(log);
        client.connect();
        rig.run(SETTLE);
        return client;
    }

    /**
     * Checks that every peer holds the list of the server.
     */
    private void assertIdentical()
    {
        final String expected = PlayerLog.describe(server.getPlayers());
        assertEquals(expected, PlayerLog.describe(ann.getPlayers()));
        assertEquals(expected, PlayerLog.describe(bob.getPlayers()));
    }

    /**
     * The server sets, changes and removes properties: reported at once on the server and on every client after
     * delivery; nothing for a change that changes nothing; the order of first setting kept.
     */
    @Test
    void testServerProperties()
    {
        server.setProperty(1, TEAM, "red");
        server.setProperty(1, READY, "");
        server.setProperty(1, TEAM, "blue");
        server.setProperty(1, TEAM, "blue");
        server.removeProperty(1, READY);
        server.removeProperty(1, READY);
        server.setProperty(2, LONGEST_KEY, LONGEST_VALUE);

        final List<String> expected = List.of("property 1 team null red",
                                              "property 1 ready null ",
                                              "property 1 team red blue",
                                              "property 1 ready  null",
                                              "property 2 " + LONGEST_KEY + " null " + LONGEST_VALUE);
        assertEquals(expected, serverLog.getEvents());

        rig.run(SETTLE);

        assertEquals(expected, annLog.getEvents());
        assertEquals(expected, bobLog.getEvents());
        assertIdentical();
        assertEquals("blue", ann.getPlayers().find(1).getProperty(TEAM));
    }

    /**
     * The limits of the properties set by the server.
     */
    @Test
    void testServerPropertyLimits()
    {
        for (int i = 0; i < PlayerInfo.MAX_PROPERTIES; i++)
        {
            server.setProperty(1, "k" + i, "v");
        }

        assertThrows(IllegalArgumentException.class, () -> server.setProperty(1, "other", "v"));
        assertThrows(IllegalArgumentException.class, () -> server.setProperty(3, TEAM, "v"));
        assertThrows(IllegalArgumentException.class, () -> server.setProperty(2, "Team", "v"));
        assertThrows(IllegalArgumentException.class, () -> server.setProperty(2, null, "v"));
        assertThrows(IllegalArgumentException.class, () -> server.setProperty(2, LONGEST_KEY + "k", "v"));
        assertThrows(IllegalArgumentException.class, () -> server.setProperty(2, TEAM, null));
        assertThrows(IllegalArgumentException.class, () -> server.setProperty(2, TEAM, LONGEST_VALUE + "e"));
        assertThrows(IllegalArgumentException.class, () -> server.setProperty(2, TEAM, "\uDE00"));
        assertThrows(IllegalArgumentException.class, () -> server.removeProperty(2, "2team"));
        assertThrows(IllegalArgumentException.class, () -> server.removeProperty(3, TEAM));

        server.setProperty(1, "k0", "w");
        rig.run(SETTLE);

        assertEquals(PlayerInfo.MAX_PROPERTIES, ann.getPlayers().find(1).getPropertyCount());
        assertIdentical();

        server.close();

        assertThrows(IllegalStateException.class, () -> server.setProperty(1, TEAM, "v"));
        assertThrows(IllegalStateException.class, () -> server.removeProperty(1, TEAM));
    }

    /**
     * A property requested by a player without validator is applied for everyone; a removal too; a request that
     * changes nothing is ignored.
     */
    @Test
    void testRequestedProperty()
    {
        ann.requestProperty(READY, "yes");
        rig.run(SETTLE);
        ann.requestProperty(READY, "yes");
        ann.requestProperty("absent", null);
        rig.run(SETTLE);
        ann.requestProperty(READY, null);
        rig.run(SETTLE);

        final List<String> expected = List.of("property 1 ready null yes", "property 1 ready yes null");
        assertEquals(expected, serverLog.getEvents());
        assertEquals(expected, annLog.getEvents());
        assertEquals(expected, bobLog.getEvents());
        assertIdentical();
    }

    /**
     * The validator receives the player, the key and the value; its refusal and its text reach the requester alone; a
     * request beyond 16 properties is refused with no text without asking it; a text over 128 characters fails the
     * update of the server.
     */
    @Test
    void testValidator()
    {
        final List<String> calls = new ArrayList<>();
        server.setPropertyValidator((player, key, value) ->
        {
            calls.add(player.getName() + " " + key + " " + value);
            final String refusal;
            if (TEAM.equals(key))
            {
                refusal = "Teams are set by the host";
            }
            else
            {
                refusal = null;
            }
            return refusal;
        });
        bob.requestProperty(TEAM, "red");
        bob.requestProperty(READY, "yes");
        rig.run(SETTLE);

        assertEquals(List.of("Bob team red", "Bob ready yes"), calls);
        assertEquals(List.of("property refused team red [Teams are set by the host]", "property 2 ready null yes"),
                     bobLog.getEvents());
        assertEquals(List.of("property 2 ready null yes"), annLog.getEvents());
        assertEquals(List.of("property 2 ready null yes"), serverLog.getEvents());

        for (int i = 1; i < PlayerInfo.MAX_PROPERTIES; i++)
        {
            server.setProperty(2, "k" + i, "v");
        }
        rig.run(SETTLE);
        bobLog.clear();
        calls.clear();
        bob.requestProperty("other", "v");
        bob.requestProperty(READY, null);
        rig.run(SETTLE);

        assertEquals(List.of("Bob ready null"), calls);
        assertEquals(List.of("property refused other v []", "property 2 ready yes null"), bobLog.getEvents());

        server.setPropertyValidator(null);
        bob.requestProperty("other", "v");
        rig.run(SETTLE);

        assertEquals("v", server.getPlayers().find(2).getProperty("other"));

        server.setPropertyValidator((player, key, value) -> LONG_TEXT);
        bob.requestProperty("k1", "w");
        rig.getTime().advance(SessionRig.STEP);
        bob.update();

        assertThrows(IllegalStateException.class, server::update);
    }

    /**
     * A refused removal reaches the requester with no value.
     */
    @Test
    void testRefusedRemoval()
    {
        server.setProperty(1, TEAM, "red");
        server.setPropertyValidator((player, key, value) -> "");
        ann.requestProperty(TEAM, null);
        rig.run(SETTLE);

        assertEquals(List.of("property 1 team null red", "property refused team null []"), annLog.getEvents());
        assertEquals("red", server.getPlayers().find(1).getProperty(TEAM));
    }

    /**
     * The checks of a property request on the client.
     */
    @Test
    void testRequestChecks()
    {
        assertThrows(IllegalArgumentException.class, () -> ann.requestProperty(null, "v"));
        assertThrows(IllegalArgumentException.class, () -> ann.requestProperty("Team", "v"));
        assertThrows(IllegalArgumentException.class, () -> ann.requestProperty(LONGEST_KEY + "k", "v"));
        assertThrows(IllegalArgumentException.class, () -> ann.requestProperty(TEAM, LONGEST_VALUE + "e"));
        assertThrows(IllegalArgumentException.class, () -> ann.requestProperty(TEAM, "\uD800"));
        assertThrows(IllegalArgumentException.class, () -> ann.requestName(null));
        assertThrows(IllegalArgumentException.class, () -> ann.requestName(LONG_TEXT));
        assertThrows(IllegalArgumentException.class, () -> ann.requestName("\uD800"));

        ann.requestProperty(LONGEST_KEY, LONGEST_VALUE);
        ann.requestName(" ".repeat(Protocol.MAX_TEXT));
        rig.close(ann);

        assertThrows(IllegalStateException.class, () -> ann.requestProperty(TEAM, "v"));
        assertThrows(IllegalStateException.class, () -> ann.requestName("Ann"));

        final NetworkClient idle = rig.client(rig.clientConfig("Cid"));

        assertThrows(IllegalStateException.class, () -> idle.requestProperty(TEAM, "v"));
        assertThrows(IllegalStateException.class, () -> idle.requestName("Cid"));
    }

    /**
     * Renames: applied for everyone, trimmed; a name taken ignoring case or invalid is refused to the requester alone;
     * the current name changes nothing, another case of it is a rename; the old name is free again.
     */
    @Test
    void testRename()
    {
        bob.requestName("  Robert ");
        rig.run(SETTLE);
        bob.requestName("ANN");
        bob.requestName("   ");
        bob.requestName("n".repeat(ServerConfig.MAX_NAME_LENGTH + 1));
        bob.requestName("Ro\u0007b");
        bob.requestName("Robert");
        rig.run(SETTLE);
        bob.requestName("ROBERT");
        rig.run(SETTLE);

        assertEquals(List.of("renamed 2 Bob Robert", "renamed 2 Robert ROBERT"), serverLog.getEvents());
        assertEquals(List.of("renamed 2 Bob Robert", "renamed 2 Robert ROBERT"), annLog.getEvents());
        assertEquals(List.of("renamed 2 Bob Robert",
                             "name refused ANN NAME_TAKEN",
                             "name refused     NAME_INVALID",
                             "name refused " + "n".repeat(ServerConfig.MAX_NAME_LENGTH + 1) + " NAME_INVALID",
                             "name refused Ro\u0007b NAME_INVALID",
                             "renamed 2 Robert ROBERT"),
                     bobLog.getEvents());
        assertIdentical();

        final PlayerLog cidLog = new PlayerLog();
        join("Bob", cidLog);
        final PlayerLog danLog = new PlayerLog();
        join("robert", danLog);

        assertEquals("joined 3 Bob", cidLog.last());
        assertEquals("DISCONNECTED NAME_TAKEN", danLog.last());
    }
}
