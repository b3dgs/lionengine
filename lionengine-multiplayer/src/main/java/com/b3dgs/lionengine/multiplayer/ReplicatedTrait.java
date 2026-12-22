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

import com.b3dgs.lionengine.RegistryIds;
import com.b3dgs.lionengine.ecs.TraitType;

/**
 * Replicated trait type: a registry id, the ECS trait type and its codec (REQ-MP-005, ADR-0038, ADR-0113).
 *
 * <p>
 * A game declares its replicated traits once, usually as constants, and registers them in the same order on the server
 * and on the clients with {@link ReplicationSchemaBuilder#addTrait(ReplicatedTrait)}; the id and the order are part of
 * the schema hash. In each world, {@link ServerWorld#register(ReplicatedTrait)} and
 * {@link ClientWorld#register(ReplicatedTrait)} register the trait type and return its storage, typed by this value.
 * Immutable; the schema finds a registered trait by equality (the same id, trait type and codec).
 * </p>
 *
 * @param <T> The trait class.
 * @param id The registry id {@code namespace:name}, each part matching {@code [a-z][a-z0-9_-]*}, unique in a schema.
 * @param type The ECS trait type (never {@code null}), registered by one replicated trait of a schema at most.
 * @param codec The codec (never {@code null}).
 * @since 11.0.0
 */
public record ReplicatedTrait<T>(String id, TraitType<T> type, TraitCodec<T> codec)
{
    /**
     * Checks the values.
     *
     * @param id The registry id {@code namespace:name}.
     * @param type The ECS trait type (never {@code null}).
     * @param codec The codec (never {@code null}).
     * @throws IllegalArgumentException If a value is invalid ({@code null} included).
     */
    public ReplicatedTrait
    {
        if (!RegistryIds.isValid(id))
        {
            throw new IllegalArgumentException("Replicated trait id not a registry id namespace:name: " + id);
        }
        if (type == null || codec == null)
        {
            throw new IllegalArgumentException("Missing trait type or codec");
        }
    }

    @Override
    public String toString()
    {
        return id;
    }
}
