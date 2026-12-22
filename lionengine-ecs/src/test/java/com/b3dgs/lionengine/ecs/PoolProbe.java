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
 * Counts the instances the pools of a world created, for the benchmark scene (ADR-0079, ADR-0081, ADR-0463): a steady
 * step creates none.
 *
 * <p>
 * Public in the {@code ecs} test JAR (the fixture placement of ADR-0045, ADR-0079 decision 2) for the benchmark of the
 * standard traits, whose systems find their storages by the {@code TYPE} constants: a type wrapped to count its calls
 * would not be found. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class PoolProbe
{
    /**
     * No instance.
     */
    private PoolProbe()
    {
        super();
    }

    /**
     * Returns the instances a storage created since its registration, between two flushes and without change recorded.
     *
     * @param storage The storage.
     * @return The number of instances, attached or free.
     */
    public static long getCreated(TraitStorage<?> storage)
    {
        return (long) storage.getCount() + storage.getPoolSize();
    }
}
