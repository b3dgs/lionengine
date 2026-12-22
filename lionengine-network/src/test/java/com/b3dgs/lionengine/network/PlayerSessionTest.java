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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Test the players of the sessions over a loopback network: joins and the initial list, the host flag, leaves, kicks,
 * closed joining, the server name, the shutdown, the timeout, the round trips and the order of the events on every
 * peer (REQ-NET-007, REQ-NET-009, ADR-0039 section 6, ADR-0108).
 */
final class PlayerSessionTest
{
    /** Steps that deliver everything over a loopback network. */
    private static final int SETTLE = 3;
    /** Steps of one second. */
    private static final int SECOND = 60;
    /** Steps of the default timeout and one more, 10 s. */
    private static final int TIMEOUT_STEPS = 602;
    /** Port of the host transport. */
    private static final int HOST_PORT = UdpTransport.DEFAULT_PORT + 1;
    /** A text of 129 characters. */
    private static final String LONG_TEXT = "t".repeat(Protocol.MAX_TEXT + 1);

    /** Rig. */
    private SessionRig rig;
    /** Events of the server. */
    private PlayerLog serverLog;

    /**
     * Creates the rig, with a player listener on the server.
     */
    @BeforeEach
    void before()
    {
        rig = new SessionRig();
        serverLog = new PlayerLog();
        rig.getServer().addPlayerListener(serverLog);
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
     * Joins: the server reports each player, a client receives the players already there then itself, and every list
     * is the same, ordered by id.
     */
    @Test
    void testJoin()
    {
        final PlayerLog ann = new PlayerLog();
        final PlayerLog bob = new PlayerLog();
        final NetworkClient annClient = join("Ann", ann);
        final NetworkClient bobClient = join("Bob", bob);
        final NetworkClient cidClient = join("Cid", new PlayerLog());

        assertEquals(List.of("joined 1 Ann", "joined 2 Bob", "joined 3 Cid"), serverLog.getEvents());
        assertEquals(List.of("CONNECTING", "CONNECTED", "joined 1 Ann", "joined 2 Bob", "joined 3 Cid"),
                     ann.getEvents());
        assertEquals(List.of("CONNECTING", "CONNECTED", "joined 1 Ann", "joined 2 Bob", "joined 3 Cid"),
                     bob.getEvents());
        final String expected = "1 Ann {} 2 Bob {} 3 Cid {} ";
        assertEquals(expected, PlayerLog.describe(rig.getServer().getPlayers()));
        assertEquals(expected, PlayerLog.describe(annClient.getPlayers()));
        assertEquals(expected, PlayerLog.describe(bobClient.getPlayers()));
        assertEquals(expected, PlayerLog.describe(cidClient.getPlayers()));
        assertEquals(3, rig.getServer().getConnectionCount());
    }

    /**
     * The players joining through a host transport have the host flag on every peer, the others not; the transport
     * checks.
     */
    @Test
    void testHostFlag()
    {
        final Transport hostTransport = rig.open(HOST_PORT);
        rig.getServer().addHostTransport(hostTransport);
        final NetworkClient host = rig.client(new ClientConfig(hostTransport.getLocalAddress(),
                                                               "Host",
                                                               SessionRig.GAME,
                                                               SessionRig.VERSION),
                                              rig.open(UdpTransport.EPHEMERAL_PORT));
        host.connect();
        rig.run(SETTLE);
        final NetworkClient guest = join("Guest", new PlayerLog());

        final String expected = "1 Host host {} 2 Guest {} ";
        assertEquals(expected, PlayerLog.describe(rig.getServer().getPlayers()));
        assertEquals(expected, PlayerLog.describe(host.getPlayers()));
        assertEquals(expected, PlayerLog.describe(guest.getPlayers()));
        assertEquals(List.of("joined 1 Host host", "joined 2 Guest"), serverLog.getEvents());

        final NetworkServer server = rig.getServer();
        assertThrows(IllegalArgumentException.class, () -> server.addHostTransport(null));
        assertThrows(IllegalArgumentException.class, () -> server.addHostTransport(hostTransport));
        final Transport other = rig.open(HOST_PORT + 1);
        server.close();
        assertThrows(IllegalStateException.class, () -> server.addHostTransport(other));
        other.close();
    }

    /**
     * A player who quits is reported left with {@link DisconnectReason#QUIT} everywhere; the client that quits reports
     * every player left, then its own disconnection.
     */
    @Test
    void testQuit()
    {
        final PlayerLog ann = new PlayerLog();
        final PlayerLog bob = new PlayerLog();
        final NetworkClient annClient = join("Ann", ann);
        final NetworkClient bobClient = join("Bob", bob);
        bob.clear();

        rig.close(bobClient);

        assertEquals(List.of("left 1 QUIT", "left 2 QUIT", "DISCONNECTED QUIT"), bob.getEvents());
        assertEquals(0, bobClient.getPlayers().size());

        rig.run(SETTLE);

        assertEquals("left 2 QUIT", serverLog.last());
        assertEquals("left 2 QUIT", ann.last());
        assertEquals("1 Ann {} ", PlayerLog.describe(annClient.getPlayers()));
        assertEquals("1 Ann {} ", PlayerLog.describe(rig.getServer().getPlayers()));
    }

    /**
     * A kicked player receives the text, is reported left with {@link DisconnectReason#KICKED} and the text everywhere,
     * on the server at once; the kick checks.
     */
    @Test
    void testKick()
    {
        final PlayerLog ann = new PlayerLog();
        final PlayerLog bob = new PlayerLog();
        final NetworkClient annClient = join("Ann", ann);
        final NetworkClient bobClient = join("Bob", bob);
        bob.clear();
        final NetworkServer server = rig.getServer();

        assertThrows(IllegalArgumentException.class, () -> server.kick(3, ""));
        assertThrows(IllegalArgumentException.class, () -> server.kick(2, null));
        assertThrows(IllegalArgumentException.class, () -> server.kick(2, LONG_TEXT));
        assertThrows(IllegalArgumentException.class, () -> server.kick(2, "\uD800"));

        server.kick(2, "AFK");

        assertEquals("left 2 KICKED AFK", serverLog.last());
        assertEquals(1, server.getConnectionCount());
        assertEquals("1 Ann {} ", PlayerLog.describe(server.getPlayers()));

        rig.run(SETTLE);

        assertEquals("left 2 KICKED AFK", ann.last());
        assertEquals("1 Ann {} ", PlayerLog.describe(annClient.getPlayers()));
        assertEquals(List.of("left 1 KICKED AFK", "left 2 KICKED AFK", "DISCONNECTED KICKED AFK"), bob.getEvents());
        assertEquals(ConnectionState.DISCONNECTED, bobClient.getState());

        server.close();

        assertThrows(IllegalStateException.class, () -> server.kick(1, ""));
    }

    /**
     * Closing joining refuses new players with {@link RejectReason#NOT_JOINABLE} and keeps the others; opening it
     * again accepts them.
     */
    @Test
    void testJoinable()
    {
        final NetworkClient annClient = join("Ann", new PlayerLog());
        rig.getServer().setJoinable(false);
        final PlayerLog bob = new PlayerLog();
        final NetworkClient bobClient = join("Bob", bob);

        assertEquals("DISCONNECTED NOT_JOINABLE", bob.last());
        assertEquals("1 Ann {} ", PlayerLog.describe(annClient.getPlayers()));
        assertEquals(List.of("joined 1 Ann"), serverLog.getEvents());

        rig.getServer().setJoinable(true);
        bobClient.connect();
        rig.run(SETTLE);

        assertEquals("1 Ann {} 2 Bob {} ", PlayerLog.describe(annClient.getPlayers()));
        assertEquals("1 Ann {} 2 Bob {} ", PlayerLog.describe(bobClient.getPlayers()));
    }

    /**
     * The server name: trimmed, sent to every client and to the clients accepted later; the name checks.
     */
    @Test
    void testServerName()
    {
        final NetworkServer server = rig.getServer();
        final NetworkClient annClient = join("Ann", new PlayerLog());

        assertEquals(SessionRig.SERVER_NAME, server.getServerName());
        assertEquals(SessionRig.SERVER_NAME, annClient.getServerName());

        server.setServerName("  Final round ");
        server.setServerName("Final round");

        assertEquals("Final round", server.getServerName());
        assertEquals(SessionRig.SERVER_NAME, server.getConfig().getServerName());

        rig.run(SETTLE);
        final NetworkClient bobClient = join("Bob", new PlayerLog());

        assertEquals("Final round", annClient.getServerName());
        assertEquals("Final round", bobClient.getServerName());
        assertThrows(IllegalArgumentException.class, () -> server.setServerName(null));
        assertThrows(IllegalArgumentException.class, () -> server.setServerName("  "));
        final String longName = "n".repeat(ServerConfig.MAX_NAME_LENGTH + 1);
        assertThrows(IllegalArgumentException.class, () -> server.setServerName(longName));
        assertThrows(IllegalArgumentException.class, () -> server.setServerName("a\nb"));

        server.close();

        assertThrows(IllegalStateException.class, () -> server.setServerName("Other"));
    }

    /**
     * The shutdown reports every player left with {@link DisconnectReason#SERVER_SHUTDOWN}, on the server at once and
     * on each client before its disconnection.
     */
    @Test
    void testShutdown()
    {
        final PlayerLog ann = new PlayerLog();
        final NetworkClient annClient = join("Ann", ann);
        join("Bob", new PlayerLog());
        ann.clear();

        rig.getServer().close();

        assertEquals("left 2 SERVER_SHUTDOWN", serverLog.last());
        assertEquals(0, rig.getServer().getPlayers().size());

        rig.setServerRunning(false);
        rig.run(SETTLE);

        assertEquals(List.of("left 1 SERVER_SHUTDOWN", "left 2 SERVER_SHUTDOWN", "DISCONNECTED SERVER_SHUTDOWN"),
                     ann.getEvents());
        assertEquals(0, annClient.getPlayers().size());
    }

    /**
     * A silent client is reported left with {@link DisconnectReason#TIMEOUT} to the others.
     */
    @Test
    void testTimeout()
    {
        final PlayerLog ann = new PlayerLog();
        join("Ann", ann);
        final NetworkClient bobClient = join("Bob", new PlayerLog());
        rig.freeze(bobClient);
        rig.run(TIMEOUT_STEPS);

        assertEquals("left 2 TIMEOUT", serverLog.last());
        assertEquals("left 2 TIMEOUT", ann.last());
        bobClient.close();
    }

    /**
     * The round trips are broadcast once per second: every client holds the values of the server, in whole
     * microseconds; a client that joins later receives them with the list.
     */
    @Test
    void testRoundTrips()
    {
        final NetworkClient annClient = join("Ann", new PlayerLog());
        final NetworkClient bobClient = join("Bob", new PlayerLog());

        assertEquals(0.0, annClient.getPlayers().get(0).getRoundTrip());

        rig.run(SECOND * 2);
        final String expected = PlayerLog.describeRoundTrips(rig.getServer().getPlayers());
        final double annTrip = rig.getServer().getPlayers().get(0).getRoundTrip();

        assertTrue(annTrip > 0.0, () -> "Round trip " + annTrip);
        assertEquals(annTrip, Protocol.fromMicros(Protocol.micros(rig.getServer().getStats(1).getRoundTrip())), 0.01);
        assertEquals(expected, PlayerLog.describeRoundTrips(annClient.getPlayers()));
        assertEquals(expected, PlayerLog.describeRoundTrips(bobClient.getPlayers()));

        final NetworkClient cidClient = join("Cid", new PlayerLog());

        assertTrue(PlayerLog.describeRoundTrips(cidClient.getPlayers()).startsWith(expected));

        rig.run(SECOND);
        final String later = PlayerLog.describeRoundTrips(rig.getServer().getPlayers());

        assertNotEquals(expected, later);
        assertEquals(later, PlayerLog.describeRoundTrips(cidClient.getPlayers()));
    }

    /**
     * An event caused by a listener is delivered after the current one reached every listener: a player kicked when
     * it joins is reported joined then left to every server listener; a client that connects again from its
     * disconnection reports the left events, the disconnection, then the new attempt.
     */
    @Test
    void testNestedEvents()
    {
        final PlayerLog second = new PlayerLog();
        rig.getServer().addPlayerListener(new PlayerListener()
        {
            @Override
            public void onPlayerJoined(PlayerInfo player)
            {
                if ("Bob".equals(player.getName()))
                {
                    rig.getServer().kick(player.getId(), "No Bob");
                }
            }
        });
        rig.getServer().addPlayerListener(second);
        final PlayerLog ann = new PlayerLog();
        final NetworkClient annClient = join("Ann", ann);
        final PlayerLog bob = new PlayerLog();
        final NetworkClient bobClient = join("Bob", bob);

        assertEquals(List.of("joined 1 Ann", "joined 2 Bob", "left 2 KICKED No Bob"), second.getEvents());
        assertEquals(List.of("CONNECTING", "CONNECTED", "joined 1 Ann", "joined 2 Bob", "left 2 KICKED No Bob"),
                     ann.getEvents());
        assertEquals("DISCONNECTED KICKED No Bob", bob.last());
        assertEquals(1, rig.getServer().getConnectionCount());
        assertEquals(ConnectionState.DISCONNECTED, bobClient.getState());

        ann.clear();
        annClient.addConnectionListener(new ConnectionListener()
        {
            @Override
            public void onDisconnected(DisconnectReason reason, String text)
            {
                if (reason == DisconnectReason.KICKED)
                {
                    annClient.connect();
                }
            }
        });
        rig.getServer().kick(1, "Again");
        rig.run(1);

        assertEquals(List.of("left 1 KICKED Again", "DISCONNECTED KICKED Again", "CONNECTING"),
                     ann.getEvents().subList(0, 3));
    }

    /**
     * The listener registration checks on both sessions; a removed listener receives nothing.
     */
    @Test
    void testListenerRegistration()
    {
        final NetworkServer server = rig.getServer();
        final NetworkClient client = rig.client(rig.clientConfig("Ann"));
        final PlayerLog log = new PlayerLog();

        assertThrows(IllegalArgumentException.class, () -> server.addPlayerListener(null));
        assertThrows(IllegalArgumentException.class, () -> server.addPlayerListener(serverLog));
        assertThrows(IllegalArgumentException.class, () -> server.removePlayerListener(log));
        assertThrows(IllegalArgumentException.class, () -> client.addPlayerListener(null));
        assertThrows(IllegalArgumentException.class, () -> client.removePlayerListener(log));

        client.addPlayerListener(log);
        client.removePlayerListener(log);
        server.removePlayerListener(serverLog);
        client.connect();
        rig.run(SETTLE);

        assertTrue(log.getEvents().isEmpty());
        assertTrue(serverLog.getEvents().isEmpty());
        assertEquals(1, client.getPlayers().size());
        assertFalse(client.getPlayers().get(0).isHost());
    }
}
