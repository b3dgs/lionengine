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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Test {@link Entries}: the sizes of the entries of a DATA packet, the cut of a message into fragments and the wire
 * layout of the entry headers (REQ-NET-004, ADR-0039 section 3).
 */
final class EntriesTest
{
    /** Datagram size used by the tests. */
    private static final int PAYLOAD = 512;
    /** Bytes of a packet after its header, for {@link #PAYLOAD}. */
    private static final int ROOM = 491;
    /** Largest fragment of a reliable message, for {@link #PAYLOAD}. */
    private static final int RELIABLE_FRAGMENT = 484;
    /** Largest fragment of an unreliable message, for {@link #PAYLOAD}. */
    private static final int UNRELIABLE_FRAGMENT = 483;
    /** Writer capacity. */
    private static final int CAPACITY = 64;
    /** Length of the message of the layout tests. */
    private static final int LENGTH = 10;
    /** Id of the message of the layout tests. */
    private static final int ID = 0x1234;
    /** Stream of the layout tests. */
    private static final int STREAM = 7;
    /** Sequence of the layout tests. */
    private static final int SEQUENCE = 0xABCD;
    /** Fragment index of the layout tests. */
    private static final int INDEX = 3;
    /** Fragment count of the layout tests. */
    private static final int COUNT = 5;

    /**
     * Returns a reader loaded with the bytes of a writer.
     *
     * @param writer The writer.
     * @return The reader.
     */
    private static NetReader reader(NetWriter writer)
    {
        final NetReader reader = new NetReader(CAPACITY);
        reader.load(writer);
        return reader;
    }

    /**
     * The tags are {@code 0} to {@code 3} and the smallest entry has 4 bytes.
     */
    @Test
    void testTags()
    {
        assertEquals(0, Entries.RELIABLE);
        assertEquals(1, Entries.UNRELIABLE);
        assertEquals(2, Entries.RELIABLE_FRAGMENT);
        assertEquals(3, Entries.UNRELIABLE_FRAGMENT);
        assertEquals(4, Entries.MIN_ENTRY_BYTES);
    }

    /**
     * The room of a packet is its payload without the 21-byte header, and the fragment sizes remove the entry header.
     */
    @Test
    void testSizes()
    {
        assertEquals(ROOM, Entries.room(PAYLOAD));
        assertEquals(RELIABLE_FRAGMENT, Entries.reliableFragmentSize(PAYLOAD));
        assertEquals(UNRELIABLE_FRAGMENT, Entries.unreliableFragmentSize(PAYLOAD));
    }

    /**
     * The bytes of an entry: the header, the length varint and the content.
     *
     * @param count The fragments of the message.
     * @param length The length of the content.
     * @param reliable The expected bytes of a reliable entry.
     * @param unreliable The expected bytes of an unreliable entry.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "1, 10, 14, 15", "2, 10, 16, 17", "1, 0, 4, 5", "1, 127, 131, 132", "1, 128, 133, 134", "3, 484, 491, 492"
    })
    void testEntryBytes(int count, int length, int reliable, int unreliable)
    {
        assertEquals(reliable, Entries.reliableBytes(count, length));
        assertEquals(unreliable, Entries.unreliableBytes(count, length));
    }

    /**
     * A message whose whole entry fits the room is not cut; a larger one is cut by fragment size, rounded up.
     *
     * @param length The length of the message.
     * @param count The expected fragments.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 1", "1, 1", "485, 1", "486, 1", "487, 2", "968, 2", "969, 3", "1000, 3", "65536, 136"
    })
    void testFragments(int length, int count)
    {
        assertEquals(count,
                     Entries.fragments(length, Entries.reliableBytes(1, length), PAYLOAD, RELIABLE_FRAGMENT));
    }

    /**
     * Every fragment has the fragment size, except the last one that has the rest; a whole message, even longer than
     * the fragment size, has its length.
     *
     * @param length The message length.
     * @param index The fragment index.
     * @param count The fragments of the message.
     * @param expected The expected length.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "1000, 0, 3, 484", "1000, 1, 3, 484", "1000, 2, 3, 32", "486, 0, 1, 486", "0, 0, 1, 0"
    })
    void testFragmentLength(int length, int index, int count, int expected)
    {
        assertEquals(expected, Entries.fragmentLength(length, RELIABLE_FRAGMENT, index, count));
    }

    /**
     * A fragment of a message has the fragment size, except the last one that has 1 to the fragment size bytes.
     *
     * @param index The fragment index.
     * @param count The fragments of the message.
     * @param length The length of the fragment.
     * @param valid The expected result.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, 2, 484, true", "0, 2, 483, false", "0, 2, 485, false", "0, 2, 0, false", "1, 2, 1, true",
        "1, 2, 484, true", "1, 2, 0, false", "1, 2, 485, false", "1, 3, 100, false", "2, 3, 100, true"
    })
    void testIsFragmentLength(int index, int count, int length, boolean valid)
    {
        assertEquals(Boolean.valueOf(valid),
                     Boolean.valueOf(Entries.isFragmentLength(index, count, length, RELIABLE_FRAGMENT)));
    }

    /**
     * A whole reliable entry is the tag {@code 0}, the id, the length varint.
     */
    @Test
    void testBeginReliableWhole()
    {
        final NetWriter writer = new NetWriter(CAPACITY);

        Entries.beginReliable(writer, ID, 0, 1, LENGTH);

        assertEquals(4, writer.getSize());
        final NetReader reader = reader(writer);
        assertEquals(Entries.RELIABLE, reader.readByte());
        assertEquals(ID, reader.readUnsignedShort());
        assertEquals(LENGTH, reader.readVarInt());
        assertEquals(0, reader.getRemaining());
        assertFalse(reader.hasFailed());
    }

    /**
     * A reliable fragment is the tag {@code 2}, the id, the index, the count and the length varint.
     */
    @Test
    void testBeginReliableFragment()
    {
        final NetWriter writer = new NetWriter(CAPACITY);

        Entries.beginReliable(writer, ID, INDEX, COUNT, LENGTH);

        assertEquals(Entries.reliableBytes(COUNT, LENGTH) - LENGTH, writer.getSize());
        final NetReader reader = reader(writer);
        assertEquals(Entries.RELIABLE_FRAGMENT, reader.readByte());
        assertEquals(ID, reader.readUnsignedShort());
        assertEquals(INDEX, reader.readByte());
        assertEquals(COUNT, reader.readByte());
        assertEquals(LENGTH, reader.readVarInt());
        assertEquals(0, reader.getRemaining());
    }

    /**
     * A whole unreliable entry is the tag {@code 1}, the stream, the sequence, the length varint.
     */
    @Test
    void testBeginUnreliableWhole()
    {
        final NetWriter writer = new NetWriter(CAPACITY);

        Entries.beginUnreliable(writer, STREAM, SEQUENCE, 0, 1, LENGTH);

        assertEquals(5, writer.getSize());
        final NetReader reader = reader(writer);
        assertEquals(Entries.UNRELIABLE, reader.readByte());
        assertEquals(STREAM, reader.readByte());
        assertEquals(SEQUENCE, reader.readUnsignedShort());
        assertEquals(LENGTH, reader.readVarInt());
        assertEquals(0, reader.getRemaining());
    }

    /**
     * An unreliable fragment is the tag {@code 3}, the stream, the sequence, the index, the count, the length varint.
     */
    @Test
    void testBeginUnreliableFragment()
    {
        final NetWriter writer = new NetWriter(CAPACITY);

        Entries.beginUnreliable(writer, STREAM, SEQUENCE, INDEX, COUNT, LENGTH);

        assertEquals(Entries.unreliableBytes(COUNT, LENGTH) - LENGTH, writer.getSize());
        final NetReader reader = reader(writer);
        assertEquals(Entries.UNRELIABLE_FRAGMENT, reader.readByte());
        assertEquals(STREAM, reader.readByte());
        assertEquals(SEQUENCE, reader.readUnsignedShort());
        assertEquals(INDEX, reader.readByte());
        assertEquals(COUNT, reader.readByte());
        assertEquals(LENGTH, reader.readVarInt());
        assertEquals(0, reader.getRemaining());
    }

    /**
     * The utility class has no instance.
     *
     * @throws ReflectiveOperationException If the constructor cannot be reached.
     */
    @Test
    void testNoInstance() throws ReflectiveOperationException
    {
        final Constructor<Entries> constructor = Entries.class.getDeclaredConstructor();
        constructor.setAccessible(true);

        final InvocationTargetException error = assertThrows(InvocationTargetException.class, constructor::newInstance);
        assertInstanceOf(UnsupportedOperationException.class, error.getCause());
    }
}
