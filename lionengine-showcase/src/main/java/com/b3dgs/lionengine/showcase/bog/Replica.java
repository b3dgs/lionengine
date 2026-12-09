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
package com.b3dgs.lionengine.showcase.bog;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.multiplayer.ClientWorld;
import com.b3dgs.lionengine.multiplayer.ReplicatedTrait;
import com.b3dgs.lionengine.multiplayer.ServerWorld;
import com.b3dgs.lionengine.network.PlayerInfo;

/**
 * How the world of a match registers the traits network play replicates and marks the objects it replicates
 * (ADR-0288): the world alone in a local match, its server world on the host of a network match (the rules), the
 * client world of a player (the view).
 *
 * <p>
 * {@link Board} registers its units, buildings, mines, shots, bodies, sides and positions through it, and marks every
 * object it adds with the replicated type of its kind ({@link Wire}); a server world requires its replicated traits to
 * be registered through it, a client world as well, and refuses an object created by the game.
 * </p>
 */
interface Replica
{
    /**
     * Returns the replica of a local match: the traits registered in the world, nothing marked.
     *
     * @param world The world of the match.
     * @return The replica.
     */
    static Replica of(World world)
    {
        return new Replica()
        {
            @Override
            public <T> TraitStorage<T> register(ReplicatedTrait<T> trait)
            {
                return world.register(trait.type());
            }

            @Override
            public void mark(long objectId, String type)
            {
                // A local match replicates nothing.
            }
        };
    }

    /**
     * Returns the replica of the rules of a network match: the traits registered through the server world, every
     * object added replicated with the server as its owner.
     *
     * @param server The server world of the match.
     * @return The replica.
     */
    static Replica of(ServerWorld server)
    {
        return new Replica()
        {
            @Override
            public <T> TraitStorage<T> register(ReplicatedTrait<T> trait)
            {
                return server.register(trait);
            }

            @Override
            public void mark(long objectId, String type)
            {
                server.replicate(objectId, type, PlayerInfo.SERVER_ID);
            }
        };
    }

    /**
     * Returns the replica of the view of a player in a network match: the traits registered through its client world;
     * the objects come from the snapshots only.
     *
     * @param client The client world of the player.
     * @return The replica.
     */
    static Replica of(ClientWorld client)
    {
        return new Replica()
        {
            @Override
            public <T> TraitStorage<T> register(ReplicatedTrait<T> trait)
            {
                return client.register(trait);
            }

            @Override
            public void mark(long objectId, String type)
            {
                throw new IllegalStateException("A client creates no replicated object: " + type);
            }
        };
    }

    /**
     * Registers a replicated trait type in the world of the match.
     *
     * @param <T> The trait class.
     * @param trait The replicated trait, of the schema of {@link Wire}.
     * @return The storage of its trait type.
     */
    <T> TraitStorage<T> register(ReplicatedTrait<T> trait);

    /**
     * Marks an object the match added as replicated.
     *
     * @param objectId The object, pending.
     * @param type The replicated object type, one of {@link Wire}.
     */
    void mark(long objectId, String type);
}
