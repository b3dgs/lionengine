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

import java.util.Arrays;
import java.util.function.Function;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.multiplayer.ClientWorld;
import com.b3dgs.lionengine.multiplayer.Replicated;
import com.b3dgs.lionengine.multiplayer.ReplicatedTypeFactory;
import com.b3dgs.lionengine.multiplayer.ReplicationSchema;
import com.b3dgs.lionengine.network.MessageListener;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.traits.Movable;

/**
 * The match the view of a player reads in network play (ADR-0272, "Network play"; ADR-0288): a {@link Match} without
 * rules over the client world of the player, the host's included, so that the view reads the same objects, sides,
 * events, map and passability as against the computer.
 *
 * <ul>
 * <li>The objects are the proxies of the snapshots, shown {@code 0.1 s} behind the server, never predicted (ADR-0038
 * section 5); a unit gets a {@code Movable} of its own, so that the queries of the view find it.</li>
 * <li>Each step: the events of the step cleared before the update of the client world ({@link #before()}), the events
 * received during it ({@code bog:events}) added, the tiles received ({@code bog:tile}) applied to the map of the
 * player; after it ({@link #after()}), the replicated sides and the time of the match copied, the footprints of the
 * buildings and mines taken again, the end of the match read from the sides.</li>
 * <li>Its fog is its own: its sight runs on the proxies, at its slot.</li>
 * <li>An order given goes to the server as {@code bog:order}, its objects named by their network ids.</li>
 * </ul>
 */
final class Mirror
{
    /** The session. */
    private final NetworkClient client;
    /** The client world. */
    private final ClientWorld replica;
    /** The objects. */
    private final Board board;
    /** The match of the view. */
    private final Match match;
    /** The map of the player. */
    private final Level level;
    /** The events received. */
    private final MessageListener<Events> heard;
    /** The tiles received. */
    private final MessageListener<TileChange> tiles;
    /** The orders sent. */
    private int sent;
    /** The steps whose events were received. */
    private int heardSteps;

    /**
     * Creates the view of a match over a client world.
     *
     * @param client The session of the player.
     * @param world The world of the player, its replication traits not registered yet.
     * @param attach Creates the client world of the world from the schema of the player.
     * @param level The map of the player, a copy of the chosen map.
     * @param start The start of the match.
     * @param player The side of the player.
     */
    private Mirror(NetworkClient client,
                   World world,
                   Function<ReplicationSchema, ClientWorld> attach,
                   Level level,
                   Start start,
                   int player)
    {
        this.client = client;
        this.level = level;
        final Arrival arrival = new Arrival();
        replica = attach.apply(Wire.schema(arrival));
        board = new Board(world, Replica.of(replica));
        arrival.bind(board.getMovables());
        match = new Match(level, start.first(), start.second(), start.setup().fog(), board, player, this::send);
        heard = (sender, events) ->
        {
            match.getEvents().addAll(events);
            heardSteps++;
        };
        tiles = (sender, change) -> apply(change);
    }

    /**
     * Creates the view of a match over a client world and listens to the events and the tiles of the server.
     *
     * @param client The session of the player.
     * @param world The world of the player, its replication traits not registered yet.
     * @param attach Creates the client world of the world from the schema of the player.
     * @param level The map of the player, a copy of the chosen map.
     * @param start The start of the match.
     * @param player The side of the player.
     * @return The view.
     */
    static Mirror open(NetworkClient client,
                       World world,
                       Function<ReplicationSchema, ClientWorld> attach,
                       Level level,
                       Start start,
                       int player)
    {
        final Mirror mirror = new Mirror(client, world, attach, level, start, player);
        client.addMessageListener(Events.TYPE, mirror.heard);
        client.addMessageListener(TileChange.TYPE, mirror.tiles);
        return mirror;
    }

    /**
     * Applies a change of a cell of the map of the server.
     *
     * @param change The change.
     */
    private void apply(TileChange change)
    {
        final TileMap map = level.getMap(change.layer());
        if (change.layer() == Level.FOREST_LAYER)
        {
            if (!map.isEmpty(change.x(), change.y()))
            {
                map.destroy(change.x(), change.y());
            }
        }
        else if (change.tile() == TileMap.EMPTY)
        {
            map.clear(change.x(), change.y());
        }
        else
        {
            map.set(change.x(), change.y(), change.tile());
        }
    }

    /**
     * Sends an order given in the view to the server, its objects named by their network ids; an object not
     * replicated is left out.
     *
     * @param order The order.
     */
    private void send(Order order)
    {
        int[] units = new int[order.getCount()];
        int count = 0;
        for (int i = 0; i < units.length; i++)
        {
            final int unit = networkIdOf(order.getUnit(i));
            if (unit != Command.NONE)
            {
                units[count] = unit;
                count++;
            }
        }
        if (count < units.length)
        {
            units = Arrays.copyOf(units, count);
        }
        client.send(Command.TYPE,
                    new Command(order.getType(),
                                units,
                                order.getX(),
                                order.getY(),
                                networkIdOf(order.getTarget()),
                                order.getKind()));
        sent++;
    }

    /**
     * Returns the network id of an object of the client world.
     *
     * @param id The object.
     * @return Its network id, {@link Command#NONE} if it is not a replicated object alive.
     */
    int networkIdOf(long id)
    {
        final TraitStorage<Replicated> marks = replica.getReplicated();
        int networkId = Command.NONE;
        if (board.getWorld().isAlive(id) && marks.has(id))
        {
            networkId = marks.get(id).getNetworkId();
        }
        return networkId;
    }

    /**
     * Starts a step: the events of the previous step cleared, before the update of the client world.
     */
    void before()
    {
        match.getEvents().clear();
    }

    /**
     * Ends a step, after the update of the client world: the sides, the time, the footprints, the end.
     */
    void after()
    {
        final Realm realm = match.getRealm();
        final Query replicated = board.getSides();
        for (int i = 0; i < replicated.getCount(); i++)
        {
            final Side side = board.getSide(replicated.getId(i));
            final int number = side.getNumber();
            if (number >= 1 && number <= Side.COUNT)
            {
                realm.getSide(number).copy(side, side.getTime());
                realm.setTime(side.getTime());
            }
        }
        occupy();
        if (realm.getResult() == Realm.PLAYING)
        {
            final boolean first = realm.getSide(1).isDefeated();
            final boolean second = realm.getSide(2).isDefeated();
            if (first && second)
            {
                realm.end(Realm.DRAW);
            }
            else if (first || second)
            {
                realm.end(first ? 2 : 1);
            }
        }
    }

    /**
     * Takes the footprints of the mines and of the buildings standing again.
     */
    private void occupy()
    {
        final Ground ground = match.getGround();
        ground.clearFootprints();
        final Query mines = board.getMines();
        for (int i = 0; i < mines.getCount(); i++)
        {
            final Mine mine = board.getMine(mines.getId(i));
            ground.occupy(mine.getCellX(), mine.getCellY(), Mine.SIZE, true);
        }
        final Query buildings = board.getBuildings();
        for (int i = 0; i < buildings.getCount(); i++)
        {
            final Building building = board.getBuilding(buildings.getId(i));
            if (building.isStanding())
            {
                ground.occupy(building.getCellX(), building.getCellY(), building.getKind().getSize(), true);
            }
        }
    }

    /**
     * Ends the match for the player, its opponent gone with the server: the player wins.
     */
    void win()
    {
        if (match.getResult() == Realm.PLAYING)
        {
            match.getRealm().end(match.getPlayer());
        }
    }

    /**
     * Returns the match of the view.
     *
     * @return The match.
     */
    Match getMatch()
    {
        return match;
    }

    /**
     * Returns the client world.
     *
     * @return The client world.
     */
    ClientWorld getReplica()
    {
        return replica;
    }

    /**
     * Tells whether the first snapshot was applied.
     *
     * @return {@code true} once the objects of the server are shown.
     */
    boolean isShown()
    {
        return board.getSides().getCount() > 0;
    }

    /**
     * Returns the orders sent.
     *
     * @return The count.
     */
    int getSent()
    {
        return sent;
    }

    /**
     * Returns the steps of the server whose events were received.
     *
     * @return The count.
     */
    int getHeard()
    {
        return heardSteps;
    }

    /**
     * Stops listening to the server; the client world is closed by its owner.
     */
    void close()
    {
        client.removeMessageListener(Events.TYPE, heard);
        client.removeMessageListener(TileChange.TYPE, tiles);
        match.close();
    }

    /**
     * Adds to a unit of the snapshots its {@code Movable}, so that the queries of the view find it: bound to the
     * storage of the board once the board exists, before the first snapshot.
     */
    private static final class Arrival implements ReplicatedTypeFactory
    {
        /** The velocities. */
        private TraitStorage<Movable> movables;

        /**
         * Creates the factory, unbound.
         */
        Arrival()
        {
            super();
        }

        /**
         * Binds the storage of the velocities.
         *
         * @param storage The storage.
         */
        void bind(TraitStorage<Movable> storage)
        {
            movables = storage;
        }

        @Override
        public void create(long objectId, int ownerId)
        {
            movables.add(objectId);
        }
    }
}
