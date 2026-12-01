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

import java.util.Arrays;

/**
 * Writes the snapshot of one player from the captures: complete without baseline, otherwise the delta against its
 * baseline, each limited to the objects relevant to the player (REQ-MP-006, REQ-MP-012, ADR-0114).
 *
 * <p>
 * The layouts are those of {@link SnapshotMessage}. An object relevant in the baseline and no longer relevant or
 * present is removed; an object relevant now and not in the relevant baseline is new, with every trait; an object of
 * both is sent with the traits whose bytes differ, or left out when its type, owner, mask and bytes are equal. The
 * message grows at a larger snapshot (a warm-up cost), so that the size of a snapshot over the limit is known.
 * </p>
 */
final class SnapshotWriter
{
    /** Initial number of objects of the scratch arrays. */
    private static final int INITIAL_OBJECTS = 64;

    /** The snapshot written. */
    private final SnapshotMessage message = new SnapshotMessage();
    /** The network ids removed. */
    private int[] removed = new int[INITIAL_OBJECTS];
    /** The indices in the current capture of the objects sent. */
    private int[] changed = new int[INITIAL_OBJECTS];
    /** The sent masks of the objects sent. */
    private long[] sentMasks = new long[INITIAL_OBJECTS];
    /** The number of network ids removed. */
    private int removedCount;
    /** The number of objects sent. */
    private int changedCount;

    /**
     * Creates a writer.
     */
    SnapshotWriter()
    {
        super();
    }

    /**
     * Writes the complete snapshot of the relevant objects of a capture.
     *
     * @param current The capture.
     * @param relevant The relevance bits of its objects.
     * @return The number of bytes written.
     */
    int writeComplete(Capture current, long[] relevant)
    {
        int count = 0;
        for (int i = 0; i < current.getCount(); i++)
        {
            if (PlayerBaseline.isSet(relevant, i))
            {
                count++;
            }
        }
        message.clear();
        message.appendByte(SnapshotMessage.COMPLETE);
        message.appendVarInt(current.getTick());
        message.appendVarInt(count);
        for (int i = 0; i < current.getCount(); i++)
        {
            if (PlayerBaseline.isSet(relevant, i))
            {
                writeObject(current, i, current.getMask(i), false);
            }
        }
        return message.getLength();
    }

    /**
     * Writes the delta snapshot of the relevant objects of a capture against a baseline.
     *
     * @param current The capture.
     * @param relevant The relevance bits of its objects.
     * @param baseline The capture of the baseline, of an older tick.
     * @param baseRelevant The relevance bits of the objects of the baseline, as sent.
     * @return The number of bytes written.
     */
    int writeDelta(Capture current, long[] relevant, Capture baseline, long[] baseRelevant)
    {
        compare(current, relevant, baseline, baseRelevant);
        message.clear();
        message.appendByte(SnapshotMessage.DELTA);
        message.appendVarInt(current.getTick());
        message.appendVarInt(current.getTick() - baseline.getTick());
        message.appendVarInt(removedCount);
        for (int i = 0; i < removedCount; i++)
        {
            message.appendVarInt(removed[i]);
        }
        message.appendVarInt(changedCount);
        for (int i = 0; i < changedCount; i++)
        {
            writeObject(current, changed[i], sentMasks[i], true);
        }
        return message.getLength();
    }

    /**
     * Returns the snapshot written last.
     *
     * @return The message, reused.
     */
    SnapshotMessage getMessage()
    {
        return message;
    }

    /**
     * Finds the removed objects and the objects to send, merging the relevant objects of both captures by network id.
     *
     * @param current The capture.
     * @param relevant The relevance bits of its objects.
     * @param baseline The capture of the baseline.
     * @param baseRelevant The relevance bits of the objects of the baseline.
     */
    private void compare(Capture current, long[] relevant, Capture baseline, long[] baseRelevant)
    {
        ensureCapacity(Math.max(current.getCount(), baseline.getCount()));
        removedCount = 0;
        changedCount = 0;
        int base = 0;
        for (int i = 0; i < current.getCount(); i++)
        {
            if (PlayerBaseline.isSet(relevant, i))
            {
                base = removeBefore(baseline, baseRelevant, base, current.getNetworkId(i));
                base = compareObject(current, i, baseline, baseRelevant, base);
            }
        }
        removeBefore(baseline, baseRelevant, base, Integer.MAX_VALUE);
    }

    /**
     * Records a relevant object of the current capture: changed if the baseline holds it as relevant, new otherwise.
     *
     * @param current The capture.
     * @param index The index of the object in it.
     * @param baseline The capture of the baseline.
     * @param baseRelevant Its relevance bits.
     * @param base The index of the first object of the baseline at or above its network id.
     * @return The index of the first object of the baseline above its network id.
     */
    private int compareObject(Capture current, int index, Capture baseline, long[] baseRelevant, int base)
    {
        int next = base;
        if (base < baseline.getCount() && baseline.getNetworkId(base) == current.getNetworkId(index))
        {
            next++;
        }
        if (next > base && PlayerBaseline.isSet(baseRelevant, base))
        {
            addChanged(current, index, baseline, base);
        }
        else
        {
            addSent(index, current.getMask(index));
        }
        return next;
    }

    /**
     * Records as removed the relevant objects of the baseline below a network id.
     *
     * @param baseline The capture of the baseline.
     * @param baseRelevant Its relevance bits.
     * @param from The index of the first object of the baseline not merged yet.
     * @param networkId The network id.
     * @return The index of the first object of the baseline at or above the network id.
     */
    private int removeBefore(Capture baseline, long[] baseRelevant, int from, int networkId)
    {
        int index = from;
        while (index < baseline.getCount() && baseline.getNetworkId(index) < networkId)
        {
            if (PlayerBaseline.isSet(baseRelevant, index))
            {
                removed[removedCount] = baseline.getNetworkId(index);
                removedCount++;
            }
            index++;
        }
        return index;
    }

    /**
     * Records an object of both captures if it changed.
     *
     * @param current The capture.
     * @param index The index of the object in it.
     * @param baseline The capture of the baseline.
     * @param base The index of the object in the baseline.
     */
    private void addChanged(Capture current, int index, Capture baseline, int base)
    {
        final long sent = changedTraits(current, index, baseline, base);
        if (sent != 0L
            || current.getTypeRank(index) != baseline.getTypeRank(base)
            || current.getOwner(index) != baseline.getOwner(base)
            || current.getMask(index) != baseline.getMask(base))
        {
            addSent(index, sent);
        }
    }

    /**
     * Records an object to send.
     *
     * @param index The index of the object in the current capture.
     * @param sent The traits to send.
     */
    private void addSent(int index, long sent)
    {
        changed[changedCount] = index;
        sentMasks[changedCount] = sent;
        changedCount++;
    }

    /**
     * Returns the traits of an object whose bytes differ from the baseline, or that the baseline lacks.
     *
     * @param current The capture.
     * @param index The index of the object in it.
     * @param baseline The capture of the baseline.
     * @param base The index of the object in the baseline.
     * @return The mask of the traits to send.
     */
    private static long changedTraits(Capture current, int index, Capture baseline, int base)
    {
        long sent = 0L;
        int baseEntry = baseline.getFirstEntry(base);
        final int baseEnd = baseline.getFirstEntry(base + 1);
        for (int entry = current.getFirstEntry(index); entry < current.getFirstEntry(index + 1); entry++)
        {
            final int rank = current.getRank(entry);
            while (baseEntry < baseEnd && baseline.getRank(baseEntry) < rank)
            {
                baseEntry++;
            }
            if (baseEntry == baseEnd
                || baseline.getRank(baseEntry) != rank
                || !current.isSame(entry, baseline, baseEntry))
            {
                sent |= 1L << rank;
            }
        }
        return sent;
    }

    /**
     * Writes an object: its header, then the traits of the sent mask.
     *
     * @param capture The capture.
     * @param index The index of the object.
     * @param sent The traits whose bytes are written.
     * @param delta {@code true} to write the sent mask after the trait mask (delta layout).
     */
    private void writeObject(Capture capture, int index, long sent, boolean delta)
    {
        message.appendVarInt(capture.getNetworkId(index));
        message.appendVarInt(capture.getTypeRank(index));
        message.appendVarInt(capture.getOwner(index));
        message.appendVarLong(capture.getMask(index));
        if (delta)
        {
            message.appendVarLong(sent);
        }
        for (int entry = capture.getFirstEntry(index); entry < capture.getFirstEntry(index + 1); entry++)
        {
            if ((sent & 1L << capture.getRank(entry)) != 0L)
            {
                message.appendVarInt(capture.getLength(entry));
                capture.appendBytes(entry, message);
            }
        }
    }

    /**
     * Grows the scratch arrays to hold a number of objects.
     *
     * @param objects The number of objects.
     */
    private void ensureCapacity(int objects)
    {
        if (objects > changed.length)
        {
            final int capacity = Math.max(objects, changed.length * 2);
            removed = Arrays.copyOf(removed, capacity);
            changed = Arrays.copyOf(changed, capacity);
            sentMasks = Arrays.copyOf(sentMasks, capacity);
        }
    }
}
