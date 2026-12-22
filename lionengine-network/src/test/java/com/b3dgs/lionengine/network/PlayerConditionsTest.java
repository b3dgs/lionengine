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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test that every peer holds the same player list and receives the same events in the same order under the
 * conditions of the integration test of the feature page (latency 0.1 s, jitter 0.02 s, loss 0.1, duplication 0.05,
 * reordering 0.05), with fixed seeds: joins, properties set by the server and requested by the players, a refused
 * request, renames, a server rename, a kick, a late join and a leave (REQ-NET-007, REQ-NET-008, REQ-NET-009,
 * ADR-0039 section 6, ADR-0108).
 */
final class PlayerConditionsTest
{
    /** Steps given to the clients to join, 5 s. */
    private static final int JOIN_STEPS = 300;
    /** Steps between two actions, 1 s. */
    private static final int ACTION_STEPS = 60;
    /** Steps given to everything to arrive at the end, 10 s. */
    private static final int SETTLE_STEPS = 600;
    /** Refusal text of the validator. */
    private static final String HOST_ONLY = "host only";
    /** Property key set by the server. */
    private static final String TEAM = "team";

    /**
     * Tells whether an event of a client is compared with the events of the server: not a connection change, not a
     * refusal (told to the requester alone), not one of the left events of the end of its own connection.
     *
     * @param event The event.
     * @param end The reason and text of the end of its connection, or {@code null}.
     * @return {@code true} if compared.
     */
    private static boolean isCompared(String event, String end)
    {
        final boolean connection = event.startsWith("CONNECT") || event.startsWith("DISCONNECTED");
        final boolean ending = end != null && event.startsWith("left ") && event.endsWith(end);
        return !connection && !event.contains("refused") && !ending;
    }

    /**
     * Returns the team the server gives a player.
     *
     * @param player The player.
     * @return The team, by the parity of its id.
     */
    private static String team(PlayerInfo player)
    {
        final String team;
        if (player.getId() % 2 == 0)
        {
            team = "blue";
        }
        else
        {
            team = "red";
        }
        return team;
    }

    /**
     * Keeps the comparable events of a client.
     *
     * @param log The log of the client.
     * @param end The reason and text of the end of its connection, or {@code null}.
     * @return The events compared.
     */
    private static List<String> compared(PlayerLog log, String end)
    {
        final List<String> events = new ArrayList<>();
        for (final String event : log.getEvents())
        {
            if (isCompared(event, end))
            {
                events.add(event);
            }
        }
        return events;
    }

    /**
     * Under the conditions, the lists, the server names and the events are the same on every peer; the refusals reach
     * the requester; the round trips are values the server broadcast.
     *
     * @param seed The seed of the conditions.
     */
    @ParameterizedTest
    @ValueSource(longs =
    {
        21L, 22L, 23L
    })
    void testIdenticalLists(long seed)
    {
        final NetworkConditions conditions = new NetworkConditions(0.1, 0.02, 0.1, 0.05, 0.05, seed);
        try (SessionRig rig = new SessionRig(SessionRig.serverConfig(), conditions))
        {
            final NetworkServer server = rig.getServer();
            final ExpectedEvents expected = new ExpectedEvents(server.getPlayers());
            server.addPlayerListener(new PlayerListener()
            {
                @Override
                public void onPlayerJoined(PlayerInfo player)
                {
                    server.setProperty(player.getId(), TEAM, team(player));
                }
            });
            server.addPlayerListener(expected);
            server.setPropertyValidator((player, key, value) -> TEAM.equals(key) ? HOST_ONLY : null);
            final Map<String, PlayerLog> logs = new HashMap<>();
            final Map<String, NetworkClient> clients = new HashMap<>();
            for (final String name : List.of("Ann", "Bob", "Cid"))
            {
                join(rig, name, clients, logs);
            }
            final RoundTrips trips = new RoundTrips(server.getPlayers());
            run(rig, JOIN_STEPS, trips);

            clients.get("Ann").requestProperty("ready", "yes");
            clients.get("Bob").requestProperty(TEAM, "green");
            clients.get("Cid").requestName("Cyd");
            run(rig, ACTION_STEPS, trips);
            server.setProperty(clients.get("Ann").getPlayerId(), "score", "10");
            server.setServerName("Finals");
            clients.get("Bob").requestName("ann");
            clients.get("Bob").requestName("Bobby");
            run(rig, ACTION_STEPS, trips);
            server.kick(clients.get("Cid").getPlayerId(), "Bye");
            join(rig, "Dan", clients, logs);
            run(rig, ACTION_STEPS, trips);
            rig.close(clients.get("Ann"));
            run(rig, SETTLE_STEPS, trips);

            final String list = PlayerLog.describe(server.getPlayers());
            assertEquals(2, server.getPlayers().size());
            assertEquals("Bobby", server.getPlayers().find(clients.get("Bob").getPlayerId()).getName());
            assertEquals("Dan", server.getPlayers().get(1).getName());
            for (int i = 0; i < server.getPlayers().size(); i++)
            {
                final PlayerInfo player = server.getPlayers().get(i);
                assertEquals(team(player), player.getProperty(TEAM));
            }
            for (final String name : List.of("Bob", "Dan"))
            {
                assertEquals(list, PlayerLog.describe(clients.get(name).getPlayers()), name);
                assertEquals("Finals", clients.get(name).getServerName(), name);
                trips.check(clients.get(name).getPlayers());
            }
            assertEquals("DISCONNECTED KICKED Bye", logs.get("Cid").last());
            assertEquals("DISCONNECTED QUIT", logs.get("Ann").last());
            final Map<String, String> ends = Map.of("Ann", "QUIT", "Cid", "KICKED Bye");
            for (final Map.Entry<String, NetworkClient> client : clients.entrySet())
            {
                final String name = client.getKey();
                assertTrue(expected.of(client.getValue().getPlayerId()).size() > 3, name);
                assertEquals(expected.of(client.getValue().getPlayerId()),
                             compared(logs.get(name), ends.get(name)),
                             name);
            }
            assertTrue(logs.get("Bob").getEvents().contains("property refused team green [host only]"));
            assertTrue(logs.get("Bob").getEvents().contains("name refused ann NAME_TAKEN"));
        }
    }

    /**
     * Joins a client.
     *
     * @param rig The rig.
     * @param name The player name.
     * @param clients The clients by name.
     * @param logs The logs by name.
     */
    private static void join(SessionRig rig, String name, Map<String, NetworkClient> clients, Map<String, PlayerLog> logs)
    {
        final NetworkClient client = rig.client(rig.clientConfig(name));
        final PlayerLog log = new PlayerLog();
        client.addConnectionListener(log);
        client.addPlayerListener(log);
        client.connect();
        clients.put(name, client);
        logs.put(name, log);
    }

    /**
     * Runs steps, recording the round trips of the server after each.
     *
     * @param rig The rig.
     * @param steps The number of steps.
     * @param trips The record of the round trips.
     */
    private static void run(SessionRig rig, int steps, RoundTrips trips)
    {
        for (int i = 0; i < steps; i++)
        {
            rig.step();
            trips.sample();
        }
    }

    /**
     * The events every client must receive, built from the events of the server: on its join, a joined event for each
     * player already there in id order then for itself; then every event of the server until its own end.
     */
    private static final class ExpectedEvents implements PlayerListener
    {
        /** Events expected by player id. */
        private final Map<Integer, List<String>> expected = new HashMap<>();
        /** Players connected, whose events are recorded. */
        private final Set<Integer> connected = new HashSet<>();
        /** Formatter of the events. */
        private final PlayerLog format = new PlayerLog();
        /** Player list of the server. */
        private final PlayerList players;

        /**
         * Creates the expectations.
         *
         * @param players The player list of the server.
         */
        ExpectedEvents(PlayerList players)
        {
            this.players = players;
        }

        /**
         * Returns the events expected by a player.
         *
         * @param playerId The player id.
         * @return The events.
         */
        List<String> of(int playerId)
        {
            return expected.get(Integer.valueOf(playerId));
        }

        /**
         * Adds the event just formatted to every connected player.
         */
        private void addToConnected()
        {
            final String event = format.last();
            for (final Integer id : connected)
            {
                expected.get(id).add(event);
            }
        }

        @Override
        public void onPlayerJoined(PlayerInfo player)
        {
            final List<String> events = new ArrayList<>();
            for (int i = 0; i < players.size(); i++)
            {
                if (players.get(i) != player)
                {
                    format.onPlayerJoined(players.get(i));
                    events.add(format.last());
                }
            }
            format.onPlayerJoined(player);
            addToConnected();
            events.add(format.last());
            expected.put(Integer.valueOf(player.getId()), events);
            connected.add(Integer.valueOf(player.getId()));
        }

        @Override
        public void onPlayerLeft(PlayerInfo player, DisconnectReason reason, String text)
        {
            connected.remove(Integer.valueOf(player.getId()));
            format.onPlayerLeft(player, reason, text);
            addToConnected();
        }

        @Override
        public void onPlayerRenamed(PlayerInfo player, String previousName)
        {
            format.onPlayerRenamed(player, previousName);
            addToConnected();
        }

        @Override
        public void onPropertyChanged(PlayerInfo player, String key, String previousValue)
        {
            format.onPropertyChanged(player, key, previousValue);
            addToConnected();
        }
    }

    /**
     * The round trips the server held, by player id.
     */
    private static final class RoundTrips
    {
        /** Values by player id. */
        private final Map<Integer, Set<Double>> values = new HashMap<>();
        /** Player list of the server. */
        private final PlayerList players;

        /**
         * Creates the record.
         *
         * @param players The player list of the server.
         */
        RoundTrips(PlayerList players)
        {
            this.players = players;
        }

        /**
         * Samples the current round trips of the server.
         */
        void sample()
        {
            for (int i = 0; i < players.size(); i++)
            {
                final PlayerInfo player = players.get(i);
                values.computeIfAbsent(Integer.valueOf(player.getId()), id -> new HashSet<>())
                      .add(Double.valueOf(player.getRoundTrip()));
            }
        }

        /**
         * Checks that the round trips of a client are values of the server, measured.
         *
         * @param list The list of a client.
         */
        void check(PlayerList list)
        {
            for (int i = 0; i < list.size(); i++)
            {
                final PlayerInfo player = list.get(i);
                assertTrue(player.getRoundTrip() > 0.0, player::getName);
                assertTrue(values.get(Integer.valueOf(player.getId())).contains(Double.valueOf(player.getRoundTrip())),
                           player::getName);
            }
        }
    }
}
