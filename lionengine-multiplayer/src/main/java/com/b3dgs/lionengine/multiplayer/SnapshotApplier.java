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
import com.b3dgs.lionengine.network.NetReader;

/**
 * Applies a complete snapshot to a client world in two flushes, the structural guard open (REQ-MP-008, ADR-0030,
 * ADR-0038 section 10, ADR-0113).
 *
 * <ol>
 * <li>Structure: the snapshot is checked before the world changes; an invalid one fails with
 * {@link IllegalStateException}.</li>
 * <li>Phase 1: each replicated object absent from the snapshot is removed; each object the snapshot brings is created
 * with {@link Replicated} and {@link NetProxy}, then its factory runs; the owner of the others follows the snapshot,
 * and one whose type differs is removed and created again. The world is flushed if something was recorded.</li>
 * <li>Phase 2: for each object of the snapshot, each replicated trait it holds is read into the attached instance, or
 * added and read into the new one (so a trait added by the factory is kept); each replicated trait it no longer holds
 * is removed. The world is flushed if something was recorded.</li>
 * </ol>
 *
 * <p>
 * A codec that reads more or fewer bytes than were written for its trait, or that fails the reader, fails with
 * {@link IllegalStateException} during phase 2. Allocates nothing once the arrays of the decoder and the maps fit, and
 * the world and its storages too.
 * </p>
 */
final class SnapshotApplier
{
    /** The network id after every valid one, for the merge. */
    private static final int END = Integer.MAX_VALUE;

    /** The world. */
    private final World world;
    /** The schema. */
    private final ReplicationSchema schema;
    /** The replicated traits. */
    private final WorldTraits traits;
    /** The replication traits. */
    private final TraitStorage<Replicated> replicated;
    /** The proxy markers. */
    private final TraitStorage<NetProxy> proxies;
    /** The structural guard. */
    private final StructuralGuard guard;
    /** The decoder of the snapshots. */
    private final SnapshotDecoder decoder;
    /** The replicated objects of the world. */
    private ProxyMap current = new ProxyMap();
    /** The replicated objects being built by a merge. */
    private ProxyMap next = new ProxyMap();
    /** {@code true} if a structural change was recorded since the last flush. */
    private boolean recorded;

    /**
     * Creates an applier.
     *
     * @param world The world.
     * @param schema The schema.
     * @param traits The replicated traits.
     * @param replicated The replication traits.
     * @param proxies The proxy markers.
     * @param guard The structural guard.
     */
    SnapshotApplier(World world,
                    ReplicationSchema schema,
                    WorldTraits traits,
                    TraitStorage<Replicated> replicated,
                    TraitStorage<NetProxy> proxies,
                    StructuralGuard guard)
    {
        this.world = world;
        this.schema = schema;
        this.traits = traits;
        this.replicated = replicated;
        this.proxies = proxies;
        this.guard = guard;
        decoder = new SnapshotDecoder(schema);
    }

    /**
     * Applies a snapshot.
     *
     * @param message The snapshot.
     * @return The server tick of the snapshot.
     * @throws IllegalStateException If the snapshot is invalid, or a codec reads it back wrongly.
     */
    int apply(SnapshotMessage message)
    {
        if (!decoder.decode(message))
        {
            throw new IllegalStateException("Invalid snapshot from the server: " + message.getLength() + " bytes");
        }
        guard.setOpen(true);
        try
        {
            mergeObjects();
            flushIfRecorded();
            readTraits(decoder.rewind(message));
            flushIfRecorded();
        }
        finally
        {
            guard.setOpen(false);
        }
        return decoder.getTick();
    }

    /**
     * Finds the object of a network id.
     *
     * @param networkId The network id.
     * @return The object ID, or {@link World#NO_OBJECT} if none.
     */
    long find(int networkId)
    {
        return current.find(networkId);
    }

    /**
     * Returns the replicated objects of the world, by ascending network id.
     *
     * @return The map, replaced at each snapshot applied.
     */
    ProxyMap getObjects()
    {
        return current;
    }

    /**
     * Phase 1: removes the objects absent from the snapshot, creates the new ones, and builds the map of the snapshot.
     */
    private void mergeObjects()
    {
        next.clear();
        int known = 0;
        int received = 0;
        while (known < current.size() || received < decoder.getCount())
        {
            final int knownId = networkIdOf(current, known);
            final int receivedId = receivedIdOf(received);
            if (knownId < receivedId)
            {
                world.remove(current.getObject(known));
                recorded = true;
                known++;
            }
            else if (receivedId < knownId)
            {
                next.append(receivedId, create(received));
                received++;
            }
            else
            {
                next.append(receivedId, keep(current.getObject(known), received));
                known++;
                received++;
            }
        }
        final ProxyMap built = next;
        next = current;
        current = built;
    }

    /**
     * Keeps a known object the snapshot holds again: its owner follows the snapshot; if its type differs (a snapshot
     * of another server world with the same network id), it is removed and created again.
     *
     * @param objectId The known object.
     * @param index The index in the snapshot.
     * @return The object of the network id.
     */
    private long keep(long objectId, int index)
    {
        final Replicated mark = replicated.get(objectId);
        final long kept;
        if (mark.getTypeRank() == decoder.getTypeRank(index))
        {
            mark.setOwner(decoder.getOwner(index));
            kept = objectId;
        }
        else
        {
            world.remove(objectId);
            kept = create(index);
        }
        return kept;
    }

    /**
     * Creates the object of the snapshot at an index, then runs its factory.
     *
     * @param index The index in the snapshot.
     * @return The object, pending.
     */
    private long create(int index)
    {
        final int typeRank = decoder.getTypeRank(index);
        final int owner = decoder.getOwner(index);
        final long objectId = world.create();
        replicated.add(objectId).set(decoder.getNetworkId(index), typeRank, schema.getTypeId(typeRank), owner);
        proxies.add(objectId);
        schema.getFactory(typeRank).create(objectId, owner);
        recorded = true;
        return objectId;
    }

    /**
     * Phase 2: reads the replicated traits of each object, adding those it lacks and removing those it no longer has.
     *
     * @param reader The reader, positioned on the first object.
     * @throws IllegalStateException If a codec reads a trait back wrongly.
     */
    private void readTraits(NetReader reader)
    {
        for (int i = 0; i < decoder.getCount(); i++)
        {
            decoder.readObjectHeader();
            final long objectId = current.getObject(i);
            final long mask = decoder.getMask(i);
            for (int rank = 0; rank < traits.size(); rank++)
            {
                if ((mask & 1L << rank) != 0L)
                {
                    readTrait(reader, rank, objectId);
                }
                else if (traits.remove(rank, objectId))
                {
                    recorded = true;
                }
            }
        }
    }

    /**
     * Reads one trait of an object, added if the object lacks it.
     *
     * @param reader The reader, on the length of the trait.
     * @param rank The trait rank.
     * @param objectId The object, alive.
     * @throws IllegalStateException If the codec reads the trait back wrongly.
     */
    private void readTrait(NetReader reader, int rank, long objectId)
    {
        final int length = reader.readVarInt();
        final int start = reader.getPosition();
        if (traits.read(rank, reader, objectId))
        {
            recorded = true;
        }
        if (reader.hasFailed() || reader.getPosition() - start != length)
        {
            throw new IllegalStateException("Codec of " + traits.getId(rank) + " read " + (reader.getPosition() - start)
                                            + " bytes of " + length + " or refused the value");
        }
    }

    /**
     * Flushes the world if a structural change was recorded.
     */
    private void flushIfRecorded()
    {
        if (recorded)
        {
            recorded = false;
            world.flush();
        }
    }

    /**
     * Returns the network id of a known object, or {@link #END} past the last.
     *
     * @param map The map.
     * @param index The index.
     * @return The network id.
     */
    private static int networkIdOf(ProxyMap map, int index)
    {
        final int id;
        if (index < map.size())
        {
            id = map.getNetworkId(index);
        }
        else
        {
            id = END;
        }
        return id;
    }

    /**
     * Returns the network id of a received object, or {@link #END} past the last.
     *
     * @param index The index.
     * @return The network id.
     */
    private int receivedIdOf(int index)
    {
        final int id;
        if (index < decoder.getCount())
        {
            id = decoder.getNetworkId(index);
        }
        else
        {
            id = END;
        }
        return id;
    }
}
