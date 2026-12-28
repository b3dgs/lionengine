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
package com.b3dgs.lionengine.examples.multiplayer.shooting;

import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.examples.multiplayer.BallTraits;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.multiplayer.ClientWorld;
import com.b3dgs.lionengine.multiplayer.ReplicationSchema;
import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The player of {@link ShootingExample}: it holds its fire until the target it sees covers the middle of the sight.
 */
final class Shooter
{
    /** The network id of the target, the first object of the server. */
    private static final int TARGET_ID = 1;
    /** The largest distance of the target seen from the sight at which the player shoots, in meters. */
    private static final double AIM = 0.06;

    /** The session. */
    private final NetworkClient client;
    /** The client world. */
    private final ClientWorld replica;
    /** The positions. */
    private final TraitStorage<Transformable> positions;
    /** The devices of the player. */
    private final InputState devices = new InputState(new BindingsBuilder().bind(Range.FIRE, Key.SPACE).build());

    /**
     * Creates the player and starts its connection.
     *
     * @param address The address of the server.
     * @param transport The transport.
     * @param time The time.
     */
    Shooter(NetAddress address, Transport transport, Clock time)
    {
        final ReplicationSchema schema = Range.schema();
        client = new NetworkClient(schema.configure(new ClientConfig(address,
                                                                     "Shooter",
                                                                     ShootingExample.GAME,
                                                                     ShootingExample.VERSION)),
                                   transport,
                                   time);
        replica = new ClientWorld(new World(), client, schema);
        positions = replica.register(BallTraits.POSITION);
        replica.setInputSource(devices);
        client.connect();
    }

    /**
     * Shoots if the target seen covers the sight, then runs one step of the client world.
     *
     * @param stepSeconds The step duration, in seconds.
     */
    void update(double stepSeconds)
    {
        if (isAimed())
        {
            devices.press(Key.SPACE);
        }
        else
        {
            devices.release(Key.SPACE);
        }
        devices.advance();
        replica.update(stepSeconds);
    }

    /**
     * Closes the client world and the session.
     */
    void close()
    {
        replica.close();
        client.close();
    }

    /**
     * Tells whether the target shown covers the sight.
     *
     * @return {@code true} to shoot.
     */
    private boolean isAimed()
    {
        final long target = replica.findObject(TARGET_ID);
        return target != World.NO_OBJECT && Math.abs(positions.get(target).getX()) < AIM;
    }
}
