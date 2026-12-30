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

import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.dynamics.RigidBody;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.multiplayer.ClientWorld;
import com.b3dgs.lionengine.multiplayer.DynamicsCodecs;
import com.b3dgs.lionengine.multiplayer.ReplicationSchema;
import com.b3dgs.lionengine.multiplayer.StandardCodecs;
import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.Transport;

/**
 * The client side of {@link ThrownToolsExample}: it steps no body, and knows no shape but those it receives.
 */
final class Visitor
{
    /** The session. */
    private final NetworkClient client;
    /** The replication. */
    private final ClientWorld replica;
    /** The bodies. */
    private final TraitStorage<RigidBody> bodies;

    /**
     * Creates the session and the world, and starts joining.
     *
     * @param server The address of the server.
     * @param transport The transport of the session.
     * @param time The time of the session.
     */
    Visitor(NetAddress server, Transport transport, Clock time)
    {
        final ReplicationSchema schema = Tools.schema();
        final ClientConfig config = new ClientConfig(server,
                                                     "Visitor",
                                                     ThrownToolsExample.GAME,
                                                     ThrownToolsExample.VERSION);
        client = new NetworkClient(schema.configure(config), transport, time);
        replica = new ClientWorld(new World(), client, schema);
        replica.register(StandardCodecs.TRANSFORMABLE);
        bodies = replica.register(DynamicsCodecs.RIGID_BODY);
        client.connect();
    }

    /**
     * Runs one step.
     *
     * @param stepSeconds The step, in seconds.
     */
    void update(double stepSeconds)
    {
        replica.update(stepSeconds);
    }

    /**
     * Returns the body received for a tool.
     *
     * @param networkId The network id of the tool, counted from {@code 1} in the order of their creation.
     * @return The body.
     */
    RigidBody getBody(int networkId)
    {
        return bodies.get(replica.findObject(networkId));
    }

    /**
     * Closes the world and the session.
     */
    void close()
    {
        replica.close();
        client.close();
    }
}
