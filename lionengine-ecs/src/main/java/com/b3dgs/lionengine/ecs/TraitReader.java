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
 * Reads the traits of one type of the objects of a {@link Query}, by position in the query: the access of a system
 * that iterates, validated once at the creation of the reader (REQ-ECS-005, REQ-ECS-009, ADR-0157).
 *
 * <p>
 * {@link TraitStorage#get(long)} checks at each call that the ID names an alive object and that the object has the
 * trait. A query lists only alive objects that have all its included trait types, so both checks are known to pass for
 * the objects of a query and an included type: {@link TraitStorage#createReader(Query)} checks once that the query
 * includes the type of the storage, and {@link #get(int)} then only checks the position.
 * </p>
 *
 * <pre>
 * final int count = query.getCount();
 * for (int i = 0; i &lt; count; i++)
 * {
 *     positions.get(i).move(velocities.get(i));
 * }
 * </pre>
 *
 * <p>
 * The reader follows its query and its storage: it stays valid for the life of the world, across the flushes, and is
 * created once, like the query. {@link Query#getId(int)} gives the ID of the same position when a structural change
 * needs it. As for the query, do not call {@link World#flush()} inside the loop. A listener called during a flush may
 * read: the query and the storage are updated together for each change. Reading allocates nothing.
 * </p>
 *
 * <p>
 * Not thread-safe: used on the runtime thread only, with its world (ADR-0018).
 * </p>
 *
 * @param <T> The trait class.
 * @since 11.0.0
 */
public final class TraitReader<T>
{
    /** The storage of the trait type. */
    private final TraitStorage<T> storage;
    /** The query, which includes the trait type. */
    private final Query query;

    /**
     * Creates a reader.
     *
     * @param storage The storage of the trait type.
     * @param query The query, checked to include the trait type.
     */
    TraitReader(TraitStorage<T> storage, Query query)
    {
        super();

        this.storage = storage;
        this.query = query;
    }

    /**
     * Returns the trait of the object at a position of the query, as of the last flush.
     *
     * <p>
     * The same instance as {@link TraitStorage#get(long)} for {@link Query#getId(int)} of the position. Its data may
     * be read and changed at once; the reference must not be kept after the trait is removed.
     * </p>
     *
     * @param position The position in the query, in [0, {@link Query#getCount()}).
     * @return The trait.
     * @throws IllegalArgumentException If the position is outside its range.
     */
    public T get(int position)
    {
        return storage.getListed(query.getId(position));
    }

    /**
     * Returns the query whose positions the reader takes.
     *
     * @return The query.
     */
    public Query getQuery()
    {
        return query;
    }
}
