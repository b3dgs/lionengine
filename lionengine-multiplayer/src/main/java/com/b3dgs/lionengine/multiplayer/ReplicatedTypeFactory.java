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

/**
 * Adds to a new replicated object the traits one side needs, for example sprites on a client or AI state on the server
 * (REQ-MP-005, ADR-0038, ADR-0113).
 *
 * <p>
 * Registered per object type in the {@link ReplicationSchema} of each side, so that the same type id has one factory on
 * the server and another on the clients. Called with a <em>pending</em> object (ADR-0030): its traits are added
 * through the {@code TraitStorage} of the world the factory serves, whose {@code add} returns the instance to fill.
 * </p>
 * <ul>
 * <li>On a client, {@link ClientWorld#update(double)} calls it for each object a snapshot brings, after adding
 * {@link Replicated} and {@link NetProxy}; the replicated traits the factory did not add are added by
 * {@code multiplayer}, and every replicated trait then receives the value of the snapshot.</li>
 * <li>On the server, {@link ServerWorld#create(String, int)} calls it after adding {@link Replicated}; an object built
 * by the game and marked with {@link ServerWorld#replicate(long, String, int)} does not go through it.</li>
 * </ul>
 *
 * <p>
 * A factory adds traits only: it does not create, remove, flush or update, and it does not add or remove
 * {@link Replicated} or {@link NetProxy}. A factory holds the storages of the world it serves; a game that replaces its
 * world (a new level) may build the schema again with factories of the new world: the same registrations give the same
 * hash and the same snapshot message type, so that the sessions created with the first schema serve the new one.
 * Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface ReplicatedTypeFactory
{
    /**
     * Adds the traits of this side to a new object of the type.
     *
     * @param objectId The ID of the new object, pending.
     * @param ownerId The owner player id, {@code 0} for the server.
     */
    void create(long objectId, int ownerId);
}
