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
package com.b3dgs.lionengine.multiplayer;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.MessageType;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.ServerConfig;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * One side of a level replicated with the standard codecs: a world, its schema (rocks, and runners predicted by their
 * owner), the storages of {@link StandardCodecs#TRANSFORMABLE} and {@link StandardCodecs#MOVABLE}, and a
 * {@link MovementSystem} excluding the proxies on a client: the fixture of the host and epoch tests (ADR-0130).
 */
final class StandardLevel
{
    /** Object type of the rocks. */
    static final String ROCK = "test:rock";
    /** Object type of the runners, predicted. */
    static final String RUNNER = "test:runner";
    /** Game id. */
    static final String GAME = "test:standard";
    /** Game version. */
    static final int VERSION = 1;
    /** One step at 60 Hz, in seconds. */
    static final double STEP = 1.0 / 60.0;
    /** One step at 60 Hz, in nanoseconds. */
    static final long STEP_NANOS = 16_666_667L;

    /**
     * Builds the schema of a side, the factories adding nothing.
     *
     * @return The schema.
     */
    static ReplicationSchema schema()
    {
        final ReplicatedTypeFactory none = (objectId, ownerId) ->
        {
            // The replicated traits are added by the snapshots or by the server game code.
        };
        return new ReplicationSchemaBuilder().addTrait(StandardCodecs.TRANSFORMABLE)
                                             .addTrait(StandardCodecs.MOVABLE)
                                             .addObjectType(ROCK, none)
                                             .addPredictedObjectType(RUNNER, none)
                                             .build();
    }

    /**
     * Returns the server configuration of the schema.
     *
     * @param gameTypes The game message types.
     * @return The configuration.
     */
    static ServerConfig serverConfig(MessageType<?>... gameTypes)
    {
        return schema().configure(new ServerConfig("Test", GAME, VERSION), gameTypes);
    }

    /**
     * Returns a client configuration of the schema.
     *
     * @param server The server address.
     * @param name The player name.
     * @param gameTypes The game message types.
     * @return The configuration.
     */
    static ClientConfig clientConfig(NetAddress server, String name, MessageType<?>... gameTypes)
    {
        return schema().configure(new ClientConfig(server, name, GAME, VERSION), gameTypes);
    }

    /** The world. */
    final World world = new World();
    /** The schema. */
    final ReplicationSchema schema = schema();
    /** The positions. */
    TraitStorage<Transformable> transforms;
    /** The velocities. */
    TraitStorage<Movable> moves;
    /** The server world, {@code null} on a client. */
    ServerWorld server;
    /** The client world, {@code null} on the server. */
    ClientWorld client;

    /**
     * Binds the server world of this level.
     *
     * @param replica The server world, of {@link #world}.
     * @return This level.
     */
    StandardLevel bind(ServerWorld replica)
    {
        server = replica;
        transforms = replica.register(StandardCodecs.TRANSFORMABLE);
        moves = replica.register(StandardCodecs.MOVABLE);
        world.addSystem(new MovementSystem(world, transforms, moves), MovementSystem.SLOT);
        return this;
    }

    /**
     * Binds a client world of this level.
     *
     * @param replica The client world, of {@link #world}.
     * @return This level.
     */
    StandardLevel bind(ClientWorld replica)
    {
        client = replica;
        transforms = replica.register(StandardCodecs.TRANSFORMABLE);
        moves = replica.register(StandardCodecs.MOVABLE);
        final TraitStorage<?>[] excluded =
        {
            replica.getProxies()
        };
        world.addSystem(new MovementSystem(world, transforms, moves, excluded), MovementSystem.SLOT);
        return this;
    }

    /**
     * Creates an object on the server, at a position with a velocity.
     *
     * @param type The object type.
     * @param ownerId The owner.
     * @param x The horizontal position, in meters.
     * @param velocityX The horizontal velocity, in meters per second.
     * @return The object.
     */
    long create(String type, int ownerId, double x, double velocityX)
    {
        final long objectId = server.create(type, ownerId);
        transforms.add(objectId).setPosition(x, 0.0);
        moves.add(objectId).setVelocity(velocityX, 0.0);
        return objectId;
    }

    /**
     * Returns the horizontal position of a replicated object on the client.
     *
     * @param networkId The network id.
     * @return The position, or {@link Double#NaN} if the client has no such object.
     */
    double clientX(int networkId)
    {
        final long objectId = client.findObject(networkId);
        double x = Double.NaN;
        if (objectId != World.NO_OBJECT)
        {
            x = transforms.get(objectId).getX();
        }
        return x;
    }

    /**
     * Returns the horizontal position of an object on the server.
     *
     * @param objectId The object.
     * @return The position.
     */
    double serverX(long objectId)
    {
        return transforms.get(objectId).getX();
    }
}
