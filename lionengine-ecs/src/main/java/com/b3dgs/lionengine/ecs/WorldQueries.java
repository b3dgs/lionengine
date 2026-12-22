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
 * The queries of a {@link World}, in creation order: creates them, filled from the alive objects, then keeps them up to
 * date at each trait change of a flush (REQ-ECS-005, ADR-0011, ADR-0076).
 *
 * <p>
 * Package-private, owned by its world, whose storages and masks it reads; the world checks its phase before each call.
 * An update allocates nothing.
 * </p>
 */
final class WorldQueries
{
    /** Initial length of the array of queries. */
    private static final int INITIAL_QUERIES = 8;

    /** The trait storages of the world. */
    private final TraitStorages storages;
    /** The trait masks of the objects of the world. */
    private final TraitMasks masks;
    /** The queries, in creation order. */
    private Query[] queries = new Query[INITIAL_QUERIES];
    /** The number of queries. */
    private int count;

    /**
     * Creates an empty set of queries.
     *
     * @param storages The trait storages of the world, shared.
     * @param masks The trait masks of the objects of the world, shared.
     */
    WorldQueries(TraitStorages storages, TraitMasks masks)
    {
        super();

        this.storages = storages;
        this.masks = masks;
    }

    /**
     * Returns the highest type ID of a set of storages, checking them.
     *
     * @param world The world of the storages.
     * @param set The storages.
     * @return The highest type ID, {@code 0} for an empty set.
     * @throws IllegalArgumentException If the set contains {@code null} or a storage of another world.
     */
    private static int maxTypeId(World world, TraitStorage<?>[] set)
    {
        int max = 0;
        for (final TraitStorage<?> storage : set)
        {
            if (storage == null || !storage.belongsTo(world))
            {
                throw new IllegalArgumentException("Query trait storage is null or of another world");
            }
            max = Math.max(max, storage.getTypeId());
        }
        return max;
    }

    /**
     * Creates a query, filled with the matching alive objects.
     *
     * @param world The world of the queries.
     * @param include The storages of the included trait types, at least one.
     * @param exclude The storages of the excluded trait types, possibly none.
     * @param objectCapacity The object capacity of the world, positive.
     * @return The query.
     * @throws IllegalArgumentException If a set contains {@code null} or a storage of another world, or if a type is
     *             both included and excluded.
     */
    Query create(World world, TraitStorage<?>[] include, TraitStorage<?>[] exclude, int objectCapacity)
    {
        final int maxTypeId = Math.max(maxTypeId(world, include), maxTypeId(world, exclude));
        final int words = maxTypeId / TraitMasks.TYPES_PER_WORD + 1;
        final long[] includeMask = TraitStorages.toMask(include, words);
        final long[] excludeMask = TraitStorages.toMask(exclude, words);
        storages.checkDisjoint(includeMask, excludeMask);
        final Query query = new Query(includeMask, excludeMask, objectCapacity);
        fill(query, include);
        if (count == queries.length)
        {
            final Query[] grown = new Query[count * 2];
            System.arraycopy(queries, 0, grown, 0, count);
            queries = grown;
        }
        queries[count] = query;
        count++;
        return query;
    }

    /**
     * Tells whether a query was created here.
     *
     * @param query The query.
     * @return {@code true} if the query is one of these.
     */
    boolean contains(Query query)
    {
        boolean found = false;
        for (int i = 0; i < count && !found; i++)
        {
            found = queries[i] == query;
        }
        return found;
    }

    /**
     * Returns the number of queries.
     *
     * @return The queries created.
     */
    int size()
    {
        return count;
    }

    /**
     * Updates the queries that include or exclude a trait type, after a change of its mask bit.
     *
     * @param id The object ID.
     * @param index The object index.
     * @param typeId The trait type ID.
     */
    void update(long id, int index, int typeId)
    {
        for (int q = 0; q < count; q++)
        {
            final Query query = queries[q];
            if (query.involves(typeId))
            {
                query.update(masks, id, index);
            }
        }
    }

    /**
     * Grows every query to the object capacity.
     *
     * @param objectCapacity The object capacity.
     */
    void growObjects(int objectCapacity)
    {
        for (int q = 0; q < count; q++)
        {
            queries[q].growObjects(objectCapacity);
        }
    }

    /**
     * Fills a new query with the matching alive objects, in the dense order of its smallest include storage.
     *
     * @param query The query, empty.
     * @param include The include storages, at least one.
     */
    private void fill(Query query, TraitStorage<?>[] include)
    {
        TraitStorage<?> smallest = include[0];
        for (final TraitStorage<?> storage : include)
        {
            if (storage.getCount() < smallest.getCount())
            {
                smallest = storage;
            }
        }
        final int objects = smallest.getCount();
        for (int p = 0; p < objects; p++)
        {
            final long id = smallest.getId(p);
            query.update(masks, id, ObjectTable.index(id));
        }
    }
}
