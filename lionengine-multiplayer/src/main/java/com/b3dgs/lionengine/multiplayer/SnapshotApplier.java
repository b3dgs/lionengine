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
 * <li>Structure: the snapshot is checked before the world changes; an invalid one is refused
 * ({@link #check(SnapshotMessage, int)}).</li>
 * <li>Phase 1: each replicated object absent from the snapshot is removed; each object the snapshot brings is created
 * with {@link Replicated}, and {@link NetProxy} unless it is predicted, then its factory runs; the owner of the others
 * follows the snapshot, and one whose type differs is removed and created again. An object is predicted when its type
 * is predicted and its owner is the local player: {@link NetProxy} is removed from an object that becomes predicted and
 * added to one that no longer is. The world is flushed if something was recorded.</li>
 * <li>Phase 2: for each object of the snapshot, each replicated trait it holds is read into the attached instance, or
 * added and read into the new one (so a trait added by the factory is kept); each replicated trait it no longer holds
 * is removed. The predicted objects are left as they are when their prediction was right (ADR-0128). The world is
 * flushed if something was recorded.</li>
 * </ol>
 *
 * <p>
 * Before the phases, {@link #check(SnapshotMessage, int)} reads every trait with its codec into an instance outside the
 * world: a codec that reads more or fewer bytes than the trait has, or that fails the reader, refuses the snapshot
 * ({@link #getRefusedTrait()}, ADR-0520). A codec that then reads the same bytes otherwise during phase 2 fails with
 * {@link IllegalStateException}. Allocates nothing once the arrays of the decoder and the maps fit, and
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
    /** The player id of the local player, {@code 0} for none. */
    private int localPlayer;
    /** The replicated objects of the world. */
    private ProxyMap current = new ProxyMap();
    /** The replicated objects being built by a merge. */
    private ProxyMap next = new ProxyMap();
    /** The predicted objects of the world, by ascending network id. */
    private final ProxyMap predicted = new ProxyMap();
    /** {@code true} if a structural change was recorded since the last flush. */
    private boolean recorded;
    /** The id of the trait refused by the last check, {@code null} if none. */
    private String refused;

    /**
     * Creates an applier, with the replicated traits of the world.
     *
     * @param world The world.
     * @param schema The schema.
     * @param replicated The replication traits.
     * @param proxies The proxy markers.
     */
    SnapshotApplier(World world,
                    ReplicationSchema schema,
                    TraitStorage<Replicated> replicated,
                    TraitStorage<NetProxy> proxies)
    {
        this.world = world;
        this.schema = schema;
        this.replicated = replicated;
        this.proxies = proxies;
        traits = new WorldTraits(world, schema);
        guard = new StructuralGuard(replicated, proxies, traits);
        decoder = new SnapshotDecoder(schema);
    }

    /**
     * Returns the replicated traits of the schema in the world.
     *
     * @return The traits, registered by the client world.
     */
    WorldTraits getTraits()
    {
        return traits;
    }

    /**
     * Returns the structural guard, to listen to the structural changes of the world.
     *
     * @return The guard, open only while a snapshot is applied.
     */
    StructuralGuard getGuard()
    {
        return guard;
    }

    /**
     * Checks a snapshot before the world changes, its structure then its values, and keeps its headers for
     * {@link #apply(SnapshotMessage, boolean)}.
     *
     * @param message The snapshot.
     * @param local The player id of the local player, {@code 0} for none.
     * @return {@code true} if valid, its tick read by {@link #getDecoder()}; {@code false} if the snapshot is invalid.
     */
    boolean check(SnapshotMessage message, int local)
    {
        localPlayer = local;
        refused = null;
        return decoder.decode(message) && checkTraits(decoder.rewind(message));
    }

    /**
     * Returns the trait whose codec refused the snapshot checked last.
     *
     * @return The registry id of the trait, or {@code null} if no codec refused it.
     */
    String getRefusedTrait()
    {
        return refused;
    }

    /**
     * Returns the decoder of the snapshot checked last, to read its headers and trait bounds.
     *
     * @return The decoder.
     */
    SnapshotDecoder getDecoder()
    {
        return decoder;
    }

    /**
     * Tells whether an object of the snapshot checked last is predicted: of a predicted type, owned by the local
     * player.
     *
     * @param index The index in the snapshot.
     * @return {@code true} if predicted.
     */
    boolean isPredicted(int index)
    {
        return isPredicted(decoder.getTypeRank(index), decoder.getOwner(index));
    }

    /**
     * Applies the snapshot checked last.
     *
     * @param message The snapshot checked last by {@link #check(SnapshotMessage, int)}.
     * @param keepPredicted {@code true} to leave the replicated traits of the predicted objects as they are,
     *            {@code false} to write them as for the proxies.
     * @throws IllegalStateException If a codec reads the snapshot back wrongly.
     */
    void apply(SnapshotMessage message, boolean keepPredicted)
    {
        guard.setOpen(true);
        try
        {
            mergeObjects();
            flushIfRecorded();
            readTraits(decoder.rewind(message), keepPredicted);
            flushIfRecorded();
        }
        finally
        {
            guard.setOpen(false);
        }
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
     * Returns the predicted objects of the world.
     *
     * @return The map, by ascending network id, replaced at each snapshot applied.
     */
    ProxyMap getPredicted()
    {
        return predicted;
    }

    /**
     * Reads the traits of every object with their codecs, outside the world.
     *
     * @param reader The reader, positioned on the first object.
     * @return {@code true} if every codec read its bytes, no more and no fewer, and accepted the value.
     */
    private boolean checkTraits(NetReader reader)
    {
        for (int i = 0; i < decoder.getCount() && refused == null; i++)
        {
            decoder.readObjectHeader();
            final long mask = decoder.getMask(i);
            for (int rank = 0; rank < traits.size() && refused == null; rank++)
            {
                if ((mask & 1L << rank) != 0L)
                {
                    checkTrait(reader, rank);
                }
            }
        }
        return refused == null;
    }

    /**
     * Reads one trait with its codec, outside the world, and keeps its id if it is refused.
     *
     * @param reader The reader, on the length of the trait.
     * @param rank The trait rank.
     */
    private void checkTrait(NetReader reader, int rank)
    {
        final int length = reader.readVarInt();
        final int start = reader.getPosition();
        traits.readFrom(rank, reader);
        if (reader.hasFailed() || reader.getPosition() - start != length)
        {
            refused = traits.getId(rank);
        }
    }

    /**
     * Phase 1: removes the objects absent from the snapshot, creates the new ones, and builds the map of the snapshot
     * and the map of its predicted objects.
     */
    private void mergeObjects()
    {
        next.clear();
        predicted.clear();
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
                append(receivedId, create(received), received);
                received++;
            }
            else
            {
                append(receivedId, keep(current.getObject(known), received), received);
                known++;
                received++;
            }
        }
        final ProxyMap built = next;
        next = current;
        current = built;
    }

    /**
     * Appends an object of the snapshot to the map being built, and to the predicted objects if predicted.
     *
     * @param networkId The network id.
     * @param objectId The object.
     * @param index The index in the snapshot.
     */
    private void append(int networkId, long objectId, int index)
    {
        next.append(networkId, objectId);
        if (isPredicted(index))
        {
            predicted.append(networkId, objectId);
        }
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
            markProxy(objectId, !isPredicted(index));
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
        if (!isPredicted(typeRank, owner))
        {
            proxies.add(objectId);
        }
        schema.getFactory(typeRank).create(objectId, owner);
        recorded = true;
        return objectId;
    }

    /**
     * Adds or removes the proxy marker of a known object.
     *
     * @param objectId The object, alive.
     * @param proxy {@code true} if the object is a proxy, {@code false} if predicted.
     */
    private void markProxy(long objectId, boolean proxy)
    {
        final boolean marked = proxies.has(objectId);
        if (proxy && !marked)
        {
            proxies.add(objectId);
            recorded = true;
        }
        else if (!proxy && marked)
        {
            proxies.remove(objectId);
            recorded = true;
        }
    }

    /**
     * Tells whether an object of a type and an owner is predicted.
     *
     * @param typeRank The object type rank.
     * @param owner The owner player id.
     * @return {@code true} if the type is predicted and the owner is the local player.
     */
    private boolean isPredicted(int typeRank, int owner)
    {
        return localPlayer != 0 && owner == localPlayer && schema.isPredicted(typeRank);
    }

    /**
     * Phase 2: reads the replicated traits of each object, adding those it lacks and removing those it no longer has.
     *
     * @param reader The reader, positioned on the first object.
     * @param keepPredicted {@code true} to skip the predicted objects.
     * @throws IllegalStateException If a codec reads a trait back wrongly.
     */
    private void readTraits(NetReader reader, boolean keepPredicted)
    {
        for (int i = 0; i < decoder.getCount(); i++)
        {
            decoder.readObjectHeader();
            if (keepPredicted && isPredicted(i))
            {
                reader.skip(decoder.getTraitEnd(i) - reader.getPosition());
            }
            else
            {
                readObject(reader, i);
            }
        }
    }

    /**
     * Reads the replicated traits of one object, adding those it lacks and removing those it no longer has.
     *
     * @param reader The reader, on the first trait of the object.
     * @param index The index of the object in the snapshot.
     * @throws IllegalStateException If a codec reads a trait back wrongly.
     */
    private void readObject(NetReader reader, int index)
    {
        final long objectId = current.getObject(index);
        final long mask = decoder.getMask(index);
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
