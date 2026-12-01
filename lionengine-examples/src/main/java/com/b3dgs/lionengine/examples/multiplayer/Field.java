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
 * The server side of {@link RelevanceExample}: a field of balls bouncing on its edges, a view that limits what a
 * player receives, the snapshot limit with a listener of the snapshots not sent, and a minimap sent to everyone once
 * per second (REQ-MP-006, REQ-MP-012, ADR-0114).
 */
final class Field
{
    /** Half width of the field, in meters. */
    static final double HALF_WIDTH = 100.0;
    /** Half height of the field, in meters. */
    static final double HALF_HEIGHT = 50.0;

    /** Steps between two minimaps: one second. */
    private static final int MINIMAP_STEPS = RelevanceExample.STEPS_PER_SECOND;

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
    /** The minimap sent. */
    private final Minimap minimap = new Minimap();
    /** The snapshots reported too large. */
    private int reported;
    /** The largest snapshot a player received within the limit, from the last report, in bytes. */
    private int reportedLimit;
    /** The steps run. */
    private int steps;

    /**
     * Creates the field.
     *
     * @param transport The transport of the server.
     * @param time The time.
     */
    Field(Transport transport, NetworkTime time)
    {
        final ReplicationSchema schema = BallTraits.schema((objectId, ownerId) ->
        {
            // The server adds no trait of its own to a ball.
        });
        final ServerConfig config = new ServerConfig("Field", RelevanceExample.GAME, RelevanceExample.VERSION);
        server = new NetworkServer(schema.configure(config, Minimap.TYPE), transport, time);
        world = new World();
        replica = new ServerWorld(world, server, schema);
        positions = replica.register(BallTraits.POSITION);
        velocities = replica.register(BallTraits.VELOCITY);
        world.addSystem(new MovementSystem(world, positions, velocities), MovementSystem.SLOT);
        balls = world.createQuery(replica.getReplicated());
    }

    /**
     * Starts reporting the snapshots not sent, and limits what a player receives to the balls within a view around the
     * center of the field.
     *
     * @param playerId The player.
     * @param half The half size of its view, in meters.
     */
    void watch(int playerId, double half)
    {
        replica.setOversizedListener((player, tick, size, maxSize) ->
        {
            reported++;
            reportedLimit = maxSize;
        });
        replica.setRelevanceFilter((player, objectId) -> player != playerId || isWithin(objectId, half));
    }

    /**
     * Makes every ball relevant to every player, and sets the snapshot limit.
     *
     * @param fragments The limit, in fragments of a player's connection.
     */
    void showAll(int fragments)
    {
        replica.setRelevanceFilter(null);
        replica.setMaxSnapshotFragments(fragments);
    }

    /**
     * Creates a ball.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @param velocityX The horizontal velocity, in meters per second.
     * @param velocityY The vertical velocity, in meters per second.
     */
    void spawn(double x, double y, double velocityX, double velocityY)
    {
        final long ball = replica.create(BallTraits.BALL, 0);
        positions.add(ball).setPosition(x, y);
        velocities.add(ball).setVelocity(velocityX, velocityY);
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
     * Runs one step: the balls turn back at the edges, the server world updates, and once per second the minimap
     * leaves for everyone.
     *
     * @param stepSeconds The step duration, in seconds.
     */
    void update(double stepSeconds)
    {
        for (int i = 0; i < balls.getCount(); i++)
        {
            bounce(balls.getId(i));
        }
        replica.update(stepSeconds);
        steps++;
        if (steps % MINIMAP_STEPS == 0 && server.getPlayers().size() > 0)
        {
            minimap.clear();
            for (int i = 0; i < balls.getCount(); i++)
            {
                final Transformable position = positions.get(balls.getId(i));
                minimap.add(cell(position.getX(), HALF_WIDTH, Minimap.COLUMNS),
                            cell(position.getY(), HALF_HEIGHT, Minimap.ROWS));
            }
            server.sendToAll(Minimap.TYPE, minimap);
        }
    }

    /**
     * Tells whether a ball is at a position.
     *
     * @param networkId The network id of the ball.
     * @param x The horizontal position.
     * @param y The vertical position.
     * @return {@code true} if a ball of this network id is exactly there.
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
     * Returns the balls within a view.
     *
     * @param half The half size of the view, in meters.
     * @return The count.
     */
    int countWithin(double half)
    {
        int count = 0;
        for (int i = 0; i < balls.getCount(); i++)
        {
            if (isWithin(balls.getId(i), half))
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Returns the balls.
     *
     * @return The count.
     */
    int getBalls()
    {
        return balls.getCount();
    }

    /**
     * Returns the snapshots reported too large.
     *
     * @return The count.
     */
    int getReported()
    {
        return reported;
    }

    /**
     * Returns the limit in bytes of the last report.
     *
     * @return The bytes, {@code 0} without report.
     */
    int getReportedLimit()
    {
        return reportedLimit;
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
     * Tells whether a ball is within a view around the center.
     *
     * @param ball The ball.
     * @param half The half size of the view, in meters.
     * @return {@code true} if within.
     */
    private boolean isWithin(long ball, double half)
    {
        final Transformable position = positions.get(ball);
        return Math.abs(position.getX()) < half && Math.abs(position.getY()) < half;
    }

    /**
     * Turns a ball back when it leaves the field.
     *
     * @param ball The ball.
     */
    private void bounce(long ball)
    {
        final Transformable position = positions.get(ball);
        final Movable velocity = velocities.get(ball);
        double velocityX = velocity.getVelocityX();
        double velocityY = velocity.getVelocityY();
        if (Math.abs(position.getX()) > HALF_WIDTH && position.getX() * velocityX > 0.0)
        {
            velocityX = -velocityX;
        }
        if (Math.abs(position.getY()) > HALF_HEIGHT && position.getY() * velocityY > 0.0)
        {
            velocityY = -velocityY;
        }
        velocity.setVelocity(velocityX, velocityY);
    }

    /**
     * Returns the cell of a coordinate.
     *
     * @param value The coordinate, in meters.
     * @param half The half size of the field on this axis, in meters.
     * @param cells The cells on this axis.
     * @return The cell, in {@code [0, cells)}.
     */
    private static int cell(double value, double half, int cells)
    {
        final int cell = (int) Math.floor((value + half) / (2.0 * half) * cells);
        return Math.clamp(cell, 0, cells - 1);
    }
}
