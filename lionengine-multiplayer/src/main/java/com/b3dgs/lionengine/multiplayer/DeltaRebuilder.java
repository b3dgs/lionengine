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

import com.b3dgs.lionengine.network.NetReader;

/**
 * Rebuilds the complete form of a delta snapshot from its baseline, checking the structure of the delta, so that a
 * client world applies every snapshot as a complete one (REQ-MP-006, REQ-MP-007, ADR-0115).
 *
 * <p>
 * The objects of the baseline and of the delta are merged by ascending network id: an object of the baseline that the
 * delta removes is left out, one the delta does not hold is kept as it is, one the delta holds takes its type, owner
 * and mask with the sent traits of the delta and the other traits of its mask from the baseline; an object only in the
 * delta is new and must send every trait. A delta is invalid when its kind, ticks, counts, network ids (ascending from
 * {@code 1} below {@link Integer#MAX_VALUE} in each list), type ranks, owners or masks are out of range, when a sent
 * mask holds a trait out of its mask, when it removes an object the baseline lacks or both removes and sends one, when
 * a trait it keeps is missing from the baseline, when a trait length exceeds its bytes, or when bytes follow its last
 * object. The baseline, rebuilt or checked before it was applied, is trusted. Allocates nothing once its arrays,
 * readers and messages fit the snapshots (they grow at a larger one, a warm-up cost).
 * </p>
 */
final class DeltaRebuilder
{
    /** The network id after every valid one. */
    private static final int END = Integer.MAX_VALUE;
    /** Fewest bytes of an object of a delta: five one-byte varints. */
    private static final int MIN_OBJECT_BYTES = 5;
    /** Number of bits of a mask. */
    private static final int MASK_BITS = 64;
    /** Initial number of removed network ids. */
    private static final int INITIAL_REMOVED = 64;

    /** The number of object types of the schema. */
    private final int typeCount;
    /** The number of replicated traits of the schema. */
    private final int traitCount;
    /** The objects of the rebuilt snapshot, after its header. */
    private final SnapshotMessage body = new SnapshotMessage();
    /** The reader of the delta. */
    private NetReader delta = new NetReader(SnapshotMessage.CAPACITY);
    /** The reader of the baseline, replaced by a larger one for a larger baseline. */
    private NetReader base = new NetReader(SnapshotMessage.CAPACITY);
    /** The delta being rebuilt. */
    private SnapshotMessage deltaMessage;
    /** The baseline of the delta being rebuilt. */
    private SnapshotMessage baseMessage;
    /** The network ids the delta removes, ascending. */
    private int[] removed = new int[INITIAL_REMOVED];
    /** The number of network ids removed. */
    private int removedCount;
    /** The next network id removed to meet in the baseline. */
    private int removedIndex;
    /** The objects of the delta not read yet. */
    private int changedLeft;
    /** The network id of the object of the delta read last, {@link #END} past the last. */
    private int changedId;
    /** Its type rank. */
    private int changedType;
    /** Its owner. */
    private int changedOwner;
    /** Its trait mask. */
    private long changedMask;
    /** Its sent mask. */
    private long changedSent;
    /** The objects of the baseline not read yet. */
    private int baseLeft;
    /** The network id of the object of the baseline read last, {@link #END} past the last. */
    private int baseId;
    /** The position of its first byte. */
    private int baseStart;
    /** The traits of the object of the baseline not read yet. */
    private long baseTraits;
    /** The number of objects of the rebuilt snapshot. */
    private int count;
    /** {@code false} once the delta is found invalid. */
    private boolean valid;

    /**
     * Creates a rebuilder for a schema.
     *
     * @param schema The schema.
     */
    DeltaRebuilder(ReplicationSchema schema)
    {
        typeCount = schema.getObjectTypeCount();
        traitCount = schema.getTraitCount();
    }

    /**
     * Rebuilds the complete form of a delta.
     *
     * @param message The delta snapshot, its baseline tick being the tick of {@code baseline}.
     * @param baseline The complete form of its baseline.
     * @param out The message receiving the complete form.
     * @return {@code true} if the delta is valid and {@code out} holds its complete form.
     */
    boolean rebuild(SnapshotMessage message, SnapshotMessage baseline, SnapshotMessage out)
    {
        deltaMessage = message;
        baseMessage = baseline;
        delta = message.load(delta);
        base = baseline.load(base);
        body.clear();
        count = 0;
        final int tick = readHeader();
        changedId = 0;
        nextChanged();
        nextBase();
        while (valid && (baseId != END || changedId != END))
        {
            merge();
        }
        valid = valid && removedIndex == removedCount && !delta.hasFailed() && delta.getRemaining() == 0;
        if (valid)
        {
            out.clear();
            out.appendByte(SnapshotMessage.COMPLETE);
            out.appendVarInt(tick);
            out.appendVarInt(count);
            out.append(body, 0, body.getLength());
        }
        return valid;
    }

    /**
     * Reads the header of the delta and its removed network ids, and the header of the baseline.
     *
     * @return The tick of the delta.
     */
    private int readHeader()
    {
        final boolean kind = delta.readByte() == SnapshotMessage.DELTA;
        final int tick = delta.readVarInt();
        final int distance = delta.readVarInt();
        valid = kind && tick >= 0 && distance >= 1 && distance <= tick;
        base.readByte();
        base.readVarInt();
        baseLeft = base.readVarInt();
        removedCount = delta.readVarInt();
        removedIndex = 0;
        valid = valid && removedCount >= 0 && removedCount <= delta.getRemaining();
        if (valid)
        {
            readRemoved();
        }
        changedLeft = delta.readVarInt();
        valid = valid && changedLeft >= 0 && changedLeft <= delta.getRemaining() / MIN_OBJECT_BYTES;
        return tick;
    }

    /**
     * Reads the removed network ids, checking that they ascend.
     */
    private void readRemoved()
    {
        if (removedCount > removed.length)
        {
            removed = Arrays.copyOf(removed, Math.max(removedCount, removed.length * 2));
        }
        int previous = 0;
        for (int i = 0; valid && i < removedCount; i++)
        {
            final int networkId = delta.readVarInt();
            valid = networkId > previous && networkId < END;
            removed[i] = networkId;
            previous = networkId;
        }
    }

    /**
     * Merges the next object: the one of the baseline, of the delta, or of both.
     */
    private void merge()
    {
        if (baseId < changedId)
        {
            keepBase();
            nextBase();
        }
        else if (changedId < baseId)
        {
            valid = changedSent == changedMask;
            writeChanged();
            nextChanged();
        }
        else
        {
            valid = !isRemoved(baseId);
            writeChanged();
            skipBaseTraits(-1L);
            nextBase();
            nextChanged();
        }
    }

    /**
     * Copies the object of the baseline as it is, or leaves it out when the delta removes it.
     */
    private void keepBase()
    {
        skipBaseTraits(-1L);
        if (isRemoved(baseId))
        {
            removedIndex++;
        }
        else
        {
            body.append(baseMessage, baseStart, base.getPosition() - baseStart);
            count++;
        }
    }

    /**
     * Tells whether the next removed network id is this one.
     *
     * @param networkId The network id.
     * @return {@code true} if the delta removes it.
     */
    private boolean isRemoved(int networkId)
    {
        return removedIndex < removedCount && removed[removedIndex] == networkId;
    }

    /**
     * Writes the object of the delta read last: its header, then each trait of its mask, from the delta when sent,
     * otherwise from the object of the baseline.
     */
    private void writeChanged()
    {
        body.appendVarInt(changedId);
        body.appendVarInt(changedType);
        body.appendVarInt(changedOwner);
        body.appendVarLong(changedMask);
        for (int rank = 0; valid && rank < traitCount; rank++)
        {
            final long bit = 1L << rank;
            if ((changedSent & bit) != 0L)
            {
                copyTrait(delta, deltaMessage);
            }
            else if ((changedMask & bit) != 0L)
            {
                skipBaseTraits(bit - 1L);
                valid = (baseTraits & bit) != 0L;
                copyTrait(base, baseMessage);
                baseTraits &= ~bit;
            }
        }
        count++;
    }

    /**
     * Reads the header of the next object of the delta and checks it, or marks the end.
     */
    private void nextChanged()
    {
        if (changedLeft == 0)
        {
            changedId = END;
        }
        else
        {
            final int networkId = delta.readVarInt();
            changedType = delta.readVarInt();
            changedOwner = delta.readVarInt();
            changedMask = delta.readVarLong();
            changedSent = delta.readVarLong();
            valid = valid && networkId > changedId && networkId < END && isHeader();
            changedId = networkId;
            changedLeft--;
        }
    }

    /**
     * Tells whether the type rank, owner and masks of the object of the delta read last are in range.
     *
     * @return {@code true} if valid.
     */
    private boolean isHeader()
    {
        final boolean type = changedType >= 0 && changedType < typeCount;
        final boolean mask = traitCount == MASK_BITS || (changedMask >>> traitCount) == 0L;
        final boolean sent = (changedSent & ~changedMask) == 0L;
        return type && changedOwner >= 0 && mask && sent;
    }

    /**
     * Reads the header of the next object of the baseline, or marks the end.
     */
    private void nextBase()
    {
        if (baseLeft == 0)
        {
            baseId = END;
        }
        else
        {
            baseStart = base.getPosition();
            baseId = base.readVarInt();
            base.readVarInt();
            base.readVarInt();
            baseTraits = base.readVarLong();
            baseLeft--;
        }
    }

    /**
     * Skips the traits of the object of the baseline not read yet that are within a mask.
     *
     * @param mask The ranks that may be skipped: {@code -1} for every trait left, {@code bit - 1} for those below a
     *            rank; the skipping stops at the first trait out of it.
     */
    private void skipBaseTraits(long mask)
    {
        long bit = Long.lowestOneBit(baseTraits);
        while ((bit & mask) != 0L)
        {
            skipTrait(base);
            baseTraits &= ~bit;
            bit = Long.lowestOneBit(baseTraits);
        }
    }

    /**
     * Copies a trait, its length and bytes, from a reader to the rebuilt objects.
     *
     * @param reader The reader, on the length of the trait.
     * @param source The message the reader holds.
     */
    private void copyTrait(NetReader reader, SnapshotMessage source)
    {
        if (valid)
        {
            final int start = reader.getPosition();
            skipTrait(reader);
            if (valid)
            {
                body.append(source, start, reader.getPosition() - start);
            }
        }
    }

    /**
     * Skips a trait, its length and bytes.
     *
     * @param reader The reader, on the length of the trait.
     */
    private void skipTrait(NetReader reader)
    {
        final int length = reader.readVarInt();
        valid = valid && length >= 0 && length <= reader.getRemaining();
        for (int i = 0; valid && i < length; i++)
        {
            reader.readByte();
        }
    }
}
