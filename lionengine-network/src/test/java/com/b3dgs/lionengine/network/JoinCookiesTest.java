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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Test {@link JoinCookies}: the cookies against values computed independently, what they are bound to and their end
 * (ADR-0474).
 */
final class JoinCookiesTest
{
    /** Nonce of the requests. */
    private static final long NONCE = 0x0BAD_0000_0000_0001L;
    /** Address of the client. */
    private static final NetAddress ANN = NetAddress.parse("192.0.2.1", UdpTransport.DEFAULT_PORT);
    /** Period of the cookies, in nanoseconds. */
    private static final long PERIOD = 5_000_000_000L;

    /**
     * Creates the cookies of a secret of four consecutive values.
     *
     * @param first The first value.
     * @return The cookies.
     */
    private static JoinCookies cookies(long first)
    {
        final long[] next =
        {
            first
        };
        return new JoinCookies(() -> next[0]++);
    }

    /**
     * The cookies are those computed with the HMAC-SHA256 of Python ({@code hmac.new}), secret {@code 1, 2, 3, 4} on 8
     * bytes each: the host, the port on 4 bytes, the nonce and the period on 8 bytes, the first 8 bytes of the result.
     */
    @Test
    void testReference()
    {
        final JoinCookies cookies = cookies(1L);
        final NetAddress ipv6 = NetAddress.parse("2001:db8::1", UdpTransport.LOWEST_PORT);

        assertEquals(0x1F1F_2C6C_42A2_3381L, cookies.create(ANN, NONCE, 2L * PERIOD));
        assertEquals(0x1F1F_2C6C_42A2_3381L, cookies.create(ANN, NONCE, 3L * PERIOD - 1L));
        assertEquals(0xCEB8_FC3F_492E_BA12L, cookies.create(ipv6, NONCE, -1L));
    }

    /**
     * A cookie is worth nothing for another host, port or nonce, and for a server of another secret.
     */
    @Test
    void testBound()
    {
        final JoinCookies cookies = cookies(1L);
        final long cookie = cookies.create(ANN, NONCE, 0L);

        assertTrue(cookies.isValid(cookie, ANN, NONCE, 0L));
        assertFalse(cookies.isValid(cookie, NetAddress.parse("192.0.2.2", ANN.getPort()), NONCE, 0L));
        assertFalse(cookies.isValid(cookie, ANN.withPort(ANN.getPort() + 1), NONCE, 0L));
        assertFalse(cookies.isValid(cookie, ANN, NONCE + 1L, 0L));
        assertFalse(cookies.isValid(cookie, ANN, NONCE, -PERIOD));
        assertFalse(cookies.isValid(cookie ^ 1L, ANN, NONCE, 0L));
        assertFalse(cookies.isValid(0L, ANN, NONCE, 0L));

        final JoinCookies other = cookies(2L);
        assertNotEquals(cookie, other.create(ANN, NONCE, 0L));
        assertFalse(other.isValid(cookie, ANN, NONCE, 0L));
    }

    /**
     * A cookie is accepted during its period and the next one, then no more.
     */
    @Test
    void testExpiry()
    {
        final JoinCookies cookies = cookies(1L);
        final long early = cookies.create(ANN, NONCE, 0L);
        final long late = cookies.create(ANN, NONCE, PERIOD - 1L);

        assertEquals(early, late);
        assertTrue(cookies.isValid(early, ANN, NONCE, PERIOD));
        assertTrue(cookies.isValid(early, ANN, NONCE, 2L * PERIOD - 1L));
        assertFalse(cookies.isValid(early, ANN, NONCE, 2L * PERIOD));
    }
}
