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
import com.b3dgs.lionengine.multiplayer.ServerWorld;
import com.b3dgs.lionengine.network.NetworkServer;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.PlayerInfo;
import com.b3dgs.lionengine.network.PlayerListener;
import com.b3dgs.lionengine.network.ServerConfig;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The server side of {@link PredictionExample}: a sprinter for the first player, moved by {@link Sprinter} from the
 * input of its player, and a gust of wind that pushes it once, a rule only the server knows (REQ-MP-011, ADR-0127).
 */
final class Stadium
{
    /** The slot of the running system. */
    private static final int RUN_SLOT = 1000;
    /** Ticks between the creation of the sprinter and the gust: 2.5 s. */
    private static final int GUST_DELAY = 150;
    /** The push of the gust, in meters. */
    static final double GUST = 1.0;

    /** The session. */
    private final NetworkServer server;
    /** The world. */
    private final World world;
    /** The server world. */
    private final ServerWorld replica;
    /** The positions. */
    private final TraitStorage<Transformable> positions;
    /** The sprinter, {@link World#NO_OBJECT} before the player joins. */
    private long sprinter = World.NO_OBJECT;
    /** The player of the sprinter. */
    private int owner;
    /** The tick of the gust. */
    private int gustTick;
    /** The jumps. */
    private int jumps;

    /**
     * Creates the stadium.
     *
     * @param transport The transport of the server.
     * @param time The time.
     */
    Stadium(Transport transport, NetworkTime time)
    {
        final ReplicationSchema schema = Sprinter.schema((objectId, ownerId) ->
        {
            // The server adds no trait of its own to a sprinter.
        });
        final ServerConfig config = new ServerConfig("Stadium", PredictionExample.GAME, PredictionExample.VERSION);
        server = new NetworkServer(schema.configure(config), transport, time);
        world = new World();
        replica = new ServerWorld(world, server, schema);
        positions = replica.register(BallTraits.POSITION);
        world.addSystem(this::run, RUN_SLOT);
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
     * Returns the position of the sprinter.
     *
     * @return The horizontal position, in meters, {@code 0} before the sprinter exists.
     */
    double getX()
    {
        double x = 0.0;
        if (world.isAlive(sprinter))
        {
            x = positions.get(sprinter).getX();
        }
        return x;
    }

    /**
     * Returns the jumps of the sprinter.
     *
     * @return The count.
     */
    int getJumps()
    {
        return jumps;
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
     * Creates the sprinter of a player that joined, if none yet.
     *
     * @param playerId The player.
     */
    private void join(int playerId)
    {
        if (sprinter == World.NO_OBJECT)
        {
            owner = playerId;
            sprinter = replica.create(Sprinter.TYPE, playerId);
            positions.add(sprinter).setPosition(0.0, 0.0);
            gustTick = replica.getTick() + GUST_DELAY;
        }
    }

    /**
     * Moves the sprinter from the input of its player, then lets the gust push it at its tick: the system of the
     * world, run by the server world's update after it set the input of the tick.
     *
     * @param stepSeconds The step duration, in seconds.
     */
    private void run(double stepSeconds)
    {
        if (world.isAlive(sprinter))
        {
            final Transformable position = positions.get(sprinter);
            if (Sprinter.move(replica.inputOf(owner), position, stepSeconds))
            {
                jumps++;
            }
            if (replica.getTick() == gustTick)
            {
                position.setPosition(position.getX() + GUST, position.getY());
            }
        }
    }
}
