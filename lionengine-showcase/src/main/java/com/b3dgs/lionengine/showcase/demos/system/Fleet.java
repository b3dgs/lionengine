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
package com.b3dgs.lionengine.showcase.demos.system;

import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.multiplayer.ServerWorld;
import com.b3dgs.lionengine.multiplayer.StandardCodecs;
import com.b3dgs.lionengine.network.NetworkServer;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.showcase.demos.Turn;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The first computer of the demo of the network: it moves the boats and sends their state to the other one.
 *
 * @since 11.0.0
 */
final class Fleet
{
    /** The width of the lake, in meters. */
    static final double WIDTH = 30.0;
    /** The height of the lake, in meters. */
    static final double HEIGHT = 22.2;
    /** The radius of a boat, in meters. */
    static final double RADIUS = 1.0;
    /** The number of boats, the first one steered by the player. */
    static final int BOAT_COUNT = 6;
    /** The speed of a boat, in meters per second. */
    private static final double SPEED = 9.0;
    /** The seed of the first places. */
    private static final long SEED = 12L;

    /** The session. */
    private final NetworkServer server;
    /** The boats, sent to the other computer. */
    private final ServerWorld replica;
    /** The places of the boats. */
    private final TraitStorage<Transformable> places;
    /** The speeds of the boats. */
    private final TraitStorage<Movable> speeds;
    /** The identifiers of the boats. */
    private final long[] boats = new long[BOAT_COUNT];

    /**
     * Opens the session.
     *
     * @param transport The link to the other computer.
     * @param time The time.
     */
    Fleet(Transport transport, Clock time)
    {
        super();

        final World world = new World();
        server = new NetworkServer(Session.createConfig(), transport, time);
        replica = new ServerWorld(world, server, Session.createSchema());
        places = replica.register(StandardCodecs.TRANSFORMABLE);
        speeds = replica.register(StandardCodecs.MOVABLE);
        world.addSystem(new TransformCaptureSystem(world));
        world.addSystem(new MovementSystem(world));
        final RandomSource random = new RandomSource(SEED);
        for (int i = 0; i < BOAT_COUNT; i++)
        {
            boats[i] = replica.create(Session.BOAT, 0);
            places.add(boats[i]).setPosition(random.nextDouble(RADIUS, WIDTH - RADIUS),
                                             random.nextDouble(RADIUS, HEIGHT - RADIUS));
            final double angle = random.nextDouble(0.0, Math.TAU);
            speeds.add(boats[i]).setVelocity(SPEED * Turn.cos(angle), SPEED * Turn.sin(angle));
        }
        world.flush();
    }

    /**
     * Steers the boat of the player.
     *
     * @param x The move to the right, from -1 to 1.
     * @param y The move upwards, from -1 to 1.
     */
    void steer(double x, double y)
    {
        speeds.get(boats[0]).setVelocity(x * SPEED, y * SPEED);
    }

    /**
     * Turns the boats at the sides of the lake, then moves and sends them.
     *
     * @param seconds The time of the step, in seconds.
     */
    void update(double seconds)
    {
        for (final long boat : boats)
        {
            final Transformable place = places.get(boat);
            final Movable speed = speeds.get(boat);
            speed.setVelocity(turn(place.getX(), speed.getVelocityX(), WIDTH),
                              turn(place.getY(), speed.getVelocityY(), HEIGHT));
        }
        replica.update(seconds);
    }

    /**
     * Returns the speed after a side.
     *
     * @param place The place, in meters.
     * @param speed The speed, in meters per second.
     * @param size The size of the lake, in meters.
     * @return The speed away from a side that is reached.
     */
    private static double turn(double place, double speed, double size)
    {
        double turned = speed;
        if (place < RADIUS)
        {
            turned = Math.abs(speed);
        }
        else if (place > size - RADIUS)
        {
            turned = -Math.abs(speed);
        }
        return turned;
    }

    /**
     * Returns the place of a boat.
     *
     * @param index The boat.
     * @return The place, in meters.
     */
    Transformable getPlace(int index)
    {
        return places.get(boats[index]);
    }

    /**
     * Returns the number that the network gives a boat.
     *
     * @param index The boat.
     * @return The number, the same on both computers.
     */
    int getNumber(int index)
    {
        return replica.getReplicated().get(boats[index]).getNetworkId();
    }

    /**
     * Closes the session and its transport.
     */
    void close()
    {
        replica.close();
        server.close();
    }
}
