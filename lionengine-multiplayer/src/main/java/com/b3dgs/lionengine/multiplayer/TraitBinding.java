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
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;

/**
 * A replicated trait bound to its storage in one world: the codec and the storage share their trait class, so that
 * traits are written and read without cast (ADR-0113). Two instances outside the world hold the older and the newer
 * value of an interpolation (ADR-0123).
 *
 * @param <T> The trait class.
 * @param trait The replicated trait.
 * @param storage Its storage, registered from {@code trait.type()}.
 * @param from The older value of an interpolation, created by {@code trait.type()}, owned by this binding.
 * @param to The newer value of an interpolation, created by {@code trait.type()}, owned by this binding.
 */
record TraitBinding<T>(ReplicatedTrait<T> trait, TraitStorage<T> storage, T from, T to)
{
    /**
     * Binds a replicated trait to its storage, and creates the two values of an interpolation.
     *
     * @param trait The replicated trait.
     * @param storage Its storage, registered from {@code trait.type()}.
     */
    TraitBinding(ReplicatedTrait<T> trait, TraitStorage<T> storage)
    {
        this(trait, storage, trait.type().create(), trait.type().create());
    }

    /**
     * Reads the older value of an interpolation, from its reset state.
     *
     * @param reader The reader, on the first byte of the trait.
     */
    void readFrom(NetReader reader)
    {
        trait.type().reset(from);
        trait.codec().read(reader, from);
    }

    /**
     * Reads the newer value of an interpolation, from its reset state.
     *
     * @param reader The reader, on the first byte of the trait.
     */
    void readTo(NetReader reader)
    {
        trait.type().reset(to);
        trait.codec().read(reader, to);
    }

    /**
     * Interpolates between the older and the newer value read last into the trait of an object, which holds the older
     * value.
     *
     * @param ratio The ratio, in {@code [0, 1]}.
     * @param objectId The object, alive, with the trait.
     * @return {@code true} if the codec interpolated, {@code false} if it does not.
     */
    boolean interpolate(double ratio, long objectId)
    {
        return trait.codec().interpolate(from, to, ratio, storage.get(objectId));
    }

    /**
     * Tells whether an alive object has the trait.
     *
     * @param objectId The object, alive.
     * @return {@code true} if attached.
     */
    boolean has(long objectId)
    {
        return storage.has(objectId);
    }

    /**
     * Writes the trait of an object.
     *
     * @param objectId The object, alive, having the trait.
     * @param writer The writer.
     */
    void write(long objectId, NetWriter writer)
    {
        trait.codec().write(storage.get(objectId), writer);
    }

    /**
     * Reads into the trait attached to an object, or adds the trait to an object lacking it and reads into the new
     * instance, attached at the next flush.
     *
     * @param reader The reader.
     * @param objectId The object, alive.
     * @return {@code true} if the trait was added.
     */
    boolean read(NetReader reader, long objectId)
    {
        final boolean added = !storage.has(objectId);
        if (added)
        {
            trait.codec().read(reader, storage.add(objectId));
        }
        else
        {
            trait.codec().read(reader, storage.get(objectId));
        }
        return added;
    }

    /**
     * Removes the trait of an object at the next flush, if it has it.
     *
     * @param objectId The object, alive.
     * @return {@code true} if a removal was recorded.
     */
    boolean remove(long objectId)
    {
        final boolean present = storage.has(objectId);
        if (present)
        {
            storage.remove(objectId);
        }
        return present;
    }
}
