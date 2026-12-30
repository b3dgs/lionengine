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

import com.b3dgs.lionengine.ecs.TraitListener;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.multiplayer.PlayerViewReader;
import com.b3dgs.lionengine.multiplayer.ServerWorld;
import com.b3dgs.lionengine.multiplayer.StandardCodecs;
import com.b3dgs.lionengine.network.DisconnectReason;
import com.b3dgs.lionengine.network.MessageListener;
import com.b3dgs.lionengine.network.NetworkServer;
import com.b3dgs.lionengine.network.PlayerInfo;
import com.b3dgs.lionengine.network.PlayerListener;
import com.b3dgs.lionengine.tilemap.TileChangedListener;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The rules of a network match on the host (real-time-strategy.md, "Network play"; ADR-0038 section 2; ADR-0288): the
 * match runs over the world of the server world, its objects replicated, and this class joins it to the session.
 *
 * <ul>
 * <li>The rules are held until the tick of the start ({@link #update()}); the snapshots carry the start meanwhile.</li>
 * <li>Every order of a player ({@code bog:order}, the host's own included) is translated from network ids to the
 * objects of the server and given to the rules with the side of its sender, in the step it is received.</li>
 * <li>A player sees the units in the past, and its order arrives later still: an attack of a unit that left the sight
 * of its side meanwhile is judged where the player saw it ({@link #judge(int, Order)}, ADR-0621).</li>
 * <li>At each step: the events cleared at the first slot, before the orders; at the last, after the end of the
 * match, the time of the match advanced, the replicated sides copied, and the events of the step sent to every player
 * ({@code bog:events}).</li>
 * <li>A tree felled (its cell of the forest destroyed) and a stump or a rubble (a tile set in the ground) are sent to
 * every player from the tile listeners of the layers ({@code bog:tile}).</li>
 * <li>A player who leaves surrenders: the other wins.</li>
 * </ul>
 *
 * @since 11.0.0
 */
public final class Referee implements TraitListener
{
    /** The slot where the events of a step are cleared, before the orders. */
    static final int CLEAR_SLOT = Orders.SLOT - 1;
    /** The slot where a step ends, after the end of the match. */
    static final int END_SLOT = Ending.SLOT + 100;
    /** Network ids known at first; the table grows beyond. */
    private static final int IDS = 1024;

    /** The session. */
    private final NetworkServer server;
    /** The server world. */
    private final ServerWorld serverWorld;
    /** The world. */
    private final World world;
    /** The rules, created once the referee listens to the world. */
    private Match match;
    /** The map of the server. */
    private final Level level;
    /** The replicated sides, side 1 first. */
    private final Side[] sides = new Side[Side.COUNT];
    /** The player id of each side, side 1 first. */
    private final int[] players;
    /** The tick the rules start at. */
    private final int start;
    /** The type id of the replication marks. */
    private final int marks;
    /** The places of the units as the players saw them. */
    private final PlayerViewReader<Transformable> views;
    /** The place of a unit as a player saw it. */
    private final Transformable seen = Transformable.TYPE.create();
    /** The orders received. */
    private final MessageListener<OrderMessage> orders = this::receive;
    /** The players leaving. */
    private final PlayerListener leaving = new PlayerListener()
    {
        @Override
        public void onPlayerLeft(PlayerInfo player, DisconnectReason reason, String text)
        {
            final int side = sideOf(player.getId());
            if (side > 0)
            {
                match.give(Order.surrender(side));
            }
        }
    };
    /** The trees felled, sent to the players. */
    private final TileChangedListener felled = (x, y, previous, tile) ->
    {
        if (tile == TileMap.EMPTY)
        {
            send(Level.FOREST_LAYER, x, y, tile);
        }
    };
    /** The changes of the ground, sent to the players. */
    private final TileChangedListener changed = (x, y, previous, tile) -> send(Level.GROUND_LAYER, x, y, tile);
    /** The objects of the network ids, {@link Board#NONE} for none. */
    private long[] objects = new long[IDS];
    /** {@code true} while the rules are held. */
    private boolean held = true;
    /** The orders received. */
    private int received;
    /** The steps whose events were sent. */
    private int told;

    /**
     * Creates the referee of a match, without its rules; the server world must be attached.
     *
     * @param server The session.
     * @param serverWorld The server world, attached to the world.
     * @param world The world, drawing from the seed of the match.
     * @param level The map of the server, a copy of the chosen map.
     * @param start The start of the match.
     * @param players The player id of each side, side 1 first.
     */
    private Referee(NetworkServer server, ServerWorld serverWorld, World world, Level level, Start start, int[] players)
    {
        this.server = server;
        this.serverWorld = serverWorld;
        this.world = world;
        this.level = level;
        this.players = players.clone();
        this.start = start.tick();
        views = serverWorld.createViewReader(StandardCodecs.TRANSFORMABLE);
        marks = serverWorld.getReplicated().getTypeId();
        Arrays.fill(objects, Board.NONE);
    }

    /**
     * Creates the rules of a match, held until the tick of its start, and joins them to the session.
     *
     * @param server The session.
     * @param serverWorld The server world, attached to the world.
     * @param world The world, drawing from the seed of the match.
     * @param level The map of the server, a copy of the chosen map.
     * @param start The start of the match.
     * @param players The player id of each side, side 1 first.
     * @return The rules.
     */
    public static Referee open(NetworkServer server,
                        ServerWorld serverWorld,
                        World world,
                        Level level,
                        Start start,
                        int[] players)
    {
        final Referee referee = new Referee(server, serverWorld, world, level, start, players);
        world.addTraitListener(referee);
        referee.match = new Match(level,
                                  start.first(),
                                  start.second(),
                                  start.setup().fog(),
                                  world,
                                  Replica.of(serverWorld));
        referee.join();
        return referee;
    }

    /**
     * Joins the rules to the session: the replicated sides, the slots of a step, the listeners.
     */
    private void join()
    {
        final Board board = match.getBoard();
        for (int number = 1; number <= Side.COUNT; number++)
        {
            sides[number - 1] = board.addSide(match.getSide(number));
        }
        board.addSystem(seconds -> match.getEvents().clear(), CLEAR_SLOT);
        board.addSystem(this::close, END_SLOT);
        board.hold(true);
        level.getMap(Level.FOREST_LAYER).addTileChangedListener(felled);
        level.getMap(Level.GROUND_LAYER).addTileChangedListener(changed);
        server.addMessageListener(OrderMessage.TYPE, orders);
        server.addPlayerListener(leaving);
    }

    /**
     * Sends a changed cell to the players.
     *
     * @param layer The layer.
     * @param x The column.
     * @param y The row.
     * @param tile The tile.
     */
    private void send(int layer, int x, int y, int tile)
    {
        server.sendToAll(TileChange.TYPE, new TileChange(layer, x, y, tile));
    }

    /**
     * Lets the rules run once the tick of the start is reached; called before each update of the server world.
     */
    public void update()
    {
        if (held && serverWorld.getTick() >= start)
        {
            held = false;
            match.getBoard().hold(false);
        }
    }

    /**
     * Ends a step of the rules: the time of the match, the replicated sides, the events sent.
     *
     * @param seconds The step, in seconds.
     */
    private void close(double seconds)
    {
        final Realm realm = match.getRealm();
        realm.tick(seconds);
        for (int number = 1; number <= Side.COUNT; number++)
        {
            sides[number - 1].copy(realm.getSide(number), realm.getTime());
        }
        if (realm.getEvents().getCount() > 0)
        {
            server.sendToAll(Events.TYPE, realm.getEvents());
            told++;
        }
    }

    /**
     * Gives an order of a player to the rules, translated, with the side of the player.
     *
     * @param playerId The sender.
     * @param command The order on the wire.
     */
    private void receive(int playerId, OrderMessage command)
    {
        final int side = sideOf(playerId);
        if (side > 0)
        {
            received++;
            long[] units = new long[command.getCount()];
            int count = 0;
            for (int i = 0; i < units.length; i++)
            {
                final long unit = objectOf(command.getUnit(i));
                if (unit != Board.NONE)
                {
                    units[count] = unit;
                    count++;
                }
            }
            if (count < units.length)
            {
                units = Arrays.copyOf(units, count);
            }
            match.give(judge(playerId,
                             Order.received(command.getType(),
                                            side,
                                            units,
                                            command.getX(),
                                            command.getY(),
                                            objectOf(command.getTarget()),
                                            command.getKind())));
        }
    }

    /**
     * Judges an attack as its player saw it: a unit of the other side the side no longer sees, but that it saw where
     * the player clicked it, sends the units fighting to that place instead of a refusal. The player learns nothing it
     * did not see: the place is one its side still sees.
     *
     * @param playerId The player.
     * @param order The order received.
     * @return The order to give.
     */
    private Order judge(int playerId, Order order)
    {
        final long target = order.getTarget();
        Order judged = order;
        if (isAttackOfGone(order)
            && views.read(playerId, target, seen)
            && isSeen(order.getSide(), seen))
        {
            judged = order.advanceTo(seen.getX(), seen.getY());
        }
        return judged;
    }

    /**
     * Tells whether an order attacks a unit alive its side does not see.
     *
     * @param order The order.
     * @return {@code true} if the target is out of sight.
     */
    private boolean isAttackOfGone(Order order)
    {
        final Board board = match.getBoard();
        final long id = order.getTarget();
        final boolean unit = id != Board.NONE && board.isUnit(id) && board.isTarget(id);
        return unit && order.getType() == OrderType.ATTACK && !isSeen(order.getSide(), board.getPosition(id));
    }

    /**
     * Tells whether a side sees a place.
     *
     * @param side The side.
     * @param place The place.
     * @return {@code true} if seen.
     */
    private boolean isSeen(int side, Transformable place)
    {
        return match.getSight().sees(side, place.getX(), place.getY());
    }

    /**
     * Returns the side of a player.
     *
     * @param playerId The player.
     * @return Its side, {@code 0} for none.
     */
    int sideOf(int playerId)
    {
        int side = 0;
        for (int i = 0; i < players.length; i++)
        {
            if (players[i] == playerId)
            {
                side = i + 1;
            }
        }
        return side;
    }

    /**
     * Returns the object of a network id.
     *
     * @param networkId The network id.
     * @return The object, {@link Board#NONE} if none is known.
     */
    long objectOf(int networkId)
    {
        long object = Board.NONE;
        if (networkId > 0 && networkId < objects.length)
        {
            object = objects[networkId];
        }
        return object;
    }

    /**
     * Returns the network id of an object of the rules.
     *
     * @param objectId The object, replicated.
     * @return Its network id.
     */
    int networkIdOf(long objectId)
    {
        return serverWorld.getReplicated().get(objectId).getNetworkId();
    }

    /**
     * Returns the rules.
     *
     * @return The match of the server.
     */
    Match getMatch()
    {
        return match;
    }

    /**
     * Tells whether the rules are held, the tick of the start not reached.
     *
     * @return {@code true} while held.
     */
    boolean isHeld()
    {
        return held;
    }

    /**
     * Returns the orders received from the players.
     *
     * @return The count.
     */
    int getReceived()
    {
        return received;
    }

    /**
     * Returns the steps whose events were sent to the players.
     *
     * @return The count.
     */
    int getTold()
    {
        return told;
    }

    /**
     * Leaves the session: the listeners removed, the layers left without listener.
     */
    public void close()
    {
        server.removeMessageListener(OrderMessage.TYPE, orders);
        server.removePlayerListener(leaving);
        world.removeTraitListener(this);
        level.getMap(Level.GROUND_LAYER).removeTileChangedListener(changed);
        level.getMap(Level.FOREST_LAYER).removeTileChangedListener(felled);
        match.close();
    }

    @Override
    public void onTraitAdded(long objectId, int traitTypeId)
    {
        if (traitTypeId == marks)
        {
            final int networkId = serverWorld.getReplicated().get(objectId).getNetworkId();
            if (networkId >= objects.length)
            {
                final int length = objects.length;
                objects = Arrays.copyOf(objects, Math.max(networkId + 1, length * 2));
                Arrays.fill(objects, length, objects.length, Board.NONE);
            }
            objects[networkId] = objectId;
        }
    }

    @Override
    public void onTraitRemoved(long objectId, int traitTypeId)
    {
        if (traitTypeId == marks)
        {
            objects[serverWorld.getReplicated().get(objectId).getNetworkId()] = Board.NONE;
        }
    }
}
