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

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;

/**
 * The views of the players of a server world: the past tick each player saw when it made the input of the current tick,
 * within the longest rewind and the captures kept (REQ-MP-018, REQ-MP-019, ADR-0563).
 */
final class ServerViews
{
    /** The world. */
    private final World world;
    /** The schema. */
    private final ReplicationSchema schema;
    /** The replication traits. */
    private final TraitStorage<Replicated> replicated;
    /** The captures. */
    private final SnapshotHistory history;
    /** The inputs of the players. */
    private final ServerInputs inputs;
    /** The ticks of one second. */
    private final int stepRate;
    /** The longest rewind, in seconds. */
    private double maxRewind = ServerWorld.DEFAULT_MAX_REWIND;

    /**
     * Creates the views of a server world.
     *
     * @param world The world.
     * @param schema The schema.
     * @param replicated The replication traits of the world.
     * @param history The captures.
     * @param inputs The inputs of the players.
     * @param stepRate The ticks of one second.
     */
    ServerViews(World world,
                ReplicationSchema schema,
                TraitStorage<Replicated> replicated,
                SnapshotHistory history,
                ServerInputs inputs,
                int stepRate)
    {
        this.world = world;
        this.schema = schema;
        this.replicated = replicated;
        this.history = history;
        this.inputs = inputs;
        this.stepRate = stepRate;
    }

    /**
     * Sets the longest rewind.
     *
     * @param seconds The seconds, in {@code [0, 1]}.
     */
    void setMaxRewind(double seconds)
    {
        maxRewind = seconds;
    }

    /**
     * Returns the longest rewind.
     *
     * @return The seconds.
     */
    double getMaxRewind()
    {
        return maxRewind;
    }

    /**
     * Returns the captures.
     *
     * @return The captures.
     */
    SnapshotHistory getHistory()
    {
        return history;
    }

    /**
     * Returns the tick a player saw when it made the input of the current tick.
     *
     * @param playerId The player.
     * @return The tick, fractional, between the oldest and the newest capture kept and not older than the longest
     *         rewind, or {@link ServerWorld#NO_VIEW}.
     * @throws IllegalArgumentException If the player has no input.
     */
    double getTick(int playerId)
    {
        final double seen = inputs.viewOf(playerId);
        final int newest = history.getNewest();
        double tick = ServerWorld.NO_VIEW;
        if (seen >= 0.0 && newest != Capture.NO_TICK && maxRewind > 0.0)
        {
            final double bound = Math.max(inputs.getTick() - maxRewind * stepRate, history.getOldest());
            tick = Math.clamp(seen, Math.min(newest, bound), newest);
        }
        return tick;
    }

    /**
     * Returns the network id of an object a player sees in the past.
     *
     * @param playerId The player.
     * @param objectId The object.
     * @return The network id, or {@code 0} for an object that is not alive or not replicated, or that the player
     *         predicts: it sees its present state.
     */
    int getNetworkId(int playerId, long objectId)
    {
        int networkId = 0;
        if (world.isAlive(objectId) && replicated.has(objectId))
        {
            final Replicated mark = replicated.get(objectId);
            if (mark.getOwnerId() != playerId || !schema.isPredicted(mark.getTypeRank()))
            {
                networkId = mark.getNetworkId();
            }
        }
        return networkId;
    }
}
