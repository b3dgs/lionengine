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
package com.b3dgs.lionengine.ecs;

/**
 * The trait storages of a world, by type ID (REQ-ECS-003, REQ-ECS-012, ADR-0075, ADR-0463): registers the trait types,
 * finds the storage of a type and builds the masks of the queries.
 *
 * <p>
 * Not thread-safe: owned by the runtime thread with its world.
 * </p>
 */
final class TraitStorages
{
    /** No storage. */
    static final TraitStorage<?>[] NONE = new TraitStorage<?>[0];

    /** Initial length of the array of trait storages. */
    private static final int INITIAL_TRAIT_TYPES = 16;

    /** The trait storages, by type ID. */
    private TraitStorage<?>[] storages = new TraitStorage<?>[INITIAL_TRAIT_TYPES];
    /** The number of registered trait types. */
    private int count;

    /**
     * Creates an empty set of storages.
     */
    TraitStorages()
    {
        super();
    }

    /**
     * Returns the readable name of a trait type without storage: the simple name of the class of the instances it
     * creates.
     *
     * @param type The trait type.
     * @return The name.
     */
    private static String getName(TraitType<?> type)
    {
        final Object trait = type.create();
        return trait == null ? type.getClass().getName() : trait.getClass().getSimpleName();
    }

    /**
     * Builds the mask words of a set of storages.
     *
     * @param set The storages, checked.
     * @param words The number of words.
     * @return The mask words.
     */
    static long[] toMask(TraitStorage<?>[] set, int words)
    {
        final long[] mask = new long[words];
        for (final TraitStorage<?> storage : set)
        {
            final int typeId = storage.getTypeId();
            mask[typeId / TraitMasks.TYPES_PER_WORD] |= 1L << typeId;
        }
        return mask;
    }

    /**
     * Creates and adds the storage of a trait type, whose type ID is the number of types added before it.
     *
     * @param <T> The trait class.
     * @param world The world of the storages.
     * @param type The trait type, checked by {@link #checkRegistrable(TraitType)}.
     * @param traitCapacity The trait capacity, positive.
     * @param objectCapacity The object capacity of the world, positive.
     * @return The storage.
     * @throws IllegalStateException If the type creates a {@code null} instance.
     */
    <T> TraitStorage<T> add(World world, TraitType<T> type, int traitCapacity, int objectCapacity)
    {
        final TraitStorage<T> storage = new TraitStorage<>(world, type, count, traitCapacity, objectCapacity);
        if (count == storages.length)
        {
            final TraitStorage<?>[] grown = new TraitStorage<?>[count * 2];
            System.arraycopy(storages, 0, grown, 0, count);
            storages = grown;
        }
        storages[count] = storage;
        count++;
        return storage;
    }

    /**
     * Checks that a trait type can be added.
     *
     * @param type The trait type.
     * @throws IllegalArgumentException If the type is {@code null} or already registered.
     */
    void checkRegistrable(TraitType<?> type)
    {
        final TraitStorage<?> storage = find(type);
        if (storage != null)
        {
            throw new IllegalArgumentException("Trait type already registered: " + storage.getLabel());
        }
    }

    /**
     * Returns the storage of a trait type.
     *
     * @param <T> The trait class.
     * @param type The trait type.
     * @return The storage, {@code null} if the type is not registered.
     * @throws IllegalArgumentException If the type is {@code null}.
     */
    @SuppressWarnings("unchecked")
    <T> TraitStorage<T> find(TraitType<T> type)
    {
        if (type == null)
        {
            throw new IllegalArgumentException("Trait type is null");
        }
        TraitStorage<T> found = null;
        for (int i = 0; i < count && found == null; i++)
        {
            if (storages[i].getType() == type)
            {
                found = (TraitStorage<T>) storages[i];
            }
        }
        return found;
    }

    /**
     * Returns the storage of a registered trait type.
     *
     * @param <T> The trait class.
     * @param type The trait type.
     * @return The storage.
     * @throws IllegalArgumentException If the type is {@code null}.
     * @throws IllegalStateException If the type is not registered.
     */
    <T> TraitStorage<T> getRegistered(TraitType<T> type)
    {
        final TraitStorage<T> storage = find(type);
        if (storage == null)
        {
            throw new IllegalStateException("Trait type not registered in the world: " + getName(type));
        }
        return storage;
    }

    /**
     * Tells whether an object has a trait.
     *
     * @param typeId The type ID of the trait, in [0, {@link #size()}).
     * @param index The object index.
     * @return {@code true} if the object has a trait of this type.
     */
    boolean contains(int typeId, int index)
    {
        return storages[typeId].contains(index);
    }

    /**
     * Attaches a staged trait to an object without a trait of its type.
     *
     * @param typeId The type ID of the trait, in [0, {@link #size()}).
     * @param id The object ID.
     * @param index The object index.
     * @param slot The staged slot.
     */
    void attach(int typeId, long id, int index, int slot)
    {
        storages[typeId].attach(id, index, slot);
    }

    /**
     * Replaces the trait of an object by a staged one.
     *
     * @param typeId The type ID of the trait, in [0, {@link #size()}).
     * @param index The object index.
     * @param slot The staged slot.
     */
    void replace(int typeId, int index, int slot)
    {
        storages[typeId].replace(index, slot);
    }

    /**
     * Detaches the trait of an object, reset and pooled.
     *
     * @param typeId The type ID of the trait, in [0, {@link #size()}).
     * @param index The object index.
     */
    void detach(int typeId, int index)
    {
        storages[typeId].detach(index);
    }

    /**
     * Pools a staged trait whose object is no longer alive.
     *
     * @param typeId The type ID of the trait, in [0, {@link #size()}).
     * @param slot The staged slot.
     */
    void discard(int typeId, int slot)
    {
        storages[typeId].discard(slot);
    }

    /**
     * Returns the number of storages.
     *
     * @return The registered trait types.
     */
    int size()
    {
        return count;
    }

    /**
     * Checks that no type is both included and excluded.
     *
     * @param include The include mask words.
     * @param exclude The exclude mask words, as many.
     * @throws IllegalArgumentException If a type is in both.
     */
    void checkDisjoint(long[] include, long[] exclude)
    {
        for (int w = 0; w < include.length; w++)
        {
            final long both = include[w] & exclude[w];
            if (both != 0L)
            {
                final int typeId = w * TraitMasks.TYPES_PER_WORD + Long.numberOfTrailingZeros(both);
                throw new IllegalArgumentException("Query trait both included and excluded: "
                                                   + storages[typeId].getLabel());
            }
        }
    }

    /**
     * Grows the index of every storage to the object capacity.
     *
     * @param objectCapacity The object capacity.
     */
    void growObjects(int objectCapacity)
    {
        for (int t = 0; t < count; t++)
        {
            storages[t].growObjects(objectCapacity);
        }
    }

    /**
     * Grows every storage for its staged traits, before the flush applies its commands.
     */
    void prepareFlush()
    {
        for (int t = 0; t < count; t++)
        {
            storages[t].prepareFlush();
        }
    }

    /**
     * Forgets the staged traits of every storage, at the end of the flush.
     */
    void endFlush()
    {
        for (int t = 0; t < count; t++)
        {
            storages[t].endFlush();
        }
    }
}
