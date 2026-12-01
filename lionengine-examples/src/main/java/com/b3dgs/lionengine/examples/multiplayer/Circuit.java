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
import com.b3dgs.lionengine.multiplayer.InputFrame;
import com.b3dgs.lionengine.multiplayer.ReplicationSchema;
import com.b3dgs.lionengine.multiplayer.ServerWorld;
import com.b3dgs.lionengine.network.NetworkServer;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.PlayerInfo;
import com.b3dgs.lionengine.network.PlayerListener;
import com.b3dgs.lionengine.network.ServerConfig;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The server side of {@link NetworkInputExample}: a car per player, driven by the {@link Driver} from the input of
 * its player ({@link ServerWorld#inputOf(int)}), and the home orders applied when received (REQ-MP-009, ADR-0116).
 */
final class Circuit
{
    /** The slot of the driving system. */
    private static final int DRIVE_SLOT = 1000;

    /** The session. */
    private final NetworkServer server;
    /** The world. */
    private final World world;
    /** The server world. */
    private final ServerWorld replica;
    /** The positions. */
    private final TraitStorage<Transformable> positions;
    /** The driver of the car. */
    private final Driver driver = new Driver();
    /** The car, {@link World#NO_OBJECT} before the player joins. */
    private long car = World.NO_OBJECT;
    /** The player of the car. */
    private int owner;
    /** The orders applied. */
    private int orders;

    /**
     * Creates the circuit.
     *
     * @param transport The transport of the server.
     * @param time The time.
     */
    Circuit(Transport transport, NetworkTime time)
    {
        final ReplicationSchema schema = Driver.schema((objectId, ownerId) ->
        {
            // The server adds no trait of its own to a car.
        });
        final ServerConfig config = new ServerConfig("Circuit", NetworkInputExample.GAME, NetworkInputExample.VERSION);
        server = new NetworkServer(schema.configure(config, HomeOrder.TYPE), transport, time);
        world = new World();
        replica = new ServerWorld(world, server, schema);
        positions = replica.register(BallTraits.POSITION);
        world.addSystem(this::drive, DRIVE_SLOT);
        server.addMessageListener(HomeOrder.TYPE, (senderId, order) -> home(senderId, order.x()));
    }

    /**
     * Starts creating a car for the first player that joins.
     */
    void open()
    {
        server.addPlayerListener(new PlayerListener()
        {
            @Override
            public void onPlayerJoined(PlayerInfo player)
            {
                join(player.getId());
            }
        });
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
     * Returns the position of the car.
     *
     * @return The horizontal position, in meters, {@code 0} before the car exists.
     */
    double getX()
    {
        double x = 0.0;
        if (world.isAlive(car))
        {
            x = positions.get(car).getX();
        }
        return x;
    }

    /**
     * Returns the jumps of the car.
     *
     * @return The count.
     */
    int getJumps()
    {
        return driver.getJumps();
    }

    /**
     * Returns the orders applied.
     *
     * @return The count.
     */
    int getOrders()
    {
        return orders;
    }

    /**
     * Returns the input frame applied to the player at the last tick.
     *
     * @return The frame, or {@code null} before the player joins.
     */
    InputFrame getFrame()
    {
        InputFrame frame = null;
        if (car != World.NO_OBJECT)
        {
            frame = replica.frameOf(owner);
        }
        return frame;
    }

    /**
     * Returns the input frames dropped because too far ahead.
     *
     * @return The count.
     */
    int getDroppedFrames()
    {
        return replica.getDroppedFrames();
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
     * Creates the car of a player that joined, if none yet.
     *
     * @param playerId The player.
     */
    private void join(int playerId)
    {
        if (car == World.NO_OBJECT)
        {
            owner = playerId;
            car = replica.create(Driver.CAR, playerId);
            positions.add(car).setPosition(0.0, 0.0);
        }
    }

    /**
     * Drives the car from the input of its player: the system of the world, run by the server world's update after it
     * set the input of the tick.
     *
     * @param stepSeconds The step duration, in seconds.
     */
    private void drive(double stepSeconds)
    {
        if (world.isAlive(car))
        {
            driver.drive(replica.inputOf(owner), positions.get(car), stepSeconds);
        }
    }

    /**
     * Applies a home order of the player: its car goes to the position ordered, in the tick it is received.
     *
     * @param senderId The player.
     * @param x The position ordered, in meters.
     */
    private void home(int senderId, double x)
    {
        if (senderId == owner && world.isAlive(car))
        {
            positions.get(car).setPosition(x, 0.0);
            orders++;
        }
    }
}
