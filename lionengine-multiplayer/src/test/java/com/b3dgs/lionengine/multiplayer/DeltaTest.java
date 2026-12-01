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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;

/**
 * Test the delta snapshots without a session: the writer of the server against a baseline (changed traits only,
 * objects left out, removed, new, relevance), the rebuilding of the complete form by the client, byte for byte equal to
 * the complete snapshot of the server, and the invalid deltas the client refuses (REQ-MP-006, REQ-MP-012, ADR-0114).
 */
final class DeltaTest
{
    /** Tick of the baselines. */
    private static final int BASE_TICK = 30;
    /** Tick of the current captures. */
    private static final int TICK = 33;
    /** Every object relevant. */
    private static final long[] ALL = all();

    /**
     * The invalid deltas, against the baseline of {@link #baseline()}: objects 1 (type 0, owner 0, trait 0) and 2 (type
     * 1, owner 2, traits 0 and 1), in a schema of two object types and six traits.
     */
    enum Invalid
    {
        /** The kind byte is the complete kind. */
        KIND(message ->
        {
            message.appendByte(SnapshotMessage.COMPLETE);
            message.appendVarInt(TICK);
            message.appendVarInt(TICK - BASE_TICK);
            empty(message);
        }),
        /** The distance is {@code 0}. */
        DISTANCE_ZERO(message -> header(message, TICK, 0)),
        /** The distance is above the tick. */
        DISTANCE_ABOVE(message -> header(message, TICK, TICK + 1)),
        /** The removed count is larger than the bytes allow. */
        REMOVED_COUNT(message ->
        {
            header(message, TICK, TICK - BASE_TICK);
            message.appendVarInt(1000);
        }),
        /** The removed network id {@code 0}. */
        REMOVED_ZERO(message -> removed(message, 0)),
        /** The removed network ids do not ascend. */
        REMOVED_ORDER(message -> removed(message, 2, 1)),
        /** A removed object is not in the baseline. */
        REMOVED_ABSENT(message -> removed(message, 3)),
        /** An object is removed and sent. */
        REMOVED_AND_SENT(message ->
        {
            header(message, TICK, TICK - BASE_TICK);
            message.appendVarInt(1);
            message.appendVarInt(2);
            message.appendVarInt(1);
            object(message, 2, 1, 2, 0b11L, 0L);
        }),
        /** The object count is larger than the bytes allow. */
        CHANGED_COUNT(message ->
        {
            header(message, TICK, TICK - BASE_TICK);
            message.appendVarInt(0);
            message.appendVarInt(1000);
        }),
        /** The network ids of the objects do not ascend. */
        CHANGED_ORDER(message ->
        {
            changed(message, 2);
            object(message, 4, 0, 0, 0L, 0L);
            object(message, 3, 0, 0, 0L, 0L);
        }),
        /** A network id is {@link Integer#MAX_VALUE}. */
        MAX_ID(message ->
        {
            changed(message, 1);
            object(message, Integer.MAX_VALUE, 0, 0, 0L, 0L);
        }),
        /** A type rank is out of range. */
        TYPE_RANK(message ->
        {
            changed(message, 1);
            object(message, 4, 2, 0, 0L, 0L);
        }),
        /** An owner is negative. */
        NEGATIVE_OWNER(message ->
        {
            changed(message, 1);
            object(message, 4, 0, -1, 0L, 0L);
        }),
        /** A mask names a trait out of the schema. */
        MASK_BIT(message ->
        {
            changed(message, 1);
            object(message, 4, 0, 0, 1L << 6, 1L << 6);
        }),
        /** A sent mask holds a trait out of the mask. */
        SENT_OUT_OF_MASK(message ->
        {
            changed(message, 1);
            object(message, 2, 1, 2, 0b01L, 0b10L);
        }),
        /** A new object does not send every trait. */
        NEW_PARTIAL(message ->
        {
            changed(message, 1);
            object(message, 4, 0, 0, 0b11L, 0b01L);
            trait(message, 1);
        }),
        /** A trait kept from the baseline is missing there. */
        KEPT_MISSING(message ->
        {
            changed(message, 1);
            object(message, 1, 0, 0, 0b11L, 0b01L);
            trait(message, 1);
        }),
        /** A trait length is beyond the end. */
        TRAIT_LENGTH(message ->
        {
            changed(message, 1);
            object(message, 4, 0, 0, 0b1L, 0b1L);
            message.appendVarInt(100);
        }),
        /** A byte follows the last object. */
        TRAILING(message ->
        {
            empty(header(message, TICK, TICK - BASE_TICK));
            message.appendByte(7);
        });

        /** Writes the delta. */
        private final Consumer<SnapshotMessage> content;

        /**
         * Creates an invalid delta.
         *
         * @param content Writes the bytes.
         */
        Invalid(Consumer<SnapshotMessage> content)
        {
            this.content = content;
        }

        /**
         * Writes the delta.
         *
         * @return The message.
         */
        SnapshotMessage write()
        {
            final SnapshotMessage message = new SnapshotMessage();
            content.accept(message);
            return message;
        }
    }

    /**
     * Creates the relevance bits of every object.
     *
     * @return The bits.
     */
    private static long[] all()
    {
        final long[] bits = new long[2];
        Arrays.fill(bits, -1L);
        return bits;
    }

    /**
     * Writes the header of a delta.
     *
     * @param message The message.
     * @param tick The tick.
     * @param distance The distance from the baseline.
     * @return The message.
     */
    static SnapshotMessage header(SnapshotMessage message, int tick, int distance)
    {
        message.appendByte(SnapshotMessage.DELTA);
        message.appendVarInt(tick);
        message.appendVarInt(distance);
        return message;
    }

    /**
     * Writes no removed object and no object.
     *
     * @param message The message.
     */
    static void empty(SnapshotMessage message)
    {
        message.appendVarInt(0);
        message.appendVarInt(0);
    }

    /**
     * Writes the header of a delta removing objects, and no object.
     *
     * @param message The message.
     * @param networkIds The removed network ids.
     */
    static void removed(SnapshotMessage message, int... networkIds)
    {
        header(message, TICK, TICK - BASE_TICK);
        message.appendVarInt(networkIds.length);
        for (final int networkId : networkIds)
        {
            message.appendVarInt(networkId);
        }
        message.appendVarInt(0);
    }

    /**
     * Writes the header of a delta without removed object, before its objects.
     *
     * @param message The message.
     * @param count The object count.
     */
    static void changed(SnapshotMessage message, int count)
    {
        header(message, TICK, TICK - BASE_TICK);
        message.appendVarInt(0);
        message.appendVarInt(count);
    }

    /**
     * Writes the header of an object of a delta.
     *
     * @param message The message.
     * @param networkId The network id.
     * @param typeRank The type rank.
     * @param owner The owner.
     * @param mask The trait mask.
     * @param sent The sent mask.
     */
    static void object(SnapshotMessage message, int networkId, int typeRank, int owner, long mask, long sent)
    {
        message.appendVarInt(networkId);
        message.appendVarInt(typeRank);
        message.appendVarInt(owner);
        message.appendVarLong(mask);
        message.appendVarLong(sent);
    }

    /**
     * Writes a trait of one byte.
     *
     * @param message The message.
     * @param value The byte.
     */
    static void trait(SnapshotMessage message, int value)
    {
        message.appendVarInt(1);
        message.appendByte(value);
    }

    /**
     * Adds a trait to the last object of a capture.
     *
     * @param capture The capture.
     * @param rank The trait rank.
     * @param bytes The bytes of the trait.
     */
    private static void add(Capture capture, int rank, int... bytes)
    {
        final NetWriter writer = new NetWriter(SnapshotMessage.CAPACITY);
        for (final int value : bytes)
        {
            writer.writeByte((byte) value);
        }
        final NetReader reader = new NetReader(SnapshotMessage.CAPACITY);
        reader.load(writer);
        capture.addTrait(rank, reader, bytes.length);
    }

    /**
     * Creates the baseline of the invalid deltas: objects 1 (type 0, owner 0, trait 0 {@code 7}) and 2 (type 1, owner
     * 2, traits 0 {@code 8} and 1 {@code 9}) at {@link #BASE_TICK}.
     *
     * @return The capture.
     */
    private static Capture baseline()
    {
        final Capture capture = new Capture();
        capture.start(BASE_TICK);
        capture.addObject(1, 0, 0, 0b1L, 1L);
        add(capture, 0, 7);
        capture.addObject(2, 1, 2, 0b11L, 2L);
        add(capture, 0, 8);
        add(capture, 1, 9);
        return capture;
    }

    /**
     * Writes the complete form of a capture.
     *
     * @param capture The capture.
     * @param relevant The relevance bits.
     * @return A copy of the complete snapshot.
     */
    private static SnapshotMessage complete(Capture capture, long[] relevant)
    {
        final SnapshotWriter writer = new SnapshotWriter();
        writer.writeComplete(capture, relevant);
        final SnapshotMessage copy = new SnapshotMessage();
        copy.copyFrom(writer.getMessage());
        return copy;
    }

    /**
     * Returns the bytes of a message.
     *
     * @param message The message.
     * @return The bytes.
     */
    private static byte[] bytes(SnapshotMessage message)
    {
        final byte[] bytes = new byte[message.getLength()];
        for (int i = 0; i < bytes.length; i++)
        {
            bytes[i] = message.get(i);
        }
        return bytes;
    }

    /**
     * Creates the relevance bits of some objects.
     *
     * @param indices The indices of the relevant objects.
     * @return The bits.
     */
    private static long[] relevant(int... indices)
    {
        final long[] bits = new long[1];
        for (final int index : indices)
        {
            PlayerBaseline.set(bits, index);
        }
        return bits;
    }

    /**
     * Creates the current capture of the round trips: object 1 with trait 0 changed, 2 equal, 3 removed, 4 new, 5 with
     * trait 1 added, 6 with its owner changed and trait 2 removed, 7 new to the relevant objects.
     *
     * @return The capture.
     */
    private static Capture current()
    {
        final Capture capture = new Capture();
        capture.start(TICK);
        capture.addObject(1, 0, 0, 0b11L, 1L);
        add(capture, 0, 1, 9);
        add(capture, 1, 3);
        capture.addObject(2, 1, 0, 0b1L, 2L);
        add(capture, 0, 4);
        capture.addObject(4, 0, 1, 0b101L, 4L);
        add(capture, 0, 10);
        add(capture, 2, 11, 12);
        capture.addObject(5, 1, 0, 0b11L, 5L);
        add(capture, 0, 7);
        add(capture, 1, 13);
        capture.addObject(6, 0, 3, 0b1L, 6L);
        add(capture, 0, 14);
        capture.addObject(7, 0, 0, 0b1L, 7L);
        add(capture, 0, 15);
        return capture;
    }

    /**
     * Creates the baseline of the round trips: objects 1, 2, 3, 5, 6 and 7, of which 7 is not relevant.
     *
     * @return The capture.
     */
    private static Capture previous()
    {
        final Capture capture = new Capture();
        capture.start(BASE_TICK);
        capture.addObject(1, 0, 0, 0b11L, 1L);
        add(capture, 0, 1, 2);
        add(capture, 1, 3);
        capture.addObject(2, 1, 0, 0b1L, 2L);
        add(capture, 0, 4);
        capture.addObject(3, 0, 0, 0b100L, 3L);
        add(capture, 2, 5, 6);
        capture.addObject(5, 1, 0, 0b1L, 5L);
        add(capture, 0, 7);
        capture.addObject(6, 0, 2, 0b101L, 6L);
        add(capture, 0, 14);
        add(capture, 2, 16);
        capture.addObject(7, 0, 0, 0b1L, 7L);
        add(capture, 0, 15);
        return capture;
    }

    /**
     * The delta holds only what differs from the relevant baseline: object 3 removed, 2 left out, 1 with trait 0, 4 and
     * 7 with every trait, 5 with trait 1, 6 with its header only; the client rebuilds the complete snapshot of the
     * server byte for byte.
     */
    @Test
    void testRoundTrip()
    {
        final Capture current = current();
        final Capture previous = previous();
        final long[] baseRelevant = relevant(0, 1, 2, 3, 4);
        final SnapshotWriter writer = new SnapshotWriter();

        final int size = writer.writeDelta(current, ALL, previous, baseRelevant);

        final SnapshotMessage expected = header(new SnapshotMessage(), TICK, TICK - BASE_TICK);
        expected.appendVarInt(1);
        expected.appendVarInt(3);
        expected.appendVarInt(5);
        object(expected, 1, 0, 0, 0b11L, 0b1L);
        expected.appendVarInt(2);
        expected.appendByte(1);
        expected.appendByte(9);
        object(expected, 4, 0, 1, 0b101L, 0b101L);
        trait(expected, 10);
        expected.appendVarInt(2);
        expected.appendByte(11);
        expected.appendByte(12);
        object(expected, 5, 1, 0, 0b11L, 0b10L);
        trait(expected, 13);
        object(expected, 6, 0, 3, 0b1L, 0L);
        object(expected, 7, 0, 0, 0b1L, 0b1L);
        trait(expected, 15);
        assertArrayEquals(bytes(expected), bytes(writer.getMessage()));
        assertEquals(expected.getLength(), size);

        final SnapshotMessage rebuilt = new SnapshotMessage();
        final DeltaRebuilder rebuilder = new DeltaRebuilder(new Side().schema);
        assertTrue(rebuilder.rebuild(writer.getMessage(), complete(previous, baseRelevant), rebuilt));
        assertArrayEquals(bytes(complete(current, ALL)), bytes(rebuilt));
        assertTrue(new SnapshotDecoder(new Side().schema).decode(rebuilt));
    }

    /**
     * Objects that stop being relevant are removed, objects that become relevant are new: the rebuilt snapshot is the
     * complete snapshot of the relevant objects.
     */
    @Test
    void testRelevance()
    {
        final Capture current = current();
        final Capture previous = previous();
        final long[] baseRelevant = relevant(0, 2, 4, 5);
        final long[] relevant = relevant(1, 2, 3);
        final SnapshotWriter writer = new SnapshotWriter();
        writer.writeDelta(current, relevant, previous, baseRelevant);

        final SnapshotMessage rebuilt = new SnapshotMessage();
        final DeltaRebuilder rebuilder = new DeltaRebuilder(new Side().schema);

        assertTrue(rebuilder.rebuild(writer.getMessage(), complete(previous, baseRelevant), rebuilt));
        assertArrayEquals(bytes(complete(current, relevant)), bytes(rebuilt));
    }

    /**
     * A delta against an equal baseline holds no object: only its header and two empty counts.
     */
    @Test
    void testUnchanged()
    {
        final SnapshotWriter writer = new SnapshotWriter();
        final Capture current = current();
        final Capture same = current();
        same.start(BASE_TICK);
        final Capture filled = current();

        final int size = writer.writeDelta(filled, ALL, rebase(same), ALL);

        assertEquals(5, size);
        assertTrue(writer.getMessage().isDelta());
        assertEquals(BASE_TICK, writer.getMessage().peekBaselineTick());
        assertTrue(writer.writeComplete(current, ALL) > size);
    }

    /**
     * Creates the copy of the current capture at the tick of the baselines.
     *
     * @param capture An empty capture.
     * @return The capture filled.
     */
    private static Capture rebase(Capture capture)
    {
        final Capture source = current();
        capture.start(BASE_TICK);
        final NetWriter writer = new NetWriter(SnapshotMessage.CAPACITY);
        final NetReader reader = new NetReader(SnapshotMessage.CAPACITY);
        for (int i = 0; i < source.getCount(); i++)
        {
            capture.addObject(source.getNetworkId(i),
                              source.getTypeRank(i),
                              source.getOwner(i),
                              source.getMask(i),
                              source.getObject(i));
            for (int entry = source.getFirstEntry(i); entry < source.getFirstEntry(i + 1); entry++)
            {
                final SnapshotMessage bytes = new SnapshotMessage();
                source.appendBytes(entry, bytes);
                writer.clear();
                for (int b = 0; b < bytes.getLength(); b++)
                {
                    writer.writeByte(bytes.get(b));
                }
                reader.load(writer);
                capture.addTrait(source.getRank(entry), reader, bytes.getLength());
            }
        }
        return capture;
    }

    /**
     * Without relevant object in the baseline, every relevant object is new; without relevant object now, every object
     * of the baseline is removed.
     */
    @Test
    void testEverythingNewOrRemoved()
    {
        final Capture current = current();
        final Capture previous = previous();
        final long[] none = new long[1];
        final SnapshotWriter writer = new SnapshotWriter();
        final DeltaRebuilder rebuilder = new DeltaRebuilder(new Side().schema);
        final SnapshotMessage rebuilt = new SnapshotMessage();

        writer.writeDelta(current, ALL, previous, none);
        assertTrue(rebuilder.rebuild(writer.getMessage(), complete(previous, none), rebuilt));
        assertArrayEquals(bytes(complete(current, ALL)), bytes(rebuilt));

        writer.writeDelta(current, none, previous, ALL);
        assertTrue(rebuilder.rebuild(writer.getMessage(), complete(previous, ALL), rebuilt));
        assertArrayEquals(bytes(complete(current, none)), bytes(rebuilt));
    }

    /**
     * A valid hand-written delta against the baseline of the invalid ones is rebuilt: object 1 removed, object 2 with
     * trait 0 sent and trait 1 kept.
     */
    @Test
    void testValidByHand()
    {
        final SnapshotMessage delta = header(new SnapshotMessage(), TICK, TICK - BASE_TICK);
        delta.appendVarInt(1);
        delta.appendVarInt(1);
        delta.appendVarInt(1);
        object(delta, 2, 1, 2, 0b11L, 0b01L);
        trait(delta, 5);
        final SnapshotMessage rebuilt = new SnapshotMessage();

        assertTrue(new DeltaRebuilder(new Side().schema).rebuild(delta, complete(baseline(), ALL), rebuilt));

        final SnapshotMessage expected = new SnapshotMessage();
        expected.appendByte(SnapshotMessage.COMPLETE);
        expected.appendVarInt(TICK);
        expected.appendVarInt(1);
        expected.appendVarInt(2);
        expected.appendVarInt(1);
        expected.appendVarInt(2);
        expected.appendVarLong(0b11L);
        trait(expected, 5);
        trait(expected, 9);
        assertArrayEquals(bytes(expected), bytes(rebuilt));
    }

    /**
     * An invalid delta is refused.
     *
     * @param invalid The invalid delta.
     */
    @ParameterizedTest
    @EnumSource(Invalid.class)
    void testInvalid(Invalid invalid)
    {
        final SnapshotMessage rebuilt = new SnapshotMessage();
        final DeltaRebuilder rebuilder = new DeltaRebuilder(new Side().schema);

        assertFalse(rebuilder.rebuild(invalid.write(), complete(baseline(), ALL), rebuilt));
    }

    /**
     * A delta whose complete form exceeds {@value SnapshotMessage#CAPACITY} bytes is rebuilt: the messages and readers
     * grow.
     */
    @Test
    void testLargeBaseline()
    {
        final Capture large = new Capture();
        large.start(BASE_TICK);
        final int[] bytes = new int[1000];
        final int objects = 70;
        for (int i = 1; i <= objects; i++)
        {
            large.addObject(i, 0, 0, 0b1L, i);
            add(large, 0, bytes);
        }
        final long[] relevant = new long[2];
        Arrays.fill(relevant, -1L);
        final SnapshotMessage base = complete(large, relevant);
        assertTrue(base.getLength() > SnapshotMessage.CAPACITY);
        final SnapshotMessage delta = header(new SnapshotMessage(), TICK, TICK - BASE_TICK);
        delta.appendVarInt(1);
        delta.appendVarInt(objects);
        delta.appendVarInt(1);
        object(delta, objects + 1, 1, 0, 0L, 0L);
        final SnapshotMessage rebuilt = new SnapshotMessage();

        assertTrue(new DeltaRebuilder(new Side().schema).rebuild(delta, base, rebuilt));

        final int removedBytes = 4 + 2 + bytes.length;
        final int addedBytes = 4;
        assertEquals(base.getLength() - removedBytes + addedBytes, rebuilt.getLength());
        final SnapshotDecoder decoder = new SnapshotDecoder(new Side().schema);
        assertTrue(decoder.decode(rebuilt));
        assertEquals(objects, decoder.getCount());
        assertEquals(objects + 1, decoder.getNetworkId(objects - 1));
    }
}
