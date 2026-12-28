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
package com.b3dgs.lionengine.classlib.web.javax.crypto;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.security.GeneralSecurityException;
import java.security.NoSuchAlgorithmException;
import java.util.Random;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.classlib.web.javax.crypto.spec.TSecretKeySpec;

/**
 * Test the HmacSHA256 code of the web against the one of the JDK (ADR-0554).
 */
final class TMacTest
{
    /** Algorithm. */
    private static final String ALGORITHM = "HmacSHA256";

    /**
     * Keys shorter and longer than a block, several codes with the same object.
     *
     * @throws GeneralSecurityException Never.
     */
    @Test
    void testSameAsJdk() throws GeneralSecurityException
    {
        final Mac expected = Mac.getInstance(ALGORITHM);
        final TMac mac = TMac.getInstance(ALGORITHM);
        final Random random = new Random(1L);
        for (int length = 1; length < 150; length++)
        {
            final byte[] data = new byte[length + 2];
            random.nextBytes(data);
            expected.init(new SecretKeySpec(data, 1, length, ALGORITHM));
            mac.init(new TSecretKeySpec(data, 1, length, ALGORITHM));
            for (int i = 0; i < 2; i++)
            {
                expected.update(data, 1, length);
                mac.update(data, 1, length);
                assertArrayEquals(expected.doFinal(), mac.doFinal());
            }
        }
    }

    /**
     * Another algorithm is refused, and a code needs a key.
     *
     * @throws NoSuchAlgorithmException Never.
     */
    @Test
    void testRefused() throws NoSuchAlgorithmException
    {
        assertThrows(NoSuchAlgorithmException.class, () -> TMac.getInstance("HmacMD5"));
        final TMac mac = TMac.getInstance(ALGORITHM);
        assertThrows(IllegalStateException.class, mac::doFinal);
        assertThrows(IllegalStateException.class, () -> mac.update(new byte[1], 0, 1));
    }
}
