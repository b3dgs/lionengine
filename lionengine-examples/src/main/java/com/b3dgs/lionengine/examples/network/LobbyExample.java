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
package com.b3dgs.lionengine.examples.network;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.NetworkConditions;
import com.b3dgs.lionengine.network.NetworkServer;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.PlayerInfo;
import com.b3dgs.lionengine.network.PlayerList;
import com.b3dgs.lionengine.network.PlayerListener;
import com.b3dgs.lionengine.network.PropertyValidator;
import com.b3dgs.lionengine.network.RejectReason;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;

/**
 * A lobby: lists the players of a hosted session, assigns teams, lets players get ready and rename themselves,
 * refuses what the host keeps for itself, renames the server and kicks a player (REQ-NET-007, REQ-NET-008,
 * REQ-NET-009, ADR-0108).
 *
 * <p>
 * The host runs a {@link NetworkServer} and its own {@link NetworkClient}, which joins through the loopback transport
 * added with {@link NetworkServer#addHostTransport(Transport)}, so that its player has the host flag on every peer.
 * Then two guests, Ann then Bob, join over a "LAN" with latency, jitter and loss ({@link LobbyExample#LAN}). A server
 * {@link PlayerListener} gives each player a team property when it joins; a {@link PropertyValidator} accepts the
 * {@code ready} property with {@code yes} or {@code no} and refuses every other request with a text. Ann gets ready;
 * Bob asks for another team (refused with the text, told to Bob alone), for Ann's name in capitals (refused with
 * {@link RejectReason#NAME_TAKEN}), then for a free name (renamed on every peer); the server renames itself; Ann's
 * list is the same as everyone's; finally the server kicks Bob with a text. Ann's lobby shows every change from
 * {@link PlayerListener} events. Each step of {@value JoinExample#STEPS_PER_SECOND} per second updates every session
 * once, and the time is a {@link NetworkTime} the run advances itself, so that a run gives the same result for the
 * same conditions.
 * </p>
 *
 * @since 11.0.0
 */
public final class LobbyExample
{
    /** A LAN with some latency, jitter and loss, both ways. */
    public static final NetworkConditions LAN = JoinConfigs.LAN;

    /** Nanoseconds per second. */
    private static final double NANOS_PER_SECOND = 1e9;
    /** Duration of one step, in nanoseconds. */
    private static final long STEP_NANOS = Math.round(NANOS_PER_SECOND / JoinExample.STEPS_PER_SECOND);
    /** Steps waited after each action: 1 s. */
    private static final int WAIT_STEPS = 60;
    /** Property of the team, set by the server. */
    private static final String TEAM = "team";
    /** Property of the readiness, requested by the players. */
    private static final String READY = "ready";
    /** Refusal text of the validator. */
    private static final String HOST_ONLY = "Set by the host";
    /** Ready value. */
    private static final String YES = "yes";
    /** Not ready value. */
    private static final String NO = "no";
    /** Mark of the host's player. */
    private static final String HOST_MARK = " (host)";

    /**
     * Runs the example.
     *
     * @param lan The conditions of the LAN, applied to what each LAN transport receives.
     * @return The outcome.
     */
    public static LobbyResult run(NetworkConditions lan)
    {
        final long[] now = new long[1];
        final NetworkTime time = () -> now[0];
        final LoopbackNetwork local = new LoopbackNetwork();
        final LoopbackNetwork network = new LoopbackNetwork();
        final Transport serverLocal = local.open(UdpTransport.DEFAULT_PORT);
        final Transport serverLan = JoinConfigs.conditioned(network.open(UdpTransport.DEFAULT_PORT), lan, time);
        try (NetworkServer server = new NetworkServer(JoinConfigs.server(), serverLan, time);
             NetworkClient host = new NetworkClient(JoinConfigs.client(serverLocal.getLocalAddress(), "Host"),
                                                    local.open(UdpTransport.EPHEMERAL_PORT),
                                                    time);
             NetworkClient ann = new NetworkClient(JoinConfigs.client(serverLan.getLocalAddress(), "Ann"),
                                                   JoinConfigs.conditioned(network.open(0), lan, time),
                                                   time);
             NetworkClient bob = new NetworkClient(JoinConfigs.client(serverLan.getLocalAddress(), "Bob"),
                                                   JoinConfigs.conditioned(network.open(0), lan, time),
                                                   time))
        {
            configure(server, serverLocal);
            return play(now, server, host, ann, bob);
        }
    }

    /**
     * Configures the server: the host transport, the team of each player when it joins, the validator.
     *
     * @param server The server.
     * @param local The transport of the host's own client.
     */
    private static void configure(NetworkServer server, Transport local)
    {
        server.addHostTransport(local);
        server.addPlayerListener(new PlayerListener()
        {
            @Override
            public void onPlayerJoined(PlayerInfo player)
            {
                server.setProperty(player.getId(), TEAM, team(player));
            }
        });
        server.setPropertyValidator(LobbyExample::validate);
    }

    /**
     * Joins the host's client then the guests one after the other, plays the lobby actions and kicks Bob.
     *
     * @param now The time holder, in nanoseconds.
     * @param server The server.
     * @param host The host's own client.
     * @param ann The first guest.
     * @param bob The second guest.
     * @return The outcome.
     */
    private static LobbyResult play(long[] now,
                                      NetworkServer server,
                                      NetworkClient host,
                                      NetworkClient ann,
                                      NetworkClient bob)
    {
        final LobbyListener annLobby = new LobbyListener();
        final LobbyListener bobLobby = new LobbyListener();
        ann.addPlayerListener(annLobby);
        bob.addPlayerListener(bobLobby);
        bob.addConnectionListener(bobLobby);
        final NetworkClient[] clients =
        {
            host, ann, bob
        };
        host.connect();
        steps(now, server, clients);
        ann.connect();
        steps(now, server, clients);
        bob.connect();
        steps(now, server, clients);

        ann.requestProperty(READY, YES);
        bob.requestProperty(TEAM, "green");
        bob.requestName("ANN");
        steps(now, server, clients);
        bob.requestName("Robert");
        server.setServerName("Finals");
        steps(now, server, clients);

        final List<String> players = describe(ann.getPlayers());
        final boolean identical = players.equals(describe(server.getPlayers()))
                                  && players.equals(describe(host.getPlayers()))
                                  && players.equals(describe(bob.getPlayers()));
        server.kick(bob.getPlayerId(), "AFK");
        steps(now, server, clients);
        return new LobbyResult(players,
                                 identical,
                                 bobLobby.getNameRefusal(),
                                 bobLobby.getPropertyRefusal(),
                                 new ArrayList<>(annLobby.getLines()),
                                 ann.getServerName(),
                                 bobLobby.getEnd());
    }

    /**
     * Returns the team of a player: alternating by id.
     *
     * @param player The player.
     * @return The team.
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
     * Validates the property requests: the readiness only, {@code yes} or {@code no}.
     *
     * @param player The player.
     * @param key The key.
     * @param value The value, or {@code null} for a removal.
     * @return {@code null} to accept, otherwise the refusal text.
     */
    private static String validate(PlayerInfo player, String key, String value)
    {
        String refusal = HOST_ONLY;
        if (READY.equals(key) && (YES.equals(value) || NO.equals(value)))
        {
            refusal = null;
        }
        return refusal;
    }

    /**
     * Describes a list: one line per player in id order.
     *
     * @param players The list.
     * @return The lines.
     */
    private static List<String> describe(PlayerList players)
    {
        final List<String> lines = new ArrayList<>();
        for (int i = 0; i < players.size(); i++)
        {
            final PlayerInfo player = players.get(i);
            final StringBuilder line = new StringBuilder();
            line.append(player.getId()).append(' ').append(player.getName());
            if (player.isHost())
            {
                line.append(HOST_MARK);
            }
            for (int p = 0; p < player.getPropertyCount(); p++)
            {
                line.append(' ').append(player.getPropertyKey(p)).append('=').append(player.getPropertyValue(p));
            }
            lines.add(line.toString());
        }
        return lines;
    }

    /**
     * Runs one second of steps: advances the time, then updates the server and the clients.
     *
     * @param now The time holder, in nanoseconds.
     * @param server The server.
     * @param clients The clients.
     */
    private static void steps(long[] now, NetworkServer server, NetworkClient... clients)
    {
        for (int step = 0; step < WAIT_STEPS; step++)
        {
            now[0] += STEP_NANOS;
            server.update();
            for (final NetworkClient client : clients)
            {
                client.update();
            }
        }
    }

    /**
     * Private constructor.
     */
    private LobbyExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs the example over the {@link #LAN} conditions and logs its outcome.
     *
     * @param args Unused.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);

        final LobbyResult result = run(LAN);
        log.log(LogLevel.INFO, "Players: " + result.players());
        log.log(LogLevel.INFO, "Same list everywhere: " + result.identical());
        log.log(LogLevel.INFO, "Name refused: " + result.nameRefusal());
        log.log(LogLevel.INFO, "Team refused: " + result.propertyRefusal());
        for (final String line : result.events())
        {
            log.log(LogLevel.INFO, line);
        }
        log.log(LogLevel.INFO, "Server name: " + result.serverName());
        log.log(LogLevel.INFO, "Bob disconnected with: " + result.kicked());
    }
}
