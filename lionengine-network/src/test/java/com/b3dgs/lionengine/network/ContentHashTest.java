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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

/**
 * Test {@link ContentHash} against published values of the 32-bit FNV-1a hash (ADR-0474).
 */
final class ContentHashTest
{
    /** Published hash of no byte. */
    private static final int HASH_EMPTY = 0x811C_9DC5;
    /** Published hash of the byte {@code 'a'}. */
    private static final int HASH_A = 0xE40C_292C;
    /** Published hash of the bytes {@code "foobar"}. */
    private static final int HASH_FOOBAR = 0xBF9C_F968;

    /**
     * Hashes the ASCII bytes of a text one by one.
     *
     * @param text The text.
     * @return The hash.
     */
    private static ContentHash bytes(String text)
    {
        final ContentHash hash = new ContentHash();
        for (final byte value : text.getBytes(StandardCharsets.US_ASCII))
        {
            hash.addByte(value);
        }
        return hash;
    }

    /**
     * The bytes give the published values; only the low 8 bits of a byte count.
     */
    @Test
    void testPublishedValues()
    {
        assertEquals(HASH_EMPTY, new ContentHash().get());
        assertEquals(HASH_A, bytes("a").get());
        assertEquals(HASH_FOOBAR, bytes("foobar").get());

        final ContentHash wide = new ContentHash();
        wide.addByte('a' + 0x100);
        assertEquals(HASH_A, wide.get());
    }

    /**
     * An integer is its 4 bytes, the highest first.
     */
    @Test
    void testInt()
    {
        final ContentHash value = new ContentHash();
        value.addInt(0x666F_6F62);
        value.addByte('a');
        value.addByte('r');

        assertEquals(HASH_FOOBAR, value.get());
    }

    /**
     * A text is its UTF-8 bytes then a zero, so that the limit between two texts counts.
     */
    @Test
    void testText()
    {
        final ContentHash text = new ContentHash();
        text.addText("foobar");
        final ContentHash expected = bytes("foobar");
        expected.addByte(0);
        assertEquals(expected.get(), text.get());

        final ContentHash first = new ContentHash();
        first.addText("ab");
        first.addText("c");
        final ContentHash second = new ContentHash();
        second.addText("a");
        second.addText("bc");
        assertNotEquals(first.get(), second.get());
    }

    /**
     * A missing text is refused.
     */
    @Test
    void testMissingText()
    {
        final ContentHash hash = new ContentHash();

        assertThrows(IllegalArgumentException.class, () -> hash.addText(null));
    }
}
