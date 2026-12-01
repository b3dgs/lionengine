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
 * Sets a pooled trait instance to the parameters a {@link TraitFactory} read from a definition file (REQ-RT-007,
 * ADR-0117, ADR-0132).
 *
 * <p>
 * Returned by {@link TraitFactory#read(com.b3dgs.lionengine.Configuration)} and kept by the {@link ObjectDefinition}.
 * {@link ObjectDefinition#create()} calls it once per created object, on the instance {@link TraitStorage#add(long)}
 * handed out, in its reset state ({@link TraitType#reset(Object)}). It holds the values read, immutable, so that one
 * definition creates any number of objects; it must allocate nothing (REQ-RT-006), keep no reference to the trait,
 * and not change the world: it only writes fields of the trait.
 * </p>
 *
 * <p>
 * Called on the runtime thread, by the code that creates the object.
 * </p>
 *
 * @param <T> The trait class.
 * @since 11.0.0
 */
@FunctionalInterface
public interface TraitInitializer<T>
{
    /**
     * Sets a trait to the values read from the definition.
     *
     * @param trait The trait instance, in its reset state, attached to the object at the next flush (never
     *            {@code null}).
     */
    void initialize(T trait);
}
