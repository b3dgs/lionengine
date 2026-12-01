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
import com.b3dgs.lionengine.network.NetWriter;

/**
 * The prediction history of a client world: for each of the last {@value #SIZE} client ticks run, the input frame it
 * ran with and the encoded replicated state of the predicted objects after its world update (REQ-MP-011, ADR-0038
 * section 5, ADR-0128).
 *
 * <p>
 * The state of a tick lists the predicted objects by ascending network id, each with its network id, its trait mask
 * and, for each replicated trait of the mask, the length then the bytes its codec writes: the layout of an object in a
 * snapshot after its type and owner, so that it is compared byte for byte with the snapshot of the same tick. The
 * ticks recorded are consecutive: a tick that does not follow the last one recorded starts the history again. A jump
 * or a start of the client tick clears it. Allocates nothing once its arrays fit the predicted objects (they grow at a
 * larger state, a warm-up cost).
 * </p>
 */
final class PredictionHistory
{
    /** Number of ticks kept. */
    static final int SIZE = 64;

    /** Mask of a tick within the slots. */
    private static final int MASK = SIZE - 1;
    /** No tick. */
    private static final int NONE = InputFrame.NO_TICK;
    /** Initial number of state bytes of a slot. */
    private static final int INITIAL_BYTES = 64;
    /** Initial number of objects of a slot. */
    private static final int INITIAL_OBJECTS = 4;

    /** The replicated traits. */
    private final WorldTraits traits;
    /** The slots, by tick modulo {@value #SIZE}. */
    private final Slot[] slots = new Slot[SIZE];
    /** The bytes of one trait. */
    private final NetWriter traitBytes = new NetWriter(SnapshotMessage.CAPACITY);
    /** Reads the bytes of a writer to copy them. */
    private final NetReader copy = new NetReader(SnapshotMessage.CAPACITY);
    /** The oldest tick kept, {@link #NONE} if none. */
    private int first = NONE;
    /** The newest tick kept, {@link #NONE} if none. */
    private int last = NONE;

    /**
     * Creates an empty history.
     *
     * @param traits The replicated traits of the world.
     * @param layout The layout of the input frames.
     */
    PredictionHistory(WorldTraits traits, InputLayout layout)
    {
        this.traits = traits;
        for (int i = 0; i < slots.length; i++)
        {
            slots[i] = new Slot(layout);
        }
    }

    /**
     * Forgets every tick kept.
     */
    void clear()
    {
        first = NONE;
        last = NONE;
    }

    /**
     * Records a tick run: its frame and the state of the predicted objects after its world update.
     *
     * @param tick The client tick, not negative.
     * @param frame The frame the tick ran with.
     * @param predicted The predicted objects, by ascending network id.
     */
    void store(int tick, InputFrame frame, ProxyMap predicted)
    {
        if (last == NONE || tick != last + 1)
        {
            first = tick;
        }
        else if (tick - first >= SIZE)
        {
            first = tick - MASK;
        }
        last = tick;
        final Slot slot = slots[tick & MASK];
        slot.frame.copy(frame);
        encode(slot, predicted);
    }

    /**
     * Records the state of a tick kept again, after its replay.
     *
     * @param tick The tick, kept.
     * @param predicted The predicted objects, by ascending network id.
     */
    void storeState(int tick, ProxyMap predicted)
    {
        encode(slots[tick & MASK], predicted);
    }

    /**
     * Tells whether a tick is kept.
     *
     * @param tick The tick.
     * @return {@code true} if its frame and state are kept.
     */
    boolean contains(int tick)
    {
        return last != NONE && tick >= first && tick <= last;
    }

    /**
     * Returns the frame of a tick kept.
     *
     * @param tick The tick, kept.
     * @return The frame, owned by the history.
     */
    InputFrame getFrame(int tick)
    {
        return slots[tick & MASK].frame;
    }

    /**
     * Compares the state of a tick kept with the predicted objects of the snapshot of that tick.
     *
     * @param tick The tick, kept.
     * @param applier The applier, holding the snapshot checked last.
     * @param message The snapshot checked last.
     * @return {@code true} if the snapshot holds the same predicted objects with the same trait masks and bytes.
     */
    boolean matches(int tick, SnapshotApplier applier, SnapshotMessage message)
    {
        final Slot slot = slots[tick & MASK];
        final SnapshotDecoder decoder = applier.getDecoder();
        boolean equal = true;
        int index = 0;
        for (int i = 0; equal && i < decoder.getCount(); i++)
        {
            if (applier.isPredicted(i))
            {
                equal = index < slot.count && matches(slot, index, decoder, i, message);
                index++;
            }
        }
        return equal && index == slot.count;
    }

    /**
     * Compares one predicted object of a slot with one object of a snapshot.
     *
     * @param slot The slot.
     * @param index The index of the object in the slot.
     * @param decoder The decoder of the snapshot.
     * @param received The index of the object in the snapshot.
     * @param message The snapshot.
     * @return {@code true} if the network ids, the masks and the trait bytes are equal.
     */
    private static boolean matches(Slot slot,
                                   int index,
                                   SnapshotDecoder decoder,
                                   int received,
                                   SnapshotMessage message)
    {
        final int start = decoder.getTraitStart(received);
        final int length = decoder.getTraitEnd(received) - start;
        final int from = slot.starts[index];
        boolean equal = slot.networkIds[index] == decoder.getNetworkId(received)
                        && slot.masks[index] == decoder.getMask(received)
                        && slot.starts[index + 1] - from == length;
        for (int i = 0; equal && i < length; i++)
        {
            equal = slot.state.get(from + i) == message.get(start + i);
        }
        return equal;
    }

    /**
     * Encodes the state of the predicted objects into a slot.
     *
     * @param slot The slot.
     * @param predicted The predicted objects, by ascending network id.
     */
    private void encode(Slot slot, ProxyMap predicted)
    {
        slot.clear(predicted.size());
        for (int i = 0; i < predicted.size(); i++)
        {
            final long objectId = predicted.getObject(i);
            long mask = 0L;
            for (int rank = 0; rank < traits.size(); rank++)
            {
                if (traits.has(rank, objectId))
                {
                    mask |= 1L << rank;
                }
            }
            slot.addObject(predicted.getNetworkId(i), mask);
            for (int rank = 0; rank < traits.size(); rank++)
            {
                if ((mask & 1L << rank) != 0L)
                {
                    encodeTrait(slot, rank, objectId);
                }
            }
            slot.endObject();
        }
    }

    /**
     * Encodes one trait of an object into a slot: its length, then its bytes.
     *
     * @param slot The slot.
     * @param rank The trait rank.
     * @param objectId The object, having the trait.
     */
    private void encodeTrait(Slot slot, int rank, long objectId)
    {
        traitBytes.clear();
        traits.write(rank, objectId, traitBytes);
        copy.load(traitBytes);
        slot.state.appendVarInt(traitBytes.getSize());
        while (copy.getRemaining() > 0)
        {
            slot.state.appendByte(copy.readByte());
        }
    }

    /**
     * The frame and the predicted state of one tick.
     */
    private static final class Slot
    {
        /** The frame the tick ran with. */
        private final InputFrame frame;
        /** The trait bytes of the predicted objects, one after the other. */
        private final SnapshotMessage state = new SnapshotMessage(INITIAL_BYTES);
        /** The network ids of the predicted objects, ascending. */
        private int[] networkIds = new int[INITIAL_OBJECTS];
        /** The trait masks of the predicted objects. */
        private long[] masks = new long[INITIAL_OBJECTS];
        /** The index of the first trait byte of each object in {@link #state}, then the length of the state. */
        private int[] starts = new int[INITIAL_OBJECTS + 1];
        /** The number of predicted objects. */
        private int count;

        /**
         * Creates an empty slot.
         *
         * @param layout The layout of the input frames.
         */
        Slot(InputLayout layout)
        {
            frame = new InputFrame(layout);
        }

        /**
         * Empties the state, to hold a number of objects.
         *
         * @param objects The number of objects.
         */
        void clear(int objects)
        {
            if (objects > networkIds.length)
            {
                final int capacity = Math.max(objects, networkIds.length * 2);
                networkIds = Arrays.copyOf(networkIds, capacity);
                masks = Arrays.copyOf(masks, capacity);
                starts = Arrays.copyOf(starts, capacity + 1);
            }
            state.clear();
            count = 0;
            starts[0] = 0;
        }

        /**
         * Adds an object after the last one; its traits follow.
         *
         * @param networkId The network id.
         * @param mask The trait mask.
         */
        void addObject(int networkId, long mask)
        {
            networkIds[count] = networkId;
            masks[count] = mask;
            starts[count] = state.getLength();
        }

        /**
         * Ends the object added last.
         */
        void endObject()
        {
            count++;
            starts[count] = state.getLength();
        }
    }
}
