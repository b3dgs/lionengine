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
package com.b3dgs.lionengine.tilemap;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests of {@link Base64Decoder}, against {@code java.util.Base64} on the JVM (ADR-0032, ADR-0088).
 */
final class Base64DecoderTest
{
    /**
     * Creates the test.
     */
    Base64DecoderTest()
    {
        super();
    }

    /**
     * The vectors of RFC 4648, section 10.
     *
     * @param text The decoded text.
     * @param encoded The base64 text.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "'', ''", "f, Zg==", "fo, Zm8=", "foo, Zm9v", "foob, Zm9vYg==", "fooba, Zm9vYmE=", "foobar, Zm9vYmFy"
    })
    void testVectors(String text, String encoded)
    {
        assertArrayEquals(TiledJson.utf8(text), Base64Decoder.decode(encoded));
    }

    /**
     * Fixed bytes of every length up to 64, and every byte value, decode as {@code java.util.Base64} encodes them.
     */
    @Test
    void testEveryLength()
    {
        for (int length = 0; length <= 64; length++)
        {
            final byte[] bytes = new byte[length];
            for (int i = 0; i < length; i++)
            {
                bytes[i] = (byte) (i * 37 + length * 11);
            }
            assertArrayEquals(bytes, Base64Decoder.decode(Base64.getEncoder().encodeToString(bytes)));
        }
        final byte[] all = new byte[256];
        for (int i = 0; i < all.length; i++)
        {
            all[i] = (byte) i;
        }
        assertArrayEquals(all, Base64Decoder.decode(Base64.getEncoder().encodeToString(all)));
    }

    /**
     * Invalid texts are refused with the reason: a length that is not a multiple of 4, a character outside the
     * standard alphabet (URL alphabet, white space, non-ASCII), padding before the last group or three padding
     * characters.
     *
     * @param text The text.
     * @param message The message.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value =
    {
        "A|length not a multiple of 4: 1", "AAAAAA|length not a multiple of 4: 6", "AA-A|invalid character at 2",
        "AA_A|invalid character at 2", "AA A|invalid character at 2", "AAéA|invalid character at 2",
        "AA=AAAAA|invalid character at 2", "A===|invalid character at 1", "====|invalid character at 0",
        "AB=C|invalid character at 2"
    })
    void testInvalid(String text, String message)
    {
        final IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                                () -> Base64Decoder.decode(text));

        assertEquals(message, exception.getMessage());
    }
}
