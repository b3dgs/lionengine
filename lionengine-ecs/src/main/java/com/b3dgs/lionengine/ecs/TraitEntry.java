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
 * One trait of an {@link ObjectDefinition}: the storage of its type and the initializer its factory read (ADR-0134).
 *
 * @param <T> The trait class.
 */
final class TraitEntry<T> implements DefinedTrait
{
    /** The registry id named in the file. */
    private final String id;
    /** The storage of the trait type. */
    private final TraitStorage<T> storage;
    /** The initializer read by the factory. */
    private final TraitInitializer<T> initializer;

    /**
     * Creates an entry.
     *
     * @param id The registry id named in the file.
     * @param storage The storage of the trait type.
     * @param initializer The initializer read by the factory.
     */
    TraitEntry(String id, TraitStorage<T> storage, TraitInitializer<T> initializer)
    {
        this.id = id;
        this.storage = storage;
        this.initializer = initializer;
    }

    @Override
    public void addTo(long objectId)
    {
        initializer.initialize(storage.add(objectId));
    }

    @Override
    public String getId()
    {
        return id;
    }

    @Override
    public boolean hasSameType(DefinedTrait other)
    {
        return other instanceof final TraitEntry<?> entry && entry.storage == storage;
    }
}
