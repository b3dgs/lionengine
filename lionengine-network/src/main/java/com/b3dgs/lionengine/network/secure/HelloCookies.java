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

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;

import com.b3dgs.lionengine.network.NetAddress;

/**
 * Cookies a client sends back to prove that it receives at its address, before the server computes or keeps anything
 * for it. The server keeps a secret only: a cookie is the keyed hash of the address, of the session and of the period.
 */
final class HelloCookies
{
    /** Duration of a period, in nanoseconds: a cookie is valid for one to two of them. */
    private static final long PERIOD = 5_000_000_000L;

    /** Secret of the server. */
    private final byte[] secret = new byte[Primitives.HASH_BYTES];

    /**
     * Creates the cookies of a server.
     *
     * @param random The source of the secret.
     */
    HelloCookies(SecureRandom random)
    {
        random.nextBytes(secret);
    }

    /**
     * Creates a cookie.
     *
     * @param sender The address.
     * @param nonce The number of the session.
     * @param now The current time, in nanoseconds.
     * @return The cookie.
     */
    long create(NetAddress sender, long nonce, long now)
    {
        return compute(sender, nonce, Math.floorDiv(now, PERIOD));
    }

    /**
     * Checks a cookie.
     *
     * @param cookie The cookie.
     * @param sender The address.
     * @param nonce The number of the session.
     * @param now The current time, in nanoseconds.
     * @return {@code true} if created for them in this period or the one before.
     */
    boolean isValid(long cookie, NetAddress sender, long nonce, long now)
    {
        final long period = Math.floorDiv(now, PERIOD);
        return cookie == compute(sender, nonce, period) || cookie == compute(sender, nonce, period - 1L);
    }

    /**
     * Computes a cookie.
     *
     * @param sender The address.
     * @param nonce The number of the session.
     * @param period The period.
     * @return The cookie.
     */
    private long compute(NetAddress sender, long nonce, long period)
    {
        final byte[] numbers = ByteBuffer.allocate(Integer.BYTES + 2 * Long.BYTES)
                                         .putInt(sender.getPort())
                                         .putLong(nonce)
                                         .putLong(period)
                                         .array();
        final byte[] host = sender.getHost().getBytes(StandardCharsets.US_ASCII);
        return ByteBuffer.wrap(Primitives.keyedHash(secret, numbers, host)).getLong();
    }
}
