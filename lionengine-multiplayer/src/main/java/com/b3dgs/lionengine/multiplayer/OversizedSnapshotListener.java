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
 * Told when the snapshot of a player is not sent because it exceeds the snapshot limit (REQ-MP-006, ADR-0115).
 *
 * <p>
 * Set on the server with {@link ServerWorld#setOversizedListener(OversizedSnapshotListener)}. Called by
 * {@link ServerWorld#update(double)} once for each player and snapshot not sent, once the snapshots of every player
 * were sent and {@link ServerWorld#getOversizedSnapshots()} counted them; a player that a previous call removed is left
 * out. The client keeps its last state and its baseline: the next snapshot that fits brings it back to the server
 * values. The game raises the limit with {@link ServerWorld#setMaxSnapshotFragments(int)} or filters relevance with a
 * {@link RelevanceFilter}.
 * </p>
 *
 * <p>
 * Runtime thread only; the listener may kick the player, or another one
 * ({@link com.b3dgs.lionengine.network.NetworkServer#kick(int, String)}, ADR-0466); it must not close the server world
 * or the session.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface OversizedSnapshotListener
{
    /**
     * Notifies a snapshot not sent.
     *
     * @param playerId The id of the player.
     * @param tick The server tick of the snapshot.
     * @param size The size of the snapshot, in bytes.
     * @param maxSize The largest snapshot the player receives within the limit, in bytes: the size of the fragments of
     *            the limit at the datagram size of its connection, at most 65,536.
     */
    void onOversizedSnapshot(int playerId, int tick, int size, int maxSize);
}
