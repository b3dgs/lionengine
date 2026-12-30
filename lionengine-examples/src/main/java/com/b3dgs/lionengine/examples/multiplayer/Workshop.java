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
import com.b3dgs.lionengine.dynamics.BodyType;
import com.b3dgs.lionengine.dynamics.DynamicsSystem;
import com.b3dgs.lionengine.dynamics.RigidBody;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.multiplayer.DynamicsCodecs;
import com.b3dgs.lionengine.multiplayer.ReplicationSchema;
import com.b3dgs.lionengine.multiplayer.ServerWorld;
import com.b3dgs.lionengine.multiplayer.StandardCodecs;
import com.b3dgs.lionengine.network.NetworkServer;
import com.b3dgs.lionengine.network.ServerConfig;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.physics.OrientedBox;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The server side of {@link ThrownToolsExample}: the only one that steps the bodies, over a floor it keeps for itself.
 */
final class Workshop
{
    /** Half width of the floor, in meters. */
    private static final double FLOOR_WIDTH = 20.0;
    /** Half thickness of the floor, in meters. */
    private static final double FLOOR_HEIGHT = 0.5;

    /** The session. */
    private final NetworkServer server;
    /** The replication. */
    private final ServerWorld replica;
    /** The positions. */
    private final TraitStorage<Transformable> positions;
    /** The bodies. */
    private final TraitStorage<RigidBody> bodies;

    /**
     * Creates the session, the world, its dynamics and its floor, whose top is at a height of {@code 0}.
     *
     * @param transport The transport of the session.
     * @param time The time of the session.
     */
    Workshop(Transport transport, Clock time)
    {
        final ReplicationSchema schema = Tools.schema();
        final ServerConfig config = new ServerConfig("Workshop", ThrownToolsExample.GAME, ThrownToolsExample.VERSION);
        server = new NetworkServer(schema.configure(config), transport, time);
        final World world = new World();
        replica = new ServerWorld(world, server, schema);
        positions = replica.register(StandardCodecs.TRANSFORMABLE);
        bodies = replica.register(DynamicsCodecs.RIGID_BODY);
        world.addSystem(new DynamicsSystem(world));

        final long floor = world.create();
        positions.add(floor).setPosition(0.0, -FLOOR_HEIGHT);
        final RigidBody body = bodies.add(floor);
        body.setType(BodyType.STATIC);
        body.setShape(new OrientedBox(0.0, 0.0, FLOOR_WIDTH, FLOOR_HEIGHT, 0.0));
    }

    /**
     * Throws a tool.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @param spin The angular velocity, in degrees per second.
     * @return The body, without shape.
     */
    RigidBody launch(double x, double y, double spin)
    {
        final long tool = replica.create(Tools.TOOL, 0);
        positions.add(tool).setPosition(x, y);
        final RigidBody body = bodies.add(tool);
        body.setVelocity(1.0, 0.0);
        body.setAngularVelocity(spin);
        return body;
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
     * Closes the world and the session.
     */
    void close()
    {
        replica.close();
        server.close();
    }
}
