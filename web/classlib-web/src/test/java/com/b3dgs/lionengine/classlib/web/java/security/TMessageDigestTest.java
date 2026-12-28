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
package com.b3dgs.lionengine.classlib.web.java.security;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Random;

import org.junit.jupiter.api.Test;

/**
 * Test the SHA-256 digest of the web against the one of the JDK (ADR-0545).
 */
final class TMessageDigestTest
{
    /**
     * Every length around one and two blocks, with the same object.
     *
     * @throws NoSuchAlgorithmException Never.
     */
    @Test
    void testSameAsJdk() throws NoSuchAlgorithmException
    {
        final MessageDigest expected = MessageDigest.getInstance("SHA-256");
        final TMessageDigest digest = TMessageDigest.getInstance("SHA-256");
        final Random random = new Random(1L);
        for (int length = 0; length < 200; length++)
        {
            final byte[] data = new byte[length];
            random.nextBytes(data);
            assertArrayEquals(expected.digest(data), digest.digest(data));
        }
        final byte[] part =
        {
            1, 2, 3
        };
        expected.update(part);
        digest.update(part);
        assertArrayEquals(expected.digest(part), digest.digest(part));
        assertArrayEquals(expected.digest(), digest.digest());
    }

    /**
     * Another algorithm is refused.
     */
    @Test
    void testAlgorithm()
    {
        assertThrows(NoSuchAlgorithmException.class, () -> TMessageDigest.getInstance("MD5"));
    }
}
