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

import com.b3dgs.lionengine.ecs.TraitType;

/**
 * Replication trait: marks an object of the replicated world with its network id, its object type and its owner
 * (REQ-MP-004, ADR-0038, ADR-0113).
 *
 * <p>
 * Data only, set by {@code multiplayer} and read by the game:
 * </p>
 * <ul>
 * <li>the network id ({@link #getNetworkId()}): an {@code int} from {@code 1}, given by the server world in order and
 * never reused by it, the same on the server and on every client, unlike the ECS ID of the object;</li>
 * <li>the object type ({@link #getTypeId()}): the registry id of its type in the {@link ReplicationSchema};</li>
 * <li>the owner ({@link #getOwnerId()}): the id of the player who owns the object, {@code 0} for the server.</li>
 * </ul>
 *
 * <p>
 * On the server, {@link ServerWorld#create(String, int)} and {@link ServerWorld#replicate(long, String, int)} add it;
 * removing it, or removing the object, stops the replication and removes the object from the clients. On a client,
 * {@link ClientWorld} adds it to each object a snapshot brings, with {@link NetProxy}; game code may not add or remove
 * it there. Registered by {@link ServerWorld} and {@link ClientWorld} in their world, read through
 * {@link ServerWorld#getReplicated()} and {@link ClientWorld#getReplicated()}. A reset instance has the network id
 * {@code 0}, no type and the owner {@code 0}. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class Replicated
{
    /** The trait type, registered by the server and client worlds: creates and resets instances. */
    static final TraitType<Replicated> TYPE = new TraitType<>()
    {
        @Override
        public Replicated create()
        {
            return new Replicated();
        }

        @Override
        public void reset(Replicated trait)
        {
            trait.set(0, 0, null, 0);
        }
    };

    /** The network id, {@code 0} when reset. */
    private int networkId;
    /** The rank of the object type in the schema. */
    private int typeRank;
    /** The id of the object type, {@code null} when reset. */
    private String typeId;
    /** The owner player id. */
    private int ownerId;

    /**
     * Creates an instance in its reset state.
     */
    Replicated()
    {
        super();
    }

    /**
     * Returns the network id.
     *
     * @return The network id, positive on an attached trait, the same on every side.
     */
    public int getNetworkId()
    {
        return networkId;
    }

    /**
     * Returns the object type.
     *
     * @return The registry id of the object type, not {@code null} on an attached trait.
     */
    public String getTypeId()
    {
        return typeId;
    }

    /**
     * Returns the owner.
     *
     * @return The owner player id, {@code 0} for the server.
     */
    public int getOwnerId()
    {
        return ownerId;
    }

    /**
     * Returns the rank of the object type in the schema.
     *
     * @return The rank.
     */
    int getTypeRank()
    {
        return typeRank;
    }

    /**
     * Sets every value.
     *
     * @param networkId The network id.
     * @param typeRank The rank of the object type.
     * @param typeId The id of the object type.
     * @param ownerId The owner player id.
     */
    void set(int networkId, int typeRank, String typeId, int ownerId)
    {
        this.networkId = networkId;
        this.typeRank = typeRank;
        this.typeId = typeId;
        this.ownerId = ownerId;
    }

    /**
     * Sets the owner, as the last snapshot gives it.
     *
     * @param ownerId The owner player id.
     */
    void setOwner(int ownerId)
    {
        this.ownerId = ownerId;
    }
}
