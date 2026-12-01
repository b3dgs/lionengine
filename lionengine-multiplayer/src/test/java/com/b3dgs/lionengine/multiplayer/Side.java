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

import java.util.Map;
import java.util.TreeMap;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.Gravity;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Lifetime;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The world of one side of the tests: its schema with two object types ({@link TestTraits#BALL}, and
 * {@link TestTraits#CRATE} predicted) whose factories add a {@link Tag} and the actions of {@link TestInputs}, the
 * storages of the six test traits, and the encoded state of its replicated objects for comparisons.
 */
class Side
{
    /**
     * Registers a replicated trait in a server or client world.
     */
    @FunctionalInterface
    interface Registrar
    {
        /**
         * Registers a trait.
         *
         * @param <T> The trait class.
         * @param trait The trait.
         * @return Its storage.
         */
        <T> TraitStorage<T> register(ReplicatedTrait<T> trait);
    }

    /** The world. */
    final World world = new World();
    /** The factory of the balls. */
    final TagFactory balls = new TagFactory();
    /** The factory of the crates. */
    final TagFactory crates = new TagFactory();
    /** The schema of this side. */
    final ReplicationSchema schema;
    /** The tags, not replicated. */
    final TraitStorage<Tag> tags;
    /** Positions. */
    TraitStorage<Transformable> transforms;
    /** Velocities. */
    TraitStorage<Movable> moves;
    /** Gravities. */
    TraitStorage<Gravity> gravities;
    /** Jumps. */
    TraitStorage<Jumpable> jumps;
    /** Collisions. */
    TraitStorage<Collidable> collides;
    /** Lifetimes. */
    TraitStorage<Lifetime> lifetimes;
    /** The replication traits. */
    TraitStorage<Replicated> replicated;
    /** The replicated objects. */
    Query query;
    /** Writer of the comparisons. */
    private final NetWriter writer = new NetWriter(SnapshotMessage.CAPACITY);
    /** Reader of the comparisons. */
    private final NetReader reader = new NetReader(SnapshotMessage.CAPACITY);

    /**
     * Creates a side: its schema, and the tags its factories add.
     */
    Side()
    {
        schema = TestTraits.traits()
                           .addObjectType(TestTraits.BALL, balls)
                           .addPredictedObjectType(TestTraits.CRATE, crates)
                           .setActions(TestInputs.ACTIONS)
                           .build();
        tags = world.register(Tag.TYPE);
        balls.setTags(tags);
        crates.setTags(tags);
    }

    /**
     * Registers the six traits and keeps their storages.
     *
     * @param registrar The server or client world.
     * @param replication The replication traits.
     */
    final void bind(Registrar registrar, TraitStorage<Replicated> replication)
    {
        transforms = registrar.register(TestTraits.TRANSFORM);
        moves = registrar.register(TestTraits.MOVE);
        gravities = registrar.register(TestTraits.GRAVITY);
        jumps = registrar.register(TestTraits.JUMP);
        collides = registrar.register(TestTraits.COLLIDE);
        lifetimes = registrar.register(TestTraits.LIFETIME);
        replicated = replication;
        query = world.createQuery(replication);
    }

    /**
     * Returns the encoded state of the replicated objects.
     *
     * @return The traits encoded by their codecs, by network id.
     */
    Map<Integer, String> state()
    {
        final Map<Integer, String> state = new TreeMap<>();
        for (int i = 0; i < query.getCount(); i++)
        {
            final long objectId = query.getId(i);
            final Replicated mark = replicated.get(objectId);
            final StringBuilder text = new StringBuilder();
            text.append(mark.getTypeId()).append('/').append(mark.getOwnerId()).append(':');
            append(text, TestTraits.TRANSFORM, transforms, objectId);
            append(text, TestTraits.MOVE, moves, objectId);
            append(text, TestTraits.GRAVITY, gravities, objectId);
            append(text, TestTraits.JUMP, jumps, objectId);
            append(text, TestTraits.COLLIDE, collides, objectId);
            append(text, TestTraits.LIFETIME, lifetimes, objectId);
            state.put(Integer.valueOf(mark.getNetworkId()), text.toString());
        }
        return state;
    }

    /**
     * Appends the encoded value of a trait, or {@code -} without it.
     *
     * @param <T> The trait class.
     * @param text The text.
     * @param trait The trait.
     * @param storage Its storage.
     * @param objectId The object.
     */
    private <T> void append(StringBuilder text, ReplicatedTrait<T> trait, TraitStorage<T> storage, long objectId)
    {
        text.append(trait.id()).append('=');
        if (storage.has(objectId))
        {
            writer.clear();
            trait.codec().write(storage.get(objectId), writer);
            reader.load(writer);
            while (reader.getRemaining() > 0)
            {
                text.append(Integer.toHexString(reader.readByte() & 0xFF)).append(' ');
            }
        }
        else
        {
            text.append('-');
        }
        text.append(';');
    }
}
