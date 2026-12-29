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
package com.b3dgs.lionengine.network.secure;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.network.NetAddress;

/**
 * Test {@link HostKey}, {@link Fingerprints} and {@link HostVerifier} (REQ-NET-022, ADR-0613).
 */
final class HostKeyTest
{
    /** Address of a server. */
    private static final NetAddress SERVER = NetAddress.parse("192.0.2.1", 19880);

    /**
     * A key saved and read back is the same; two keys differ.
     */
    @Test
    void testSaved()
    {
        final HostKey key = HostKey.generate();
        final HostKey back = HostKey.decode(key.encode());

        assertEquals(key.getFingerprint(), back.getFingerprint());
        assertArrayEquals(key.encode(), back.encode());
        assertNotEquals(key.getFingerprint(), HostKey.generate().getFingerprint());
        assertTrue(key.getFingerprint().matches("([0-9A-F]{4}-){7}[0-9A-F]{4}"), key::getFingerprint);
    }

    /**
     * Bytes that are no key are refused: missing, cut, of another format, damaged, or the parts of two keys.
     */
    @Test
    void testDamaged()
    {
        final byte[] data = HostKey.generate().encode();
        final byte[] cut = Arrays.copyOf(data, data.length - 40);
        final byte[] small = Arrays.copyOf(data, 1 + Curve.PUBLIC_BYTES);
        final byte[] format = data.clone();
        format[0]++;
        final byte[] mixed = HostKey.generate().encode();
        System.arraycopy(data, 0, mixed, 0, 1 + Curve.PUBLIC_BYTES);

        for (final byte[] wrong : new byte[][]
        {
            null, new byte[0], small, cut, format, mixed
        })
        {
            assertThrows(IllegalArgumentException.class, () -> HostKey.decode(wrong));
        }
    }

    /**
     * A verifier of known hosts trusts their fingerprints only, however they are typed.
     */
    @Test
    void testTrusting()
    {
        final String known = HostKey.generate().getFingerprint();
        final String typed = " " + known.toLowerCase(Locale.ROOT).replace('-', ' ') + "\n";
        final HostVerifier verifier = HostVerifier.trusting(HostKey.generate().getFingerprint(), typed);

        assertTrue(verifier.isTrusted(SERVER, known));
        assertFalse(verifier.isTrusted(SERVER, HostKey.generate().getFingerprint()));
        assertFalse(HostVerifier.trusting().isTrusted(SERVER, known));
    }

    /**
     * A text that is no fingerprint is refused, instead of trusting nobody.
     *
     * @param text The text.
     */
    @ParameterizedTest
    @NullSource
    @ValueSource(strings =
    {
        "", "1234", "0000-0000-0000-0000-0000-0000-0000-000G", "0000-0000-0000-0000-0000-0000-0000-00000"
    })
    void testNoFingerprint(String text)
    {
        assertThrows(IllegalArgumentException.class, () -> HostVerifier.trusting(text));
    }

    /**
     * The digits of another alphabet are refused.
     */
    @Test
    void testForeignDigits()
    {
        final String text = String.valueOf((char) 0xFF11).repeat(32);

        assertThrows(IllegalArgumentException.class, () -> HostVerifier.trusting(text));
    }
}
