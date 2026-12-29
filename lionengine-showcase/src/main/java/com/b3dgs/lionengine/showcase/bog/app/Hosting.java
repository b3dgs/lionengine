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
package com.b3dgs.lionengine.showcase.bog.app;

import java.util.List;
import java.util.Locale;

import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.multiplayer.Host;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.NetworkServer;
import com.b3dgs.lionengine.network.PlayerInfo;
import com.b3dgs.lionengine.network.PlayerList;
import com.b3dgs.lionengine.network.PlayerListener;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.showcase.bog.Board;
import com.b3dgs.lionengine.showcase.bog.Faction;
import com.b3dgs.lionengine.showcase.bog.Maps;
import com.b3dgs.lionengine.showcase.bog.Mirror;
import com.b3dgs.lionengine.showcase.bog.Referee;
import com.b3dgs.lionengine.showcase.bog.Setup;
import com.b3dgs.lionengine.showcase.bog.Start;
import com.b3dgs.lionengine.showcase.bog.Wire;

/**
 * The host of a network match (real-time-strategy.md, "Network play"; ADR-0288): a {@link Host}, the server and the
 * host player's own client in one process (ADR-0130), on {@link UdpTransport#DEFAULT_PORT}, at most
 * {@value Wire#PLAYERS} players, that answers the search of the local network ({@code Discovery}) by itself.
 *
 * <ul>
 * <li>The lobby: the server checks the properties the players ask ({@code faction} of the two factions,
 * {@code ready} {@code yes} or {@code no}, nothing once the match started); the host chooses the map (a random map
 * drawing a new seed) and the fog, sent to every player as {@code bog:setup} at each change and to a player
 * joining.</li>
 * <li>The start, once two players are ready: the map opened twice, the view of the host on the layers of the matches
 * and the rules on the layers it serves; the worlds attached, the rules held until the current tick plus
 * {@value Wire#START_DELAY}; {@code bog:start} sent to every player; joining closed.</li>
 * </ul>
 */
final class Hosting
{
    /** The property of the faction of a player. */
    static final String FACTION = "faction";
    /** The property of the ready flag of a player. */
    static final String READY = "ready";
    /** Ready. */
    static final String YES = "yes";
    /** Not ready. */
    static final String NO = "no";
    /** The refusal text of a property. */
    private static final String REFUSED = "refused";

    /**
     * Returns the value of a faction as a property.
     *
     * @param faction The faction.
     * @return Its value.
     */
    static String valueOf(Faction faction)
    {
        return faction.name().toLowerCase(Locale.ROOT);
    }

    /**
     * Returns the faction a player asked for.
     *
     * @param player The player.
     * @return Its faction, {@link Faction#GOBLINS} when it asked none.
     */
    static Faction factionOf(PlayerInfo player)
    {
        final boolean skeletons = valueOf(Faction.SKELETONS).equals(player.getProperty(FACTION));
        return skeletons ? Faction.SKELETONS : Faction.GOBLINS;
    }

    /** The host. */
    private final Host host;
    /** The maps. */
    private final Maps maps;
    /** The addresses of the machine. */
    private final List<String> addresses;
    /** The source of the seeds of the random maps. */
    private final RandomSource random;
    /** Sends the setup to a player joining. */
    private final PlayerListener joining = new PlayerListener()
    {
        @Override
        public void onPlayerJoined(PlayerInfo player)
        {
            if (player.getId() != host.getPlayerId())
            {
                host.getServer().send(player.getId(), Setup.TYPE, setup);
            }
        }
    };
    /** The setup. */
    private Setup setup;
    /** The rules, once started. */
    private Referee referee;

    /**
     * Creates the host on the default port.
     *
     * @param lan The transports.
     * @param time The time.
     * @param platform The platform, whose multicast lock the host holds while it serves.
     * @param maps The maps.
     * @param name The name of the host's player, the name of the server.
     * @param initial The setup at first.
     * @throws com.b3dgs.lionengine.network.NetworkException If the port cannot be opened.
     */
    private Hosting(Lan lan, Clock time, Platform platform, Maps maps, String name, Setup initial)
    {
        this.maps = maps;
        host = new Host(Wire.server(name), name, lan.open(UdpTransport.DEFAULT_PORT), time, platform);
        for (final Transport beside : lan.openBeside())
        {
            host.getServer().addTransport(beside);
        }
        addresses = lan.getAddresses();
        random = new RandomSource(initial.seed());
        setup = initial;
    }

    /**
     * Creates the host on the default port, its lobby open.
     *
     * @param lan The transports.
     * @param time The time.
     * @param platform The platform, whose multicast lock the host holds while it serves.
     * @param maps The maps.
     * @param name The name of the host's player, the name of the server.
     * @param initial The setup at first.
     * @return The host.
     * @throws com.b3dgs.lionengine.network.NetworkException If the port cannot be opened.
     */
    static Hosting open(Lan lan, Clock time, Platform platform, Maps maps, String name, Setup initial)
    {
        final Hosting hosting = new Hosting(lan, time, platform, maps, name, initial);
        final NetworkServer server = hosting.host.getServer();
        server.setPropertyValidator(hosting::validate);
        server.addPlayerListener(hosting.joining);
        server.sendToAll(Setup.TYPE, hosting.setup);
        return hosting;
    }

    /**
     * Checks a property a player asks for.
     *
     * @param player The player.
     * @param key The key.
     * @param value The value, {@code null} for a removal.
     * @return {@code null} to accept it, the refusal otherwise.
     */
    private String validate(PlayerInfo player, String key, String value)
    {
        String refusal = REFUSED;
        if (referee == null && isValid(key, value))
        {
            refusal = null;
        }
        return refusal;
    }

    /**
     * Tells whether a property of the lobby is valid.
     *
     * @param key The key.
     * @param value The value, {@code null} for a removal.
     * @return {@code true} for a faction or a ready flag.
     */
    private static boolean isValid(String key, String value)
    {
        final boolean faction = FACTION.equals(key)
                                && (valueOf(Faction.GOBLINS).equals(value) || valueOf(Faction.SKELETONS).equals(value));
        final boolean ready = READY.equals(key) && (YES.equals(value) || NO.equals(value));
        return faction || ready;
    }

    /**
     * Runs a step: the rules let run once their tick is reached, then the server world and the host's client world,
     * or the two sessions alone in the lobby.
     *
     * @param seconds The step, in seconds.
     */
    void update(double seconds)
    {
        if (referee != null)
        {
            referee.update();
        }
        host.update(seconds);
    }

    /**
     * Changes the map, drawing a new seed, and sends the setup.
     *
     * @param step The step through the maps.
     */
    void changeMap(int step)
    {
        send(new Setup(setup.map().next(step), random.nextLong(), setup.fog()));
    }

    /**
     * Changes the fog and sends the setup.
     *
     * @param step The step through the fogs.
     */
    void changeFog(int step)
    {
        send(new Setup(setup.map(), setup.seed(), setup.fog().next(step)));
    }

    /**
     * Keeps a setup and sends it to every player, in the lobby.
     *
     * @param changed The setup.
     */
    private void send(Setup changed)
    {
        if (referee == null)
        {
            setup = changed;
            host.getServer().sendToAll(Setup.TYPE, setup);
        }
    }

    /**
     * Tells whether the match can start: two players, both ready, not started yet.
     *
     * @param players The players of the lobby.
     * @return {@code true} if it can start.
     */
    boolean canStart(PlayerList players)
    {
        boolean ready = referee == null && players.size() == Wire.PLAYERS;
        for (int i = 0; i < players.size() && ready; i++)
        {
            ready = YES.equals(players.get(i).getProperty(READY));
        }
        return ready;
    }

    /**
     * Starts the match: the view of the host and the rules, attached, the start sent to every player.
     *
     * @param players The players of the lobby, the host first.
     * @return The view of the host.
     */
    Mirror start(PlayerList players)
    {
        final int[] ids = new int[Wire.PLAYERS];
        for (int i = 0; i < ids.length; i++)
        {
            ids[i] = players.get(i).getId();
        }
        final NetworkServer server = host.getServer();
        final Start draft = new Start(setup,
                                      factionOf(players.get(0)),
                                      factionOf(players.get(1)),
                                      server.getTick() + Wire.START_DELAY,
                                      0);
        final World served = Board.create(setup.seed());
        final World shown = Board.create(setup.seed());
        final Mirror mirror = Mirror.open(host.getClient(), shown, schema ->
        {
            host.attach(served, Wire.schema(), shown, schema);
            return host.getClientWorld();
        }, maps.play(setup.map(), setup.seed()), draft, 1);
        final Start start = new Start(setup,
                                      draft.first(),
                                      draft.second(),
                                      draft.tick(),
                                      host.getServerWorld().getEpoch());
        referee = Referee.open(server,
                               host.getServerWorld(),
                               served,
                               maps.serve(setup.map(), setup.seed()),
                               start,
                               ids);
        server.setJoinable(false);
        server.sendToAll(Start.TYPE, start);
        return mirror;
    }

    /**
     * Returns the client of the host's player.
     *
     * @return The client.
     */
    NetworkClient getClient()
    {
        return host.getClient();
    }

    /**
     * Returns the tick of the session of the server.
     *
     * @return The tick: the next tick the server world runs once attached.
     */
    int getServerTick()
    {
        return host.getServer().getTick();
    }

    /**
     * Returns the rules, once started.
     *
     * @return The rules, {@code null} in the lobby.
     */
    Referee getReferee()
    {
        return referee;
    }

    /**
     * Returns the addresses of the machine that a player may join.
     *
     * @return The addresses, as text, without port.
     */
    List<String> getAddresses()
    {
        return addresses;
    }

    /**
     * Returns the setup.
     *
     * @return The setup.
     */
    Setup getSetup()
    {
        return setup;
    }

    /**
     * Closes the rules, the worlds, the sessions and releases the multicast lock.
     */
    void close()
    {
        if (referee != null)
        {
            referee.close();
        }
        host.close();
    }
}
