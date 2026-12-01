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
package com.b3dgs.lionengine.examples.multiplayer;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.multiplayer.ReplicationSchema;
import com.b3dgs.lionengine.multiplayer.ReplicationSchemaBuilder;
import com.b3dgs.lionengine.multiplayer.ServerWorld;
import com.b3dgs.lionengine.multiplayer.StandardCodecs;
import com.b3dgs.lionengine.network.MessageListener;
import com.b3dgs.lionengine.network.NetworkServer;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.PlayerInfo;
import com.b3dgs.lionengine.network.PlayerListener;
import com.b3dgs.lionengine.network.ServerConfig;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The dedicated server of {@link OrdersExample}: a {@link ServerWorld} on its own {@link NetworkServer}, no host
 * player, no rendering. Each of the first two players to join receives {@value #UNITS_PER_PLAYER} units in a block; the
 * {@link MoveOrder}s of a player move its own units, at {@value #SPEED} m/s, until each reaches its place (REQ-MP-004,
 * REQ-MP-009, REQ-MP-013, REQ-MP-014, ADR-0130).
 *
 * <p>
 * Only the position of a unit is replicated ({@link StandardCodecs#TRANSFORMABLE}); its velocity and its place are
 * server state. An order naming units the sender does not have is refused and counted.
 * </p>
 */
final class Barracks
{
    /** The object type of the units. */
    static final String UNIT = "demo:unit";
    /** Units per player. */
    static final int UNITS_PER_PLAYER = 500;
    /** Players of the game. */
    static final int PLAYERS = 2;
    /** Units in a row of a block or of a formation. */
    static final int ROW = 10;
    /** Speed of a unit, in meters per second. */
    static final double SPEED = 4.0;

    /** Size of a unit, in meters. */
    private static final double UNIT_SIZE = 0.5;
    /** The slot of the steering, before the movement. */
    private static final int STEER_SLOT = MovementSystem.SLOT - 1;
    /** Distance between the blocks of the two players, in meters. */
    private static final double BLOCK_GAP = 100.0;

    /**
     * Builds the schema of one side: the position of a unit and the object type of the units.
     *
     * @return The schema.
     */
    static ReplicationSchema schema()
    {
        return new ReplicationSchemaBuilder().addTrait(StandardCodecs.TRANSFORMABLE)
                                             .addObjectType(UNIT, (objectId, ownerId) ->
                                             {
                                                 // A unit has no trait of its own on either side.
                                             })
                                             .build();
    }

    /** The session. */
    private final NetworkServer server;
    /** The world. */
    private final World world = new World();
    /** The server world. */
    private final ServerWorld replica;
    /** The positions. */
    private final TraitStorage<Transformable> positions;
    /** The velocities, server only. */
    private final TraitStorage<Movable> velocities;
    /** The units, per player slot. */
    private final long[][] units = new long[PLAYERS][UNITS_PER_PLAYER];
    /** The place of each unit, two values per unit, per player slot. */
    private final double[][] places = new double[PLAYERS][UNITS_PER_PLAYER * 2];
    /** {@code true} for a unit moving to its place, per player slot. */
    private final boolean[][] moving = new boolean[PLAYERS][UNITS_PER_PLAYER];
    /** The player id of each slot, {@code 0} for none. */
    private final int[] owners = new int[PLAYERS];
    /** The orders applied. */
    private int applied;
    /** The orders refused. */
    private int refused;

    /**
     * Creates the barracks.
     *
     * @param transport The transport of the server.
     * @param time The time.
     */
    Barracks(Transport transport, NetworkTime time)
    {
        final ServerConfig config = new ServerConfig("Barracks", OrdersExample.GAME, OrdersExample.VERSION);
        server = new NetworkServer(schema().configure(config, MoveOrder.TYPE), transport, time);
        replica = new ServerWorld(world, server, schema());
        positions = replica.register(StandardCodecs.TRANSFORMABLE);
        velocities = world.register(Movable.TYPE);
        world.addSystem(this::steer, STEER_SLOT);
        world.addSystem(new MovementSystem(world, positions, velocities), MovementSystem.SLOT);
        server.addPlayerListener(new PlayerListener()
        {
            @Override
            public void onPlayerJoined(PlayerInfo player)
            {
                enlist(player.getId());
            }
        });
        final MessageListener<MoveOrder> orders = this::order;
        server.addMessageListener(MoveOrder.TYPE, orders);
    }

    /**
     * Runs one step of the server world.
     *
     * @param stepSeconds The step duration, in seconds.
     */
    void update(double stepSeconds)
    {
        replica.update(stepSeconds);
    }

    /**
     * Returns the position of a unit.
     *
     * @param slot The player slot.
     * @param index The unit index.
     * @return The position.
     */
    Transformable positionOf(int slot, int index)
    {
        return positions.get(units[slot][index]);
    }

    /**
     * Returns the network id of a unit.
     *
     * @param slot The player slot.
     * @param index The unit index.
     * @return The network id.
     */
    int networkIdOf(int slot, int index)
    {
        return replica.getReplicated().get(units[slot][index]).getNetworkId();
    }

    /**
     * Tells whether a unit is moving.
     *
     * @return {@code true} if any unit is on its way.
     */
    boolean isMoving()
    {
        boolean any = false;
        for (int slot = 0; slot < PLAYERS && !any; slot++)
        {
            for (int i = 0; i < UNITS_PER_PLAYER && !any; i++)
            {
                any = moving[slot][i];
            }
        }
        return any;
    }

    /**
     * Returns the orders applied.
     *
     * @return The count.
     */
    int getApplied()
    {
        return applied;
    }

    /**
     * Returns the orders refused.
     *
     * @return The count.
     */
    int getRefused()
    {
        return refused;
    }

    /**
     * Returns the server world.
     *
     * @return The server world.
     */
    ServerWorld getReplica()
    {
        return replica;
    }

    /**
     * Closes the server world and the session.
     */
    void close()
    {
        replica.close();
        server.close();
    }

    /**
     * Gives a block of units to a player that joined, if a slot is free.
     *
     * @param playerId The player.
     */
    private void enlist(int playerId)
    {
        final int slot = slotOf(0);
        if (slot >= 0)
        {
            owners[slot] = playerId;
            for (int i = 0; i < UNITS_PER_PLAYER; i++)
            {
                final long unit = replica.create(UNIT, playerId);
                final int column = i % ROW;
                final int row = i / ROW;
                final double x = slot * BLOCK_GAP + column;
                final double y = row;
                final Transformable position = positions.add(unit);
                position.setPosition(x, y);
                position.setPreviousPosition(x, y);
                position.setSize(UNIT_SIZE, UNIT_SIZE);
                velocities.add(unit);
                units[slot][i] = unit;
            }
        }
    }

    /**
     * Applies an order of a player to its units, or refuses it.
     *
     * @param playerId The sender.
     * @param order The order.
     */
    private void order(int playerId, MoveOrder order)
    {
        final int slot = slotOf(playerId);
        final boolean group = order.first() >= 0 && order.count() > 0;
        if (slot < 0 || !group || order.count() > UNITS_PER_PLAYER - order.first())
        {
            refused++;
        }
        else
        {
            for (int k = 0; k < order.count(); k++)
            {
                final int index = order.first() + k;
                final int column = k % ROW;
                final int row = k / ROW;
                places[slot][index * 2] = order.x() + column;
                places[slot][index * 2 + 1] = order.y() + row;
                moving[slot][index] = true;
            }
            applied++;
        }
    }

    /**
     * Returns the first slot of a player.
     *
     * @param playerId The player, {@code 0} for a free slot.
     * @return The slot, {@code -1} if none.
     */
    private int slotOf(int playerId)
    {
        int found = -1;
        for (int slot = PLAYERS - 1; slot >= 0; slot--)
        {
            if (owners[slot] == playerId)
            {
                found = slot;
            }
        }
        return found;
    }

    /**
     * Steers each moving unit to its place: full speed towards it, then exactly on it once it is within one step.
     *
     * @param stepSeconds The step duration, in seconds.
     */
    private void steer(double stepSeconds)
    {
        for (int unit = 0; unit < PLAYERS * UNITS_PER_PLAYER; unit++)
        {
            final int slot = unit / UNITS_PER_PLAYER;
            final int index = unit % UNITS_PER_PLAYER;
            if (moving[slot][index])
            {
                steer(slot, index, stepSeconds);
            }
        }
    }

    /**
     * Steers one unit.
     *
     * @param slot The player slot.
     * @param index The unit index.
     * @param stepSeconds The step duration, in seconds.
     */
    private void steer(int slot, int index, double stepSeconds)
    {
        final long unit = units[slot][index];
        final Transformable position = positions.get(unit);
        final double dx = places[slot][index * 2] - position.getX();
        final double dy = places[slot][index * 2 + 1] - position.getY();
        final double distance = Math.sqrt(dx * dx + dy * dy);
        final Movable velocity = velocities.get(unit);
        if (distance <= SPEED * stepSeconds)
        {
            position.setPosition(places[slot][index * 2], places[slot][index * 2 + 1]);
            velocity.setVelocity(0.0, 0.0);
            moving[slot][index] = false;
        }
        else
        {
            velocity.setVelocity(dx / distance * SPEED, dy / distance * SPEED);
        }
    }
}
