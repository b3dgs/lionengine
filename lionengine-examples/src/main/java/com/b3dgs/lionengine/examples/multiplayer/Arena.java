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

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.multiplayer.ReplicationSchema;
import com.b3dgs.lionengine.multiplayer.ServerWorld;
import com.b3dgs.lionengine.network.NetworkServer;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.ServerConfig;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The server side of {@link ReplicationExample}: a session, its world of balls moved by a {@link MovementSystem}, and
 * the {@link ServerWorld} that replicates them.
 */
final class Arena
{
    /** The session. */
    private final NetworkServer server;
    /** The world. */
    private final World world;
    /** The server world. */
    private final ServerWorld replica;
    /** The positions. */
    private final TraitStorage<Transformable> positions;
    /** The velocities. */
    private final TraitStorage<Movable> velocities;
    /** The replicated balls. */
    private final Query balls;

    /**
     * Creates the arena: the session with the schema of the server, the world and its systems.
     *
     * @param transport The transport of the session.
     * @param time The time of the session.
     */
    Arena(Transport transport, NetworkTime time)
    {
        final ReplicationSchema schema = BallTraits.schema((objectId, ownerId) ->
        {
            // The server adds no trait of its own to a ball: an AI state would go here.
        });
        final ServerConfig config = new ServerConfig("Arena", ReplicationExample.GAME, ReplicationExample.VERSION);
        server = new NetworkServer(schema.configure(config), transport, time);
        world = new World();
        replica = new ServerWorld(world, server, schema);
        positions = replica.register(BallTraits.POSITION);
        velocities = replica.register(BallTraits.VELOCITY);
        world.addSystem(new MovementSystem(world, positions, velocities), MovementSystem.SLOT);
        balls = world.createQuery(replica.getReplicated());
    }

    /**
     * Creates a ball, alive from the next step.
     *
     * @param ownerId The owner player id.
     * @param x The horizontal position, in meters.
     * @param velocityX The horizontal velocity, in meters per second.
     * @param velocityY The vertical velocity, in meters per second.
     * @return The ball.
     */
    long spawn(int ownerId, double x, double velocityX, double velocityY)
    {
        final long ball = replica.create(BallTraits.BALL, ownerId);
        positions.add(ball).setPosition(x, 0.0);
        velocities.add(ball).setVelocity(velocityX, velocityY);
        return ball;
    }

    /**
     * Removes a ball at the end of the next step.
     *
     * @param ball The ball.
     */
    void remove(long ball)
    {
        world.remove(ball);
    }

    /**
     * Stops every ball.
     */
    void stop()
    {
        for (int i = 0; i < balls.getCount(); i++)
        {
            velocities.get(balls.getId(i)).setVelocity(0.0, 0.0);
        }
    }

    /**
     * Runs one step of the server world.
     *
     * @param stepSeconds The step, in seconds.
     */
    void update(double stepSeconds)
    {
        replica.update(stepSeconds);
    }

    /**
     * Tells whether a ball of a network id is at a position.
     *
     * @param networkId The network id.
     * @param x The horizontal position.
     * @param y The vertical position.
     * @return {@code true} if a ball has this network id and exactly this position.
     */
    boolean isAt(int networkId, double x, double y)
    {
        boolean at = false;
        for (int i = 0; !at && i < balls.getCount(); i++)
        {
            final long ball = balls.getId(i);
            if (replica.getReplicated().get(ball).getNetworkId() == networkId)
            {
                final Transformable position = positions.get(ball);
                at = Double.compare(position.getX(), x) == 0 && Double.compare(position.getY(), y) == 0;
            }
        }
        return at;
    }

    /**
     * Returns the number of balls.
     *
     * @return The count.
     */
    int getBalls()
    {
        return balls.getCount();
    }

    /**
     * Returns the snapshots not sent because they were too large.
     *
     * @return The count.
     */
    int getOversized()
    {
        return replica.getOversizedSnapshots();
    }

    /**
     * Closes the server world and the session.
     */
    void close()
    {
        replica.close();
        server.close();
    }
}
