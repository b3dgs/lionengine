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
package com.b3dgs.lionengine.showcase.bog;

import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.multiplayer.ClientWorld;
import com.b3dgs.lionengine.network.ChatMessage;
import com.b3dgs.lionengine.network.ConnectionListener;
import com.b3dgs.lionengine.network.ConnectionState;
import com.b3dgs.lionengine.network.DisconnectReason;
import com.b3dgs.lionengine.network.MessageListener;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.PlayerInfo;
import com.b3dgs.lionengine.network.PlayerList;
import com.b3dgs.lionengine.network.PlayerListener;
import com.b3dgs.lionengine.network.RejectReason;
import com.b3dgs.lionengine.network.UdpTransport;
import com.b3dgs.lionengine.platform.Platform;

/**
 * The network session of a player (ADR-0272, "Network play"; ADR-0288): created on the runtime thread when the player
 * hosts ({@link Hosting}) or joins, kept through the lobby and the match, closed when the player leaves the lobby or
 * the match ends.
 *
 * <ul>
 * <li>The lobby: the players with their properties {@value #FACTION} and {@value #READY}, asked by each player
 * (its faction of the settings, not ready, at the join), the setup of the host received ({@code bog:setup}).</li>
 * <li>The match: at {@code bog:start} the player opens its view over its client world ({@link Mirror}); the host has
 * opened its own with the rules. Each step runs the session, then the view reads it.</li>
 * <li>The chat ({@link Chat}), the players joining and leaving, counted for the sounds.</li>
 * <li>The end of the connection: its reason kept as the key of its text; during a match, a player whose opponent
 * left or whose host is gone wins ({@code YOUR OPPONENT LEFT}).</li>
 * <li>A name taken: two players keep the default name {@code PLAYER}; a player refused for its name joins once more
 * with {@code 2} after it.</li>
 * </ul>
 */
final class Session implements ConnectionListener, PlayerListener
{
    /** The property of the faction of a player. */
    static final String FACTION = "faction";
    /** The property of the ready flag of a player. */
    static final String READY = "ready";
    /** Ready. */
    static final String YES = "yes";
    /** Not ready. */
    static final String NO = "no";
    /** The most characters of a name. */
    static final int NAME_LENGTH = 12;
    /** The text of a join refused for another version of the game. */
    static final String MISMATCH = "lobby.mismatch";
    /** The text of a join refused for a game full or started. */
    static final String FULL = "lobby.full";
    /** The text of a join refused otherwise. */
    static final String REFUSED = "lobby.refused";
    /** The text of a host that does not answer. */
    static final String TIMEOUT = "lobby.timeout";
    /** The text of a host gone. */
    static final String GONE = "lobby.gone";
    /** The text of a connection lost. */
    static final String LOST = "lobby.lost";
    /** The suffix of a name taken. */
    private static final String SECOND = " 2";

    /**
     * Returns the faction a player asked for.
     *
     * @param player The player.
     * @return Its faction, {@link Faction#GOBLINS} when it asked none.
     */
    static Faction factionOf(PlayerInfo player)
    {
        return Hosting.valueOf(Faction.SKELETONS).equals(player.getProperty(FACTION)) ? Faction.SKELETONS
                                                                                       : Faction.GOBLINS;
    }

    /** The transports. */
    private final Lan lan;
    /** The time. */
    private final NetworkTime time;
    /** The maps. */
    private final Maps maps;
    /** The host, {@code null} for a player that joined. */
    private final Hosting hosting;
    /** The chat. */
    private final Chat chat = new Chat();
    /** The faction asked at the join. */
    private final Faction asked;
    /** The setups received. */
    private final MessageListener<Setup> setups = (sender, received) -> setup = received;
    /** The starts received. */
    private final MessageListener<Start> starts = (sender, received) -> start = received;
    /** The client of the player. */
    private NetworkClient client;
    /** The setup received, {@code null} until received. */
    private Setup setup;
    /** The start received, {@code null} until received. */
    private Start start;
    /** The view of the match, {@code null} in the lobby. */
    private Mirror mirror;
    /** The key of the text of the end of the connection, {@code null} while it lasts. */
    private String end;
    /** {@code true} once the name was taken and the player joined again. */
    private boolean renamed;
    /** The name to join again with once the name was taken, {@code null} for none. */
    private String rename;
    /** {@code true} once the opponent left the match. */
    private boolean left;
    /** The players that joined after the player. */
    private int joined;
    /** The players that left. */
    private int departed;
    /** The properties refused. */
    private int refusals;
    /** {@code true} once closed. */
    private boolean closed;
    /** The lines of the chat already heard. */
    private int heardLines;
    /** The players joining already heard. */
    private int heardJoined;
    /** The players leaving already heard. */
    private int heardDeparted;

    /**
     * Creates the session of a player.
     *
     * @param lan The transports.
     * @param time The time.
     * @param maps The maps.
     * @param hosting The host, {@code null} for a player that joins.
     * @param faction The faction asked at the join.
     */
    private Session(Lan lan, NetworkTime time, Maps maps, Hosting hosting, Faction faction)
    {
        this.lan = lan;
        this.time = time;
        this.maps = maps;
        this.hosting = hosting;
        asked = faction;
    }

    /**
     * Hosts a network match on the default port.
     *
     * @param lan The transports.
     * @param time The time.
     * @param platform The platform, whose multicast lock the host holds.
     * @param maps The maps.
     * @param settings The settings: the name, the faction, the map and the fog at first.
     * @param seed The seed of the random maps.
     * @return The session, in the lobby.
     * @throws com.b3dgs.lionengine.network.NetworkException If the port cannot be opened.
     */
    static Session host(Lan lan, NetworkTime time, Platform platform, Maps maps, Settings settings, long seed)
    {
        final Hosting hosting = Hosting.open(lan,
                                             time,
                                             platform,
                                             maps,
                                             settings.getName(),
                                             new Setup(settings.getMap(), seed, settings.getFog()));
        final Session session = new Session(lan, time, maps, hosting, settings.getFaction());
        session.listen(hosting.getClient());
        session.ask();
        return session;
    }

    /**
     * Joins a network match.
     *
     * @param lan The transports.
     * @param time The time.
     * @param maps The maps.
     * @param settings The settings: the name and the faction.
     * @param address The address of the host.
     * @return The session, connecting.
     * @throws com.b3dgs.lionengine.network.NetworkException If no transport can be opened.
     */
    static Session join(Lan lan, NetworkTime time, Maps maps, Settings settings, NetAddress address)
    {
        final Session session = new Session(lan, time, maps, null, settings.getFaction());
        session.connect(address, settings.getName());
        return session;
    }

    /**
     * Connects a client to a host.
     *
     * @param address The address of the host.
     * @param name The name of the player.
     */
    private void connect(NetAddress address, String name)
    {
        final NetworkClient created = new NetworkClient(Wire.client(address, name),
                                                        lan.open(UdpTransport.EPHEMERAL_PORT),
                                                        time);
        listen(created);
        created.connect();
    }

    /**
     * Listens to a client of the player.
     *
     * @param listened The client.
     */
    private void listen(NetworkClient listened)
    {
        client = listened;
        client.addListener(this);
        client.addPlayerListener(this);
        client.addChatListener(chat);
        client.addMessageListener(Setup.TYPE, setups);
        client.addMessageListener(Start.TYPE, starts);
    }

    /**
     * Asks for the faction of the player, not ready.
     */
    private void ask()
    {
        client.requestProperty(FACTION, Hosting.valueOf(asked));
        client.requestProperty(READY, NO);
    }

    /**
     * Runs a step: the session, and in a match the view before and after the update of its client world.
     *
     * @param seconds The step, in seconds.
     */
    void update(double seconds)
    {
        if (!closed)
        {
            if (mirror != null)
            {
                mirror.before();
            }
            if (hosting != null)
            {
                hosting.update(seconds);
            }
            else if (client.getState() != ConnectionState.DISCONNECTED)
            {
                updateClient(seconds);
            }
            if (rename != null)
            {
                final NetworkClient taken = client;
                taken.close();
                connect(taken.getConfig().getServer(), rename);
                rename = null;
            }
            if (mirror != null)
            {
                mirror.after();
            }
            else if (start != null && hosting == null)
            {
                open();
            }
            chat.update(seconds);
        }
    }

    /**
     * Runs a step of the client of a player that joined: its client world in a match, its session otherwise.
     *
     * @param seconds The step, in seconds.
     */
    private void updateClient(double seconds)
    {
        if (mirror == null)
        {
            client.update();
        }
        else
        {
            mirror.getClientWorld().update(seconds);
        }
    }

    /**
     * Opens the view of the match of a player that joined, at its start: its map and its client world of the epoch
     * of the server world.
     */
    private void open()
    {
        final World world = Board.create(start.setup().seed());
        final NetworkClient own = client;
        final int epoch = start.epoch();
        mirror = Mirror.open(client,
                             world,
                             schema -> new ClientWorld(world, own, schema, epoch),
                             maps.play(start.setup().map(), start.setup().seed()),
                             start,
                             getSide());
    }

    /**
     * Starts the match, from the lobby of the host.
     */
    void start()
    {
        if (hosting != null && canStart())
        {
            mirror = hosting.start(client.getPlayers());
        }
    }

    /**
     * Tells whether the host may start the match.
     *
     * @return {@code true} for the host with two players ready.
     */
    boolean canStart()
    {
        return hosting != null && hosting.canStart(client.getPlayers());
    }

    /**
     * Asks for a faction.
     *
     * @param chosen The faction.
     */
    void setFaction(Faction chosen)
    {
        client.requestProperty(FACTION, Hosting.valueOf(chosen));
    }

    /**
     * Asks to be ready or not.
     *
     * @param ready {@code true} to be ready.
     */
    void setReady(boolean ready)
    {
        client.requestProperty(READY, ready ? YES : NO);
    }

    /**
     * Sends a line of the chat to every player.
     *
     * @param text The line, not empty.
     */
    void say(String text)
    {
        client.sendChat(ChatMessage.EVERYONE, text);
    }

    /**
     * Returns the side of the player: its rank in the list of the players, the host first.
     *
     * @return The side, {@code 0} until accepted.
     */
    int getSide()
    {
        final PlayerList players = client.getPlayers();
        int side = 0;
        for (int i = 0; i < players.size(); i++)
        {
            if (players.get(i).getId() == client.getPlayerId())
            {
                side = i + 1;
            }
        }
        return side;
    }

    /**
     * Returns a player of the lobby.
     *
     * @param side Its side.
     * @return The player, {@code null} if none.
     */
    PlayerInfo getPlayer(int side)
    {
        final PlayerList players = client.getPlayers();
        return side >= 1 && side <= players.size() ? players.get(side - 1) : null;
    }

    /**
     * Tells whether a player of the lobby is ready.
     *
     * @param side Its side.
     * @return {@code true} if ready.
     */
    boolean isReady(int side)
    {
        final PlayerInfo player = getPlayer(side);
        return player != null && YES.equals(player.getProperty(READY));
    }

    /**
     * Returns the setup received.
     *
     * @return The setup, {@code null} until received.
     */
    Setup getSetup()
    {
        return setup;
    }

    /**
     * Returns the host.
     *
     * @return The host, {@code null} for a player that joined.
     */
    Hosting getHosting()
    {
        return hosting;
    }

    /**
     * Returns the client of the player.
     *
     * @return The client.
     */
    NetworkClient getClient()
    {
        return client;
    }

    /**
     * Returns the chat.
     *
     * @return The chat.
     */
    Chat getChat()
    {
        return chat;
    }

    /**
     * Returns the view of the match.
     *
     * @return The view, {@code null} in the lobby.
     */
    Mirror getMirror()
    {
        return mirror;
    }

    /**
     * Returns the match the player's view reads.
     *
     * @return The match over the client world, {@code null} in the lobby.
     */
    Match getMatch()
    {
        return mirror == null ? null : mirror.getMatch();
    }

    /**
     * Tells whether the player is in the lobby, accepted by the host.
     *
     * @return {@code true} once connected.
     */
    boolean isConnected()
    {
        return client.getState() == ConnectionState.CONNECTED;
    }

    /**
     * Returns the key of the text of the end of the connection.
     *
     * @return The key, {@code null} while it lasts.
     */
    String getEnd()
    {
        return end;
    }

    /**
     * Tells whether the opponent left the match.
     *
     * @return {@code true} once it left or its host is gone.
     */
    boolean hasOpponentLeft()
    {
        return left;
    }

    /**
     * Plays the sounds of what happened since the last call: a line of the chat, a player joined, a player left.
     *
     * @param sounds The sounds of the game.
     */
    void hear(Soundboard sounds)
    {
        if (chat.getReceived() > heardLines)
        {
            sounds.play(Soundboard.CHAT);
        }
        if (joined > heardJoined)
        {
            sounds.play(Soundboard.JOINED);
        }
        if (departed > heardDeparted)
        {
            sounds.play(Soundboard.LEFT);
        }
        heardLines = chat.getReceived();
        heardJoined = joined;
        heardDeparted = departed;
    }

    /**
     * Returns the players that joined after the player.
     *
     * @return The count.
     */
    int getJoined()
    {
        return joined;
    }

    /**
     * Returns the players that left.
     *
     * @return The count.
     */
    int getDeparted()
    {
        return departed;
    }

    /**
     * Returns the properties of the player refused by the host.
     *
     * @return The count.
     */
    int getRefused()
    {
        return refusals;
    }

    /**
     * Closes the session: the view, the client world, the client, the host.
     */
    void close()
    {
        if (!closed)
        {
            closed = true;
            if (mirror != null)
            {
                mirror.close();
            }
            if (hosting != null)
            {
                hosting.close();
            }
            else
            {
                leave();
            }
        }
    }

    /**
     * Leaves the host, for a player that joined: its client world closed, then its client.
     */
    private void leave()
    {
        if (mirror != null)
        {
            mirror.getClientWorld().close();
        }
        client.close();
    }

    @Override
    public void onConnectionChanged(ConnectionState state,
                                    RejectReason rejectReason,
                                    DisconnectReason disconnectReason,
                                    String text)
    {
        if (state == ConnectionState.CONNECTED)
        {
            ask();
        }
        else if (state == ConnectionState.DISCONNECTED)
        {
            end(rejectReason, disconnectReason);
        }
    }

    /**
     * Ends the connection: joins again under another name once when the name was taken, otherwise keeps the reason;
     * during a match, the player wins.
     *
     * @param rejectReason The reason of a refusal, {@code null} if none.
     * @param disconnectReason The reason of an end, {@code null} if none.
     */
    private void end(RejectReason rejectReason, DisconnectReason disconnectReason)
    {
        if (rejectReason == RejectReason.NAME_TAKEN && !renamed)
        {
            renamed = true;
            final String name = client.getConfig().getPlayerName();
            rename = name.substring(0, Math.min(name.length(), NAME_LENGTH - SECOND.length())) + SECOND;
        }
        else
        {
            end = describe(rejectReason, disconnectReason);
            if (mirror != null)
            {
                left = true;
                mirror.win();
            }
        }
    }

    /**
     * Returns the key of the text of the end of a connection.
     *
     * @param rejectReason The reason of a refusal, {@code null} if none.
     * @param disconnectReason The reason of an end, {@code null} if none.
     * @return The key.
     */
    static String describe(RejectReason rejectReason, DisconnectReason disconnectReason)
    {
        final String key;
        if (rejectReason != null)
        {
            key = switch (rejectReason)
            {
                case PROTOCOL_MISMATCH, GAME_MISMATCH, CONTENT_MISMATCH -> MISMATCH;
                case NOT_JOINABLE, SERVER_FULL -> FULL;
                default -> REFUSED;
            };
        }
        else if (disconnectReason == DisconnectReason.TIMEOUT)
        {
            key = TIMEOUT;
        }
        else
        {
            key = disconnectReason == DisconnectReason.SERVER_SHUTDOWN ? GONE : LOST;
        }
        return key;
    }

    @Override
    public void onPlayerJoined(PlayerInfo player)
    {
        if (player.getId() != client.getPlayerId())
        {
            joined++;
        }
    }

    @Override
    public void onPlayerLeft(PlayerInfo player, DisconnectReason reason, String text)
    {
        departed++;
        if (mirror != null)
        {
            left = true;
        }
    }

    @Override
    public void onPropertyRefused(String key, String value, String text)
    {
        refusals++;
    }
}
