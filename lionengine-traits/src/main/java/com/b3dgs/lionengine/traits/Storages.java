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
package com.b3dgs.lionengine.traits;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.TraitType;
import com.b3dgs.lionengine.ecs.World;

/**
 * Reads the storages of the standard traits from a world, for the constructors of the standard systems (ADR-0463).
 */
final class Storages
{
    /** No excluded trait type. */
    static final TraitStorage<?>[] NONE = new TraitStorage<?>[0];

    /**
     * No instance.
     */
    private Storages()
    {
        super();
    }

    /**
     * Returns the storage of a trait type a system needs.
     *
     * @param <T> The trait class.
     * @param world The world.
     * @param type The trait type.
     * @return The storage.
     * @throws IllegalArgumentException If the world is {@code null}.
     * @throws IllegalStateException If the type is not registered in the world; the message names the trait.
     */
    static <T> TraitStorage<T> getRequired(World world, TraitType<T> type)
    {
        if (world == null)
        {
            throw new IllegalArgumentException("World is null");
        }
        return world.getStorage(type);
    }

    /**
     * Returns the storage of a trait type a system uses if the world has it.
     *
     * @param <T> The trait class.
     * @param world The world, not {@code null}.
     * @param type The trait type.
     * @return The storage, {@code null} if the type is not registered in the world.
     */
    static <T> TraitStorage<T> getOptional(World world, TraitType<T> type)
    {
        return world.isRegistered(type) ? world.getStorage(type) : null;
    }

    /**
     * Returns the optional trait of an object.
     *
     * @param <T> The trait class.
     * @param storage The storage, {@code null} if the type is not registered.
     * @param objectId The ID of an alive object.
     * @return The trait, {@code null} if the object has none.
     */
    static <T> T find(TraitStorage<T> storage, long objectId)
    {
        return storage != null && storage.has(objectId) ? storage.get(objectId) : null;
    }
}
