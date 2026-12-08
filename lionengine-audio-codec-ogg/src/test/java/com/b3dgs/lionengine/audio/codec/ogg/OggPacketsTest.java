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
package com.b3dgs.lionengine.audio.codec.ogg;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import com.b3dgs.lionengine.audio.AudioDecodingException;
import com.jcraft.jogg.Packet;

/**
 * Test {@link OggPackets} directly on streams of hand-made pages: links, chains and every refusal of the class, reached
 * without the Vorbis decoder before it (ADR-0073, review finding Q12).
 */
final class OggPacketsTest
{
    /** Serial number of the first link. */
    private static final int SERIAL = 7;
    /** Serial number of another link. */
    private static final int OTHER = 8;
    /** Index of the version byte of a page header. */
    private static final int VERSION = 4;
    /** Bytes of a page header without its segment table. */
    private static final int HEADER = 27;

    /**
     * Returns the bytes of a text.
     *
     * @param text The text.
     * @return The bytes.
     */
    private static byte[] bytes(String text)
    {
        return text.getBytes(StandardCharsets.US_ASCII);
    }

    /**
     * Creates a reader of a stream.
     *
     * @param streams The parts of the stream.
     * @return The reader, not opened.
     */
    private static OggPackets packets(byte[]... streams)
    {
        return new OggPackets(new ByteArrayInputStream(OggPages.concat(streams)));
    }

    /**
     * Returns the text of a packet.
     *
     * @param packet The packet.
     * @return Its bytes as text.
     */
    private static String text(Packet packet)
    {
        return new String(packet.packet_base, packet.packet, packet.bytes, StandardCharsets.US_ASCII);
    }

    /**
     * Asserts that a call is refused with a message.
     *
     * @param message The expected message.
     * @param call The call.
     */
    private static void assertRefused(String message, Executable call)
    {
        final AudioDecodingException exception = assertThrows(AudioDecodingException.class, call);
        assertEquals(message, exception.getMessage());
    }

    /**
     * Test the packets of one link of two pages, then the end of the stream.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testOneLink() throws IOException
    {
        final OggPackets packets = packets(OggPages.page(OggPages.BOS, 0L, SERIAL, 0, bytes("first")),
                                           OggPages.page(OggPages.EOS, 1L, SERIAL, 1, bytes("second")));

        packets.open();

        assertEquals("first", text(packets.next()));
        assertEquals("second", text(packets.next()));
        assertNull(packets.next());
        assertFalse(packets.nextLink());
    }

    /**
     * Test a chained stream: the second link starts once the first ended.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testChain() throws IOException
    {
        final OggPackets packets = packets(OggPages.page(OggPages.BOS | OggPages.EOS, 0L, SERIAL, 0, bytes("one")),
                                           OggPages.page(OggPages.BOS | OggPages.EOS, 0L, OTHER, 0, bytes("two")));

        packets.open();
        assertEquals("one", text(packets.next()));
        assertNull(packets.next());

        assertTrue(packets.nextLink());
        assertEquals("two", text(packets.next()));
        assertNull(packets.next());
        assertFalse(packets.nextLink());
    }

    /**
     * Test an empty stream.
     */
    @Test
    void testEmpty()
    {
        final OggPackets packets = packets();

        assertRefused("Truncated OGG Vorbis data: no OGG page", packets::open);
    }

    /**
     * Test a stream shorter than a page header.
     */
    @Test
    void testShorterThanHeader()
    {
        final byte[] page = OggPages.page(OggPages.BOS, 0L, SERIAL, 0, bytes("first"));
        final OggPackets packets = packets(Arrays.copyOf(page, HEADER - 1));

        assertRefused("Truncated OGG Vorbis data: no OGG page", packets::open);
    }

    /**
     * Test bytes without the capture pattern.
     */
    @Test
    void testNoCapturePattern()
    {
        final byte[] garbage = new byte[64];
        Arrays.fill(garbage, (byte) 'x');
        final OggPackets packets = packets(garbage);

        assertRefused("Corrupted OGG Vorbis data: not an OGG page (capture pattern or checksum)", packets::open);
    }

    /**
     * Test a page whose checksum does not match its body.
     */
    @Test
    void testChecksum()
    {
        final byte[] page = OggPages.page(OggPages.BOS, 0L, SERIAL, 0, bytes("first"));
        page[page.length - 1] ^= 1;
        final OggPackets packets = packets(page);

        assertRefused("Corrupted OGG Vorbis data: not an OGG page (capture pattern or checksum)", packets::open);
    }

    /**
     * Test a first page that does not start a logical stream.
     */
    @Test
    void testFirstPageNotBeginning()
    {
        final OggPackets packets = packets(OggPages.page(OggPages.EOS, 0L, SERIAL, 0, bytes("first")));

        assertRefused("Corrupted OGG Vorbis data: page outside a logical stream", packets::open);
    }

    /**
     * Test a page of a version the logical stream refuses.
     */
    @Test
    void testPageRefused()
    {
        final byte[] page = OggPages.page(OggPages.BOS, 0L, SERIAL, 0, bytes("first"));
        page[VERSION] = 1;
        OggPages.checksum(page);
        final OggPackets packets = packets(page);

        assertRefused("Corrupted OGG Vorbis data: page refused by its logical stream", packets::open);
    }

    /**
     * Test a page of another logical stream inside a link.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testMultiplexed() throws IOException
    {
        final OggPackets packets = packets(OggPages.page(OggPages.BOS, 0L, SERIAL, 0, bytes("first")),
                                           OggPages.page(OggPages.BOS, 0L, OTHER, 0, bytes("other")));
        packets.open();
        assertEquals("first", text(packets.next()));

        assertRefused("Unsupported OGG Vorbis stream: multiplexed logical streams", packets::next);
    }

    /**
     * Test a stream that ends before the last page of its link.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testLinkUnfinished() throws IOException
    {
        final OggPackets packets = packets(OggPages.page(OggPages.BOS, 0L, SERIAL, 0, bytes("first")));
        packets.open();
        assertEquals("first", text(packets.next()));

        assertRefused("Truncated OGG Vorbis data: stream ended before its last page", packets::next);
    }

    /**
     * Test a page missing between two pages of a link.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testPageMissing() throws IOException
    {
        final OggPackets packets = packets(OggPages.page(OggPages.BOS, 0L, SERIAL, 0, bytes("first")),
                                           OggPages.page(OggPages.EOS, 2L, SERIAL, 2, bytes("third")));
        packets.open();
        assertEquals("first", text(packets.next()));

        assertRefused("Corrupted OGG Vorbis data: missing data between pages", packets::next);
    }

    /**
     * Test the start of a page after the last link.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testLastPageIncomplete() throws IOException
    {
        final byte[] next = OggPages.page(OggPages.BOS | OggPages.EOS, 0L, OTHER, 0, bytes("two"));
        final OggPackets packets = packets(OggPages.page(OggPages.BOS | OggPages.EOS, 0L, SERIAL, 0, bytes("one")),
                                           Arrays.copyOf(next, HEADER - 2));
        packets.open();
        assertEquals("one", text(packets.next()));
        assertNull(packets.next());

        assertRefused("Truncated OGG Vorbis data: last page incomplete", packets::nextLink);
    }

    /**
     * Test a page after the last link that does not start a new one.
     *
     * @throws IOException If reading fails.
     */
    @Test
    void testPageAfterLastLink() throws IOException
    {
        final OggPackets packets = packets(OggPages.page(OggPages.BOS | OggPages.EOS, 0L, SERIAL, 0, bytes("one")),
                                           OggPages.page(OggPages.EOS, 0L, OTHER, 0, bytes("two")));
        packets.open();
        assertEquals("one", text(packets.next()));
        assertNull(packets.next());

        assertRefused("Corrupted OGG Vorbis data: page outside a logical stream", packets::nextLink);
    }
}
