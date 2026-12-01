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
 * One trait of an {@link ObjectDefinition}, without its trait class: what the definition needs to create objects and
 * to refuse a trait type named twice (ADR-0134).
 */
interface DefinedTrait
{
    /**
     * Adds the trait to an object, at the next flush, and initializes the pooled instance.
     *
     * @param objectId The ID of a pending object of the world.
     */
    void addTo(long objectId);

    /**
     * Tells whether another trait has the same trait type.
     *
     * @param other The other trait.
     * @return {@code true} if both fill the same storage.
     */
    boolean hasSameType(DefinedTrait other);

    /**
     * Returns the registry id.
     *
     * @return The registry id named in the file.
     */
    String getId();
}
