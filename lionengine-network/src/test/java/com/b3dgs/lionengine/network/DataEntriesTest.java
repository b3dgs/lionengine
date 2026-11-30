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
package com.b3dgs.lionengine.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test {@link DataEntries}: the read of the entries of a DATA packet, their offsets and fields, and the entries
 * refused as malformed (REQ-NET-004, ADR-0039 section 3).
 */
final class DataEntriesTest
{
    /** Datagram size used by the tests. */
    private static final int PAYLOAD = 512;
    /** Largest fragment of a reliable message, for {@link #PAYLOAD}. */
    private static final int RELIABLE_FRAGMENT = 484;
    /** Capacity of the writer and the reader. */
    private static final int CAPACITY = 2048;
    /** Length of a message in the tests. */
    private static final int LENGTH = 10;
    /** Stream of the tests. */
    private static final int STREAM = 9;
    /** Sequence of the tests. */
    private static final int SEQUENCE = 0xBEEF;
    /** Value of the last byte of a varint that does not fit an {@code int}. */
    private static final byte VARINT_LAST = 0x0F;

    /**
     * Writes the content of an entry.
     *
     * @param writer The writer.
     * @param length The length.
     */
    private static void content(NetWriter writer, int length)
    {
        writer.writeBytes(new byte[length], 0, length);
    }

    /**
     * Writes a reliable entry.
     *
     * @param writer The writer.
     * @param id The id.
     * @param index The fragment index.
     * @param count The fragments of the message.
     * @param length The length of the content.
     */
    private static void reliable(NetWriter writer, int id, int index, int count, int length)
    {
        Entries.beginReliable(writer, id, index, count, length);
        content(writer, length);
    }

    /**
     * Writes an unreliable entry.
     *
     * @param writer The writer.
     * @param index The fragment index.
     * @param count The fragments of the message.
     * @param length The length of the content.
     */
    private static void unreliable(NetWriter writer, int index, int count, int length)
    {
        Entries.beginUnreliable(writer, STREAM, SEQUENCE, index, count, length);
        content(writer, length);
    }

    /**
     * Reads the entries of a writer.
     *
     * @param entries The entries.
     * @param writer The writer.
     * @param receiver The receiver.
     * @return {@code true} if read without error.
     */
    private static boolean read(DataEntries entries, NetWriter writer, ReliableReceiver receiver)
    {
        final NetReader reader = new NetReader(CAPACITY);
        reader.load(writer);
        return entries.read(reader, PAYLOAD, receiver);
    }

    /**
     * Reads the entries of a writer with a new receiver.
     *
     * @param writer The writer.
     * @return {@code true} if read without error.
     */
    private static boolean read(NetWriter writer)
    {
        return read(new DataEntries(), writer, new ReliableReceiver());
    }

    /**
     * A packet without entry is read, with no entry.
     */
    @Test
    void testEmpty()
    {
        final DataEntries entries = new DataEntries();

        assertTrue(read(entries, new NetWriter(CAPACITY), new ReliableReceiver()));
        assertEquals(0, entries.size());
        assertFalse(entries.hasReliable());
    }

    /**
     * A whole reliable entry has its id, a single fragment and its content offset.
     */
    @Test
    void testReliableWhole()
    {
        final DataEntries entries = new DataEntries();
        final NetWriter writer = new NetWriter(CAPACITY);
        reliable(writer, 5, 0, 1, LENGTH);

        assertTrue(read(entries, writer, new ReliableReceiver()));

        assertEquals(1, entries.size());
        assertTrue(entries.hasReliable());
        assertTrue(entries.isReliable(0));
        assertEquals(5, entries.getId(0));
        assertEquals(0, entries.getIndex(0));
        assertEquals(1, entries.getCount(0));
        assertEquals(LENGTH, entries.getLength(0));
        assertEquals(Entries.reliableBytes(1, LENGTH) - LENGTH, entries.getOffset(0));
    }

    /**
     * A reliable fragment has its id, its index and its count.
     */
    @Test
    void testReliableFragment()
    {
        final DataEntries entries = new DataEntries();
        final NetWriter writer = new NetWriter(CAPACITY);
        reliable(writer, 6, 1, 2, LENGTH - 1);

        assertTrue(read(entries, writer, new ReliableReceiver()));

        assertEquals(1, entries.size());
        assertTrue(entries.isReliable(0));
        assertEquals(6, entries.getId(0));
        assertEquals(1, entries.getIndex(0));
        assertEquals(2, entries.getCount(0));
        assertEquals(LENGTH - 1, entries.getLength(0));
        assertEquals(Entries.reliableBytes(2, LENGTH - 1) - LENGTH + 1, entries.getOffset(0));
    }

    /**
     * A whole unreliable entry has its stream, its sequence and a single fragment.
     */
    @Test
    void testUnreliableWhole()
    {
        final DataEntries entries = new DataEntries();
        final NetWriter writer = new NetWriter(CAPACITY);
        unreliable(writer, 0, 1, LENGTH);

        assertTrue(read(entries, writer, new ReliableReceiver()));

        assertEquals(1, entries.size());
        assertFalse(entries.hasReliable());
        assertFalse(entries.isReliable(0));
        assertEquals(STREAM, entries.getId(0));
        assertEquals(SEQUENCE, entries.getSequence(0));
        assertEquals(0, entries.getIndex(0));
        assertEquals(1, entries.getCount(0));
        assertEquals(LENGTH, entries.getLength(0));
        assertEquals(Entries.unreliableBytes(1, LENGTH) - LENGTH, entries.getOffset(0));
    }

    /**
     * An unreliable fragment has its stream, its sequence, its index and its count.
     */
    @Test
    void testUnreliableFragment()
    {
        final DataEntries entries = new DataEntries();
        final NetWriter writer = new NetWriter(CAPACITY);
        unreliable(writer, 2, 3, LENGTH);

        assertTrue(read(entries, writer, new ReliableReceiver()));

        assertEquals(1, entries.size());
        assertFalse(entries.hasReliable());
        assertFalse(entries.isReliable(0));
        assertEquals(STREAM, entries.getId(0));
        assertEquals(SEQUENCE, entries.getSequence(0));
        assertEquals(2, entries.getIndex(0));
        assertEquals(3, entries.getCount(0));
        assertEquals(LENGTH, entries.getLength(0));
        assertEquals(Entries.unreliableBytes(3, LENGTH) - LENGTH, entries.getOffset(0));
    }

    /**
     * Several entries of every kind are read in order, each with its own offset after the previous content.
     */
    @Test
    void testMixed()
    {
        final DataEntries entries = new DataEntries();
        final NetWriter writer = new NetWriter(CAPACITY);
        reliable(writer, 0, 0, 1, LENGTH);
        unreliable(writer, 0, 1, 0);
        reliable(writer, 1, 0, 2, RELIABLE_FRAGMENT);
        unreliable(writer, 1, 2, 1);

        assertTrue(read(entries, writer, new ReliableReceiver()));

        assertEquals(4, entries.size());
        assertTrue(entries.hasReliable());
        assertTrue(entries.isReliable(0));
        assertFalse(entries.isReliable(1));
        assertTrue(entries.isReliable(2));
        assertFalse(entries.isReliable(3));
        assertEquals(0, entries.getLength(1));
        assertEquals(RELIABLE_FRAGMENT, entries.getLength(2));
        assertEquals(1, entries.getLength(3));
        assertEquals(4, entries.getOffset(0));
        assertEquals(19, entries.getOffset(1));
        assertEquals(26, entries.getOffset(2));
        assertEquals(517, entries.getOffset(3));
        assertEquals(writer.getSize(), entries.getOffset(3) + 1);
    }

    /**
     * Reading again replaces the entries of the previous packet.
     */
    @Test
    void testReadAgain()
    {
        final DataEntries entries = new DataEntries();
        final NetWriter first = new NetWriter(CAPACITY);
        reliable(first, 0, 0, 1, LENGTH);
        unreliable(first, 0, 1, LENGTH);
        final NetWriter second = new NetWriter(CAPACITY);
        unreliable(second, 0, 1, 1);

        assertTrue(read(entries, first, new ReliableReceiver()));
        assertTrue(read(entries, second, new ReliableReceiver()));

        assertEquals(1, entries.size());
        assertFalse(entries.hasReliable());
    }

    /**
     * An unknown tag is refused.
     *
     * @param tag The tag.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        4, 5, 127, 255
    })
    void testUnknownTag(int tag)
    {
        final NetWriter writer = new NetWriter(CAPACITY);
        writer.writeByte((byte) tag);
        content(writer, LENGTH);

        assertFalse(read(writer));
    }

    /**
     * An entry cut inside its header is refused.
     *
     * @param tag The tag of the entry.
     * @param bytes The bytes written after the tag.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 0", "0, 1", "0, 2", "1, 0", "1, 1", "1, 3", "2, 2", "2, 3", "2, 4", "3, 3", "3, 4", "3, 5"
    })
    void testCutHeader(int tag, int bytes)
    {
        final NetWriter writer = new NetWriter(CAPACITY);
        writer.writeByte((byte) tag);
        content(writer, bytes);

        assertFalse(read(writer));
    }

    /**
     * An entry cut inside its content is refused.
     *
     * @param reliable {@code true} for a reliable entry.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        true, false
    })
    void testCutContent(boolean reliable)
    {
        final NetWriter writer = new NetWriter(CAPACITY);
        if (reliable)
        {
            Entries.beginReliable(writer, 0, 0, 1, LENGTH);
        }
        else
        {
            Entries.beginUnreliable(writer, STREAM, SEQUENCE, 0, 1, LENGTH);
        }
        content(writer, LENGTH - 1);

        assertFalse(read(writer));
    }

    /**
     * A length that is not a valid {@code int} is refused.
     */
    @Test
    void testNegativeLength()
    {
        final NetWriter writer = new NetWriter(CAPACITY);
        writer.writeByte((byte) Entries.RELIABLE);
        writer.writeShort(0);
        for (int i = 0; i < NetWriter.INT_BYTES; i++)
        {
            writer.writeByte((byte) 0xFF);
        }
        writer.writeByte(VARINT_LAST);

        assertFalse(read(writer));
    }

    /**
     * A fragment is refused when its count is below 2, its index is not below its count, a fragment that is not the
     * last one has not the fragment size, or the last one is empty or over the fragment size.
     *
     * @param reliable {@code true} for a reliable entry.
     * @param index The fragment index.
     * @param count The fragments of the message.
     * @param length The length of the fragment.
     * @param valid The expected result.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "true, 0, 2, 484, true", "true, 1, 2, 1, true", "true, 1, 2, 484, true", "true, 254, 255, 100, true",
        "true, 0, 1, 484, false", "true, 0, 0, 484, false", "true, 2, 2, 100, false", "true, 3, 2, 100, false",
        "true, 255, 2, 100, false", "true, 0, 2, 483, false", "true, 0, 2, 485, false", "true, 0, 2, 0, false",
        "true, 1, 2, 0, false", "true, 1, 2, 485, false", "true, 0, 3, 100, false", "true, 1, 3, 100, false",
        "false, 0, 2, 483, true", "false, 1, 2, 1, true", "false, 1, 2, 483, true", "false, 0, 1, 483, false",
        "false, 0, 0, 483, false", "false, 2, 2, 100, false", "false, 0, 2, 482, false", "false, 0, 2, 484, false",
        "false, 1, 2, 0, false", "false, 1, 2, 484, false"
    })
    void testFragmentRules(boolean reliable, int index, int count, int length, boolean valid)
    {
        final NetWriter writer = new NetWriter(CAPACITY);
        if (reliable)
        {
            writer.writeByte((byte) Entries.RELIABLE_FRAGMENT);
            writer.writeShort(0);
        }
        else
        {
            writer.writeByte((byte) Entries.UNRELIABLE_FRAGMENT);
            writer.writeByte((byte) STREAM);
            writer.writeShort(SEQUENCE);
        }
        writer.writeByte((byte) index);
        writer.writeByte((byte) count);
        writer.writeVarInt(length);
        content(writer, length);

        assertEquals(Boolean.valueOf(valid), Boolean.valueOf(read(writer)));
    }

    /**
     * A reliable id is accepted when delivered already or within 256 of the next one, and refused beyond.
     *
     * @param id The id.
     * @param valid The expected result.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, true", "255, true", "256, false", "32767, false", "32768, true", "65535, true"
    })
    void testReliableWindow(int id, boolean valid)
    {
        final NetWriter writer = new NetWriter(CAPACITY);
        reliable(writer, id, 0, 1, LENGTH);

        assertEquals(Boolean.valueOf(valid), Boolean.valueOf(read(writer)));
    }

    /**
     * A reliable id out of the window of the receiver makes the packet malformed, whichever entries precede it.
     */
    @Test
    void testReliableWindowAfterDelivery()
    {
        final ReliableReceiver receiver = new ReliableReceiver();
        receiver.store(0, 0, 1, new byte[1], 0, 1);
        receiver.poll();
        final NetWriter accepted = new NetWriter(CAPACITY);
        reliable(accepted, 256, 0, 1, LENGTH);
        final NetWriter refused = new NetWriter(CAPACITY);
        unreliable(refused, 0, 1, LENGTH);
        reliable(refused, 257, 0, 1, LENGTH);

        assertTrue(read(new DataEntries(), accepted, receiver));
        assertFalse(read(new DataEntries(), refused, receiver));
    }
}
