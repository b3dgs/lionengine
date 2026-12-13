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
import com.b3dgs.lionengine.network.ChatFilter;
import com.b3dgs.lionengine.network.ChatMessage;
import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.NetworkConditions;
import com.b3dgs.lionengine.network.NetworkServer;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.PlayerInfo;
import com.b3dgs.lionengine.network.PlayerList;
import com.b3dgs.lionengine.network.ServerConfig;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;

/**
 * A hosted session where a host and two guests list the players, chat and exchange game messages (REQ-NET-001,
 * REQ-NET-007, REQ-NET-010, REQ-NET-011, ADR-0108, ADR-0109).
 *
 * <p>
 * The host runs a {@link NetworkServer} and its own {@link NetworkClient}, which joins through the loopback transport
 * added with {@link NetworkServer#addHostTransport(Transport)}; then Ann and Bob join over a "LAN" with latency, jitter
 * and loss ({@link #LAN}). The server and every client register the same game message types ({@link ChatTypes}), in the
 * same order, in their configuration, so that the content hash matches. A {@link ChatFilter} of the server masks a
 * word. Ann greets everyone; Bob whispers to Ann (the filter masks his word); the server announces the match; Ann sends
 * an emote, which the server stamps with her id and relays to the others; Bob sends seven messages at once (the rate
 * limit of the server relays five and tells Bob of the two others); Bob moves his cursor every step, an unreliable
 * message the server relays to the others. Each client shows its chat in a {@link ChatView}. Each step of
 * {@value JoinExample#STEPS_PER_SECOND} per second updates every session once, and the time is a {@link NetworkTime}
 * the run advances itself, so that a run gives the same result for the same conditions.
 * </p>
 *
 * @since 11.0.0
 */
public final class ChatExample
{
    /** A LAN with some latency, jitter and loss, both ways. */
    public static final NetworkConditions LAN = JoinConfigs.LAN;

    /** Nanoseconds per second. */
    private static final double NANOS_PER_SECOND = 1e9;
    /** Duration of one step, in nanoseconds. */
    private static final long STEP_NANOS = Math.round(NANOS_PER_SECOND / JoinExample.STEPS_PER_SECOND);
    /** Steps waited after each action: 1 s. */
    private static final int WAIT_STEPS = 60;
    /** Messages Bob sends at once, more than the burst of the rate limit. */
    private static final int SPAM = 7;
    /** Steps during which Bob moves his cursor. */
    private static final int MOVE_STEPS = 30;
    /** Horizontal move of Bob's cursor per step, in pixels. */
    private static final int CURSOR_SPEED_X = 4;
    /** Vertical move of Bob's cursor per step, in pixels. */
    private static final int CURSOR_SPEED_Y = 2;
    /** Mark of the host's player. */
    private static final String HOST_MARK = " (host)";

    /**
     * Runs the example.
     *
     * @param lan The conditions of the LAN, applied to what each LAN transport receives.
     * @return The outcome.
     */
    public static ChatResult run(NetworkConditions lan)
    {
        final long[] now = new long[1];
        final NetworkTime time = () -> now[0];
        final LoopbackNetwork local = new LoopbackNetwork();
        final LoopbackNetwork network = new LoopbackNetwork();
        final Transport serverLocal = local.open(UdpTransport.DEFAULT_PORT);
        final Transport serverLan = JoinConfigs.conditioned(network.open(UdpTransport.DEFAULT_PORT), lan, time);
        final ServerConfig config = JoinConfigs.server().withMessageTypes(ChatTypes.EMOTE, ChatTypes.CURSOR);
        try (NetworkServer server = new NetworkServer(config, serverLan, time);
             NetworkClient host = new NetworkClient(client(serverLocal.getLocalAddress(), "Host"),
                                                    local.open(UdpTransport.EPHEMERAL_PORT),
                                                    time);
             NetworkClient ann = new NetworkClient(client(serverLan.getLocalAddress(), "Ann"),
                                                   JoinConfigs.conditioned(network.open(0), lan, time),
                                                   time);
             NetworkClient bob = new NetworkClient(client(serverLan.getLocalAddress(), "Bob"),
                                                   JoinConfigs.conditioned(network.open(0), lan, time),
                                                   time))
        {
            configure(server, serverLocal);
            return play(now, server, host, ann, bob);
        }
    }

    /**
     * Creates the configuration of a client, with the game message types.
     *
     * @param server The address of the server.
     * @param name The player name.
     * @return The configuration.
     */
    private static ClientConfig client(NetAddress server, String name)
    {
        return JoinConfigs.client(server, name).withMessageTypes(ChatTypes.EMOTE, ChatTypes.CURSOR);
    }

    /**
     * Configures the server: the host transport, the chat filter, and the relay of the emotes and cursors
     * ({@link ChatTypes#relay(NetworkServer)}).
     *
     * @param server The server.
     * @param local The transport of the host's own client.
     */
    private static void configure(NetworkServer server, Transport local)
    {
        server.addHostTransport(local);
        server.setChatFilter(message -> message.getText().replace("darn", "****"));
        ChatTypes.relay(server);
    }

    /**
     * Joins the host's client then the guests, then chats, sends an emote, spams and moves a cursor.
     *
     * @param now The time holder, in nanoseconds.
     * @param server The server.
     * @param host The host's own client.
     * @param ann The first guest.
     * @param bob The second guest.
     * @return The outcome.
     */
    private static ChatResult play(long[] now,
                                   NetworkServer server,
                                   NetworkClient host,
                                   NetworkClient ann,
                                   NetworkClient bob)
    {
        final ChatView annView = new ChatView(ann).register();
        final ChatView bobView = new ChatView(bob).register();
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

        ann.sendChat(ChatMessage.EVERYONE, "Hello all");
        steps(now, server, clients);
        bob.sendChat(ann.getPlayerId(), "Psst, darn lag");
        steps(now, server, clients);
        server.sendChat(ChatMessage.EVERYONE, "Match starts soon");
        ann.send(ChatTypes.EMOTE, ChatTypes.WAVE);
        steps(now, server, clients);
        for (int i = 1; i <= SPAM; i++)
        {
            bob.sendChat(ChatMessage.EVERYONE, "spam " + i);
        }
        move(now, server, bob, clients);

        final List<String> players = describe(ann.getPlayers());
        final boolean identical = players.equals(describe(server.getPlayers()))
                                  && players.equals(describe(host.getPlayers()))
                                  && players.equals(describe(bob.getPlayers()));
        return new ChatResult(players,
                              identical,
                              new ArrayList<>(annView.getLines()),
                              new ArrayList<>(bobView.getLines()),
                              bobView.getLimited(),
                              annView.getCursor());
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
            String line = player.getId() + " " + player.getName();
            if (player.isHost())
            {
                line += HOST_MARK;
            }
            lines.add(line);
        }
        return lines;
    }

    /**
     * Runs one second of steps while Bob moves his cursor for half a second, then holds it.
     *
     * @param now The time holder, in nanoseconds.
     * @param server The server.
     * @param bob The client moving its cursor.
     * @param clients The clients.
     */
    private static void move(long[] now, NetworkServer server, NetworkClient bob, NetworkClient... clients)
    {
        final ChatTypes.Cursor cursor = new ChatTypes.Cursor();
        for (int step = 0; step < WAIT_STEPS; step++)
        {
            final int moved = Math.min(step, MOVE_STEPS);
            cursor.set(PlayerInfo.SERVER_ID, moved * CURSOR_SPEED_X, moved * CURSOR_SPEED_Y);
            bob.send(ChatTypes.CURSOR, cursor);
            step(now, server, clients);
        }
    }

    /**
     * Runs one second of steps.
     *
     * @param now The time holder, in nanoseconds.
     * @param server The server.
     * @param clients The clients.
     */
    private static void steps(long[] now, NetworkServer server, NetworkClient... clients)
    {
        for (int step = 0; step < WAIT_STEPS; step++)
        {
            step(now, server, clients);
        }
    }

    /**
     * Runs one step: advances the time, then updates the server and the clients.
     *
     * @param now The time holder, in nanoseconds.
     * @param server The server.
     * @param clients The clients.
     */
    private static void step(long[] now, NetworkServer server, NetworkClient... clients)
    {
        now[0] += STEP_NANOS;
        server.update();
        for (final NetworkClient client : clients)
        {
            client.update();
        }
    }

    /**
     * Private constructor.
     */
    private ChatExample()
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

        final ChatResult result = run(LAN);
        log.log(LogLevel.INFO, "Players: " + result.players());
        log.log(LogLevel.INFO, "Same list everywhere: " + result.identical());
        for (final String line : result.annLines())
        {
            log.log(LogLevel.INFO, "Ann sees " + line);
        }
        for (final String line : result.bobLines())
        {
            log.log(LogLevel.INFO, "Bob sees " + line);
        }
        log.log(LogLevel.INFO, "Bob's messages dropped by the rate limit: " + result.limited());
        log.log(LogLevel.INFO, "Ann sees the cursor of " + result.annCursor());
    }
}
