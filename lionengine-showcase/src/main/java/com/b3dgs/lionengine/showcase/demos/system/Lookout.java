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
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.multiplayer.ClientWorld;
import com.b3dgs.lionengine.multiplayer.StandardCodecs;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The second computer of the demo of the network: it knows the boats only from what it receives.
 *
 * @since 11.0.0
 */
final class Lookout
{
    /** How far behind the boats are shown when they are smoothed, in seconds. */
    private static final double DELAY = 0.15;

    /** The session. */
    private final NetworkClient client;
    /** The boats received. */
    private final ClientWorld replica;
    /** Their places. */
    private final TraitStorage<Transformable> places;

    /**
     * Joins the session.
     *
     * @param server The address of the first computer.
     * @param transport The link to it.
     * @param time The time.
     */
    Lookout(NetAddress server, Transport transport, Clock time)
    {
        super();

        client = new NetworkClient(Session.createConfig().toClient(server, "Lookout"), transport, time);
        final World world = new World();
        replica = new ClientWorld(world, client, Session.createSchema());
        places = replica.register(StandardCodecs.TRANSFORMABLE);
        replica.register(StandardCodecs.MOVABLE);
        world.addSystem(new TransformCaptureSystem(world));
        client.connect();
    }

    /**
     * Chooses how the boats are shown.
     *
     * @param smooth {@code true} to move them between two states received, {@code false} to show the last one as it is.
     */
    void setSmooth(boolean smooth)
    {
        replica.setInterpolationDelay(smooth ? DELAY : 0.0);
    }

    /**
     * Reads what was received.
     *
     * @param seconds The time of the step, in seconds.
     */
    void update(double seconds)
    {
        replica.update(seconds);
    }

    /**
     * Returns the place of a boat.
     *
     * @param number The number that the network gives the boat.
     * @return The place, in meters, {@code null} while the boat is not received.
     */
    Transformable getPlace(int number)
    {
        final long boat = replica.findObject(number);
        return boat == World.NO_OBJECT ? null : places.get(boat);
    }

    /**
     * Leaves the session and closes the transport.
     */
    void close()
    {
        replica.close();
        client.close();
    }
}
