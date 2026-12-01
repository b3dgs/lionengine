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
 * Decides, per player and per replicated object, whether the object is sent to that player (REQ-MP-012, ADR-0038
 * section 11, ADR-0114).
 *
 * <p>
 * Set on the server with {@link ServerWorld#setRelevanceFilter(RelevanceFilter)}; without filter every object is
 * relevant. At each snapshot, after the world update, {@link ServerWorld#update(double)} calls it for each connected
 * player and each replicated object by ascending network id, the objects the player owns included, so that a filter
 * may read the traits of the object (its position, its team) in the world and the network id through
 * {@link ServerWorld#getReplicated()}. An object that stops being relevant is removed from that client by its next
 * snapshot; once relevant again, it is created again there with every trait, its client factory running again.
 * </p>
 *
 * <p>
 * A filter reads the world only: it does not create, remove, flush or update. Runtime thread only; it must not
 * allocate if the steady state of the game must not.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface RelevanceFilter
{
    /**
     * Tells whether an object is relevant to a player.
     *
     * @param playerId The id of a connected player.
     * @param objectId The ID of a replicated object in the world of the server, alive.
     * @return {@code true} to send the object to the player in this snapshot.
     */
    boolean isRelevant(int playerId, long objectId);
}
