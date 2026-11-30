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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Test {@link UnreliableReceiver} and {@link PartialMessage}: the newest-wins rule of each stream with wrap-around,
 * the partial messages (at most 4, the oldest replaced, expired 1 s after their first fragment) and their assembly
 * (REQ-NET-004, ADR-0039 section 3).
 */
final class UnreliableReceiverTest
{
    /** Length of a fragment in the tests. */
    private static final int SIZE = 8;
    /** Length of the last fragment in the tests. */
    private static final int LAST = 3;
    /** Time of the first fragment, in nanoseconds. */
    private static final long START = 7_000_000_000L;
    /** Lifetime of a partial message, in nanoseconds. */
    private static final long LIFETIME = 1_000_000_000L;
    /** Stream of the tests. */
    private static final int STREAM = 4;

    /**
     * Returns a message.
     *
     * @param length The length.
     * @param seed The value of its first byte, the next ones following.
     * @return The message.
     */
    private static byte[] message(int length, int seed)
    {
        final byte[] message = new byte[length];
        for (int i = 0; i < length; i++)
        {
            message[i] = (byte) (seed + i);
        }
        return message;
    }

    /**
     * Puts every fragment of a message of 2 fragments in a partial.
     *
     * @param partial The partial.
     */
    private static void complete(PartialMessage partial)
    {
        partial.put(0, message(SIZE, 1), 0, SIZE);
        partial.put(1, message(LAST, 1), 0, LAST);
    }

    /**
     * Nothing is delivered at first: any sequence is wanted.
     *
     * @param sequence The sequence.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0", "1", "32768", "65535"
    })
    void testWantedFirst(int sequence)
    {
        assertTrue(new UnreliableReceiver().isWanted(STREAM, sequence));
    }

    /**
     * Once a sequence is delivered, only a newer one is wanted, with wrap-around.
     *
     * @param delivered The sequence delivered.
     * @param sequence The sequence tested.
     * @param wanted The expected result.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "10, 10, false", "10, 11, true", "10, 9, false", "10, 32777, true", "10, 32778, false", "10, 65535, false",
        "65535, 0, true", "65535, 65535, false", "65535, 65534, false", "0, 65535, false", "0, 1, true"
    })
    void testWantedNewest(int delivered, int sequence, boolean wanted)
    {
        final UnreliableReceiver receiver = new UnreliableReceiver();
        receiver.delivered(STREAM, delivered);

        assertEquals(Boolean.valueOf(wanted), Boolean.valueOf(receiver.isWanted(STREAM, sequence)));
    }

    /**
     * The streams are independent, and a reset forgets what was delivered.
     */
    @Test
    void testStreamsAndReset()
    {
        final UnreliableReceiver receiver = new UnreliableReceiver();
        receiver.delivered(STREAM, 10);

        assertTrue(receiver.isWanted(STREAM + 1, 10));
        assertFalse(receiver.isWanted(STREAM, 10));

        receiver.reset();

        assertTrue(receiver.isWanted(STREAM, 10));
    }

    /**
     * A partial is started on the first fragment, found again by its stream and sequence, and complete with every
     * fragment, in any order.
     */
    @Test
    void testAssembly()
    {
        final UnreliableReceiver receiver = new UnreliableReceiver();
        final byte[] first = message(SIZE, 1);
        final byte[] last = message(LAST, 50);

        final PartialMessage partial = receiver.find(STREAM, 5, 2, SIZE, START);

        assertNotNull(partial);
        assertTrue(partial.isUsed());
        assertFalse(partial.isComplete());
        assertEquals(STREAM, partial.getStream());
        assertEquals(5, partial.getSequence());
        assertEquals(2, partial.getCount());
        assertEquals(START, partial.getStart());
        partial.put(1, last, 0, LAST);

        final PartialMessage found = receiver.find(STREAM, 5, 2, SIZE, START + 1L);

        assertSame(partial, found);
        assertFalse(found.isComplete());
        found.put(0, first, 0, SIZE);
        assertTrue(found.isComplete());
        assertEquals(SIZE + LAST, found.getLength());
        final byte[] expected = new byte[SIZE + LAST];
        System.arraycopy(first, 0, expected, 0, SIZE);
        System.arraycopy(last, 0, expected, SIZE, LAST);
        assertArrayEquals(expected, Arrays.copyOf(found.getData(), found.getLength()));
    }

    /**
     * A fragment copied from a packet takes the bytes at the offset, once per index.
     */
    @Test
    void testPutOnce()
    {
        final PartialMessage partial = new PartialMessage();
        partial.start(STREAM, 1, 2, SIZE, START);

        partial.put(0, message(SIZE + 2, 1), 2, SIZE);
        partial.put(0, message(SIZE, 100), 0, SIZE);

        assertFalse(partial.isComplete());
        partial.put(1, message(LAST, 9), 0, LAST);
        assertTrue(partial.isComplete());
        assertEquals(SIZE + LAST, partial.getLength());
        assertArrayEquals(Arrays.copyOfRange(message(SIZE + 2, 1), 2, SIZE + 2),
                          Arrays.copyOf(partial.getData(), SIZE));
    }

    /**
     * A cleared partial is not used, not complete, not expired and matches nothing; started again it keeps its buffer
     * when it is large enough, and grows it otherwise.
     */
    @Test
    void testPartialLifecycle()
    {
        final PartialMessage partial = new PartialMessage();
        partial.start(STREAM, 1, 2, SIZE, START);
        complete(partial);
        final byte[] data = partial.getData();

        assertTrue(partial.matches(STREAM, 1));
        assertFalse(partial.matches(STREAM, 2));
        assertFalse(partial.matches(STREAM + 1, 1));
        assertFalse(partial.isExpired(START + LIFETIME - 1L, LIFETIME));
        assertTrue(partial.isExpired(START + LIFETIME, LIFETIME));

        partial.clear();

        assertFalse(partial.isUsed());
        assertFalse(partial.isComplete());
        assertFalse(partial.isExpired(START + LIFETIME, LIFETIME));
        assertFalse(partial.matches(STREAM, 1));

        partial.start(STREAM, 2, 2, SIZE - 1, START);

        assertSame(data, partial.getData());
        assertFalse(partial.isComplete());

        partial.start(STREAM, 2, 2, SIZE * 2, START);

        assertNotSame(data, partial.getData());
        assertTrue(partial.getData().length >= SIZE * 4);
    }

    /**
     * A fragment with another count than the partial of the same message is refused.
     */
    @Test
    void testCountMismatch()
    {
        final UnreliableReceiver receiver = new UnreliableReceiver();
        final PartialMessage partial = receiver.find(STREAM, 5, 2, SIZE, START);

        assertNull(receiver.find(STREAM, 5, 3, SIZE, START));
        assertSame(partial, receiver.find(STREAM, 5, 2, SIZE, START));
    }

    /**
     * A partial expires 1 s after its first fragment: a later fragment starts a new one.
     */
    @Test
    void testExpiry()
    {
        final UnreliableReceiver receiver = new UnreliableReceiver();
        final PartialMessage partial = receiver.find(STREAM, 5, 2, SIZE, START);
        complete(partial);

        assertSame(partial, receiver.find(STREAM, 5, 2, SIZE, START + LIFETIME - 1L));
        assertTrue(partial.isComplete());

        final PartialMessage renewed = receiver.find(STREAM, 5, 2, SIZE, START + LIFETIME);

        assertNotNull(renewed);
        assertFalse(renewed.isComplete());
        assertEquals(START + LIFETIME, renewed.getStart());
    }

    /**
     * A partial expired is cleared when another message is searched, and its place is taken; the others stay.
     */
    @Test
    void testExpiryOfOther()
    {
        final UnreliableReceiver receiver = new UnreliableReceiver();
        final PartialMessage old = receiver.find(STREAM, 1, 2, SIZE, START);
        final PartialMessage other = receiver.find(STREAM, 2, 2, SIZE, START + 10L);

        final PartialMessage third = receiver.find(STREAM, 3, 2, SIZE, START + LIFETIME);

        assertSame(old, third);
        assertEquals(3, third.getSequence());
        assertTrue(other.isUsed());
        assertEquals(2, other.getSequence());
    }

    /**
     * At most 4 partials are kept: a fifth message replaces the oldest, then the next oldest, and the others stay.
     */
    @Test
    void testOldestReplaced()
    {
        final UnreliableReceiver receiver = new UnreliableReceiver();
        final PartialMessage[] partials = new PartialMessage[Protocol.PARTIALS];
        for (int i = 0; i < Protocol.PARTIALS; i++)
        {
            partials[i] = receiver.find(STREAM, i, 2, SIZE, START + i);
            complete(partials[i]);
        }

        final PartialMessage fifth = receiver.find(STREAM, Protocol.PARTIALS, 2, SIZE, START + Protocol.PARTIALS);

        assertSame(partials[0], fifth);
        assertEquals(Protocol.PARTIALS, fifth.getSequence());
        assertFalse(fifth.isComplete());
        complete(fifth);

        final long now = START + Protocol.PARTIALS + 1;
        final PartialMessage sixth = receiver.find(STREAM, Protocol.PARTIALS + 1, 2, SIZE, now);

        assertSame(partials[1], sixth);
        for (int i = 2; i < Protocol.PARTIALS; i++)
        {
            assertSame(partials[i], receiver.find(STREAM, i, 2, SIZE, now));
            assertTrue(partials[i].isComplete());
        }
        assertSame(fifth, receiver.find(STREAM, Protocol.PARTIALS, 2, SIZE, now));
        assertTrue(fifth.isComplete());
    }

    /**
     * A message delivered drops the partials of its stream that are not newer, and only those.
     */
    @Test
    void testDeliveredDropsOlder()
    {
        final UnreliableReceiver receiver = new UnreliableReceiver();
        final PartialMessage older = receiver.find(STREAM, 4, 2, SIZE, START);
        final PartialMessage same = receiver.find(STREAM, 5, 2, SIZE, START);
        final PartialMessage newer = receiver.find(STREAM, 6, 2, SIZE, START);
        final PartialMessage other = receiver.find(STREAM + 1, 4, 2, SIZE, START);

        receiver.delivered(STREAM, 5);

        assertFalse(older.isUsed());
        assertFalse(same.isUsed());
        assertTrue(newer.isUsed());
        assertTrue(other.isUsed());
        assertFalse(receiver.isWanted(STREAM, 5));
        assertTrue(receiver.isWanted(STREAM, 6));
    }

    /**
     * A reset clears every partial.
     */
    @Test
    void testReset()
    {
        final UnreliableReceiver receiver = new UnreliableReceiver();
        final PartialMessage partial = receiver.find(STREAM, 4, 2, SIZE, START);
        complete(partial);

        receiver.reset();

        assertFalse(partial.isUsed());
        assertFalse(partial.isComplete());
    }
}
