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
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;

/**
 * The replicated traits of the schema bound to their storages in the world of a server or client world: registered on
 * the typed call of the game, the others at the first update (ADR-0113).
 */
final class WorldTraits
{
    /** The world. */
    private final World world;
    /** The schema. */
    private final ReplicationSchema schema;
    /** The replicated traits of the schema, by rank. */
    private final ReplicatedTrait<?>[] traits;
    /** The bindings, by trait rank, {@code null} until registered. */
    private final TraitBinding<?>[] bindings;

    /**
     * Creates the bindings of a world, none registered.
     *
     * @param world The world.
     * @param schema The schema.
     */
    WorldTraits(World world, ReplicationSchema schema)
    {
        this.world = world;
        this.schema = schema;
        traits = new ReplicatedTrait<?>[schema.getTraitCount()];
        schema.copyTraits(traits);
        bindings = new TraitBinding<?>[traits.length];
    }

    /**
     * Registers a replicated trait of the schema in the world.
     *
     * @param <T> The trait class.
     * @param trait The replicated trait.
     * @return Its storage.
     * @throws IllegalArgumentException If the trait is {@code null} or not in the schema, or if the world refuses its
     *             trait type (already registered by the game).
     * @throws IllegalStateException If the trait is already registered in this world.
     */
    <T> TraitStorage<T> register(ReplicatedTrait<T> trait)
    {
        final int rank = schema.rankOf(trait);
        if (rank < 0)
        {
            throw new IllegalArgumentException("Replicated trait not in the schema: " + trait);
        }
        if (bindings[rank] != null)
        {
            throw new IllegalStateException("Replicated trait already registered in this world: " + trait);
        }
        final TraitBinding<T> binding = bind(trait);
        bindings[rank] = binding;
        return binding.storage();
    }

    /**
     * Registers the replicated traits the game did not register.
     */
    void registerAll()
    {
        for (int i = 0; i < bindings.length; i++)
        {
            if (bindings[i] == null)
            {
                bindings[i] = bind(traits[i]);
            }
        }
    }

    /**
     * Returns the number of replicated traits.
     *
     * @return The count of the schema.
     */
    int size()
    {
        return bindings.length;
    }

    /**
     * Tells whether an alive object has a replicated trait, once every trait is registered.
     *
     * @param rank The trait rank.
     * @param objectId The object, alive.
     * @return {@code true} if attached.
     */
    boolean has(int rank, long objectId)
    {
        return bindings[rank].has(objectId);
    }

    /**
     * Writes a replicated trait of an object with its codec.
     *
     * @param rank The trait rank.
     * @param objectId The object, alive, having the trait.
     * @param writer The writer.
     */
    void write(int rank, long objectId, NetWriter writer)
    {
        bindings[rank].write(objectId, writer);
    }

    /**
     * Reads a replicated trait of an object with its codec, adding the trait if the object lacks it.
     *
     * @param rank The trait rank.
     * @param reader The reader.
     * @param objectId The object, alive.
     * @return {@code true} if the trait was added.
     */
    boolean read(int rank, NetReader reader, long objectId)
    {
        return bindings[rank].read(reader, objectId);
    }

    /**
     * Removes a replicated trait of an object, if it has it.
     *
     * @param rank The trait rank.
     * @param objectId The object, alive.
     * @return {@code true} if a removal was recorded.
     */
    boolean remove(int rank, long objectId)
    {
        return bindings[rank].remove(objectId);
    }

    /**
     * Returns the id of a replicated trait.
     *
     * @param rank The trait rank.
     * @return The registry id.
     */
    String getId(int rank)
    {
        return traits[rank].id();
    }

    /**
     * Reads the older value of an interpolation of a trait, or a value to check, into an instance outside the world.
     *
     * @param rank The trait rank.
     * @param reader The reader, on the first byte of the trait.
     */
    void readFrom(int rank, NetReader reader)
    {
        bindings[rank].readFrom(reader);
    }

    /**
     * Reads the newer value of an interpolation of a trait.
     *
     * @param rank The trait rank.
     * @param reader The reader, on the first byte of the trait.
     */
    void readTo(int rank, NetReader reader)
    {
        bindings[rank].readTo(reader);
    }

    /**
     * Interpolates a trait of an object between the values read last by {@link #readFrom(int, NetReader)} and
     * {@link #readTo(int, NetReader)}.
     *
     * @param rank The trait rank.
     * @param ratio The ratio, in {@code [0, 1]}.
     * @param objectId The object, alive, with the trait holding the older value.
     * @return {@code true} if the codec interpolated, {@code false} if it does not.
     */
    boolean interpolate(int rank, double ratio, long objectId)
    {
        return bindings[rank].interpolate(ratio, objectId);
    }

    /**
     * Tells whether a trait type of the world is a replicated trait of the schema.
     *
     * @param typeId The type ID in the world.
     * @return {@code true} if a registered replicated trait has this type ID.
     */
    boolean contains(int typeId)
    {
        boolean found = false;
        for (int i = 0; !found && i < bindings.length; i++)
        {
            found = bindings[i] != null && bindings[i].storage().getTypeId() == typeId;
        }
        return found;
    }

    /**
     * Registers a trait type and binds it to its codec.
     *
     * @param <T> The trait class.
     * @param trait The replicated trait.
     * @return The binding.
     */
    private <T> TraitBinding<T> bind(ReplicatedTrait<T> trait)
    {
        return new TraitBinding<>(trait, world.register(trait.type()));
    }
}
