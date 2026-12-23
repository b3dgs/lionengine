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

import java.security.GeneralSecurityException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Cookies of the challenges of a server: the proof that the sender of a connect request receives what is sent to its
 * address, checked without keeping anything about the requests (REQ-NET-014, ADR-0474).
 *
 * <p>
 * A cookie is the first 64 bits of the HMAC-SHA256, under a secret of 256 bits, of the address of the client (the bytes
 * of its host, its port), of the nonce of its request and of the number of the period of
 * {@value Protocol#COOKIE_PERIOD} s the challenge was sent in. Without the secret, drawn by each server and never sent,
 * a cookie is guessed with one chance in 2<sup>64</sup>, as a session token is. It is accepted during its period and
 * the next one, for the same address and nonce only; a request with an expired cookie is challenged again.
 * </p>
 *
 * <p>
 * {@code HmacSHA256} is an algorithm that every Java platform and every Android version provide. Runtime thread; not
 * thread-safe.
 * </p>
 */
final class JoinCookies
{
    /** Name of the algorithm. */
    private static final String ALGORITHM = "HmacSHA256";
    /** Values of 64 bits of the secret. */
    private static final int SECRET_LONGS = 4;
    /** Longest message: an IPv6 host, a port, a nonce and a period. */
    private static final int MESSAGE_BYTES = 16 + NetWriter.INT_BYTES + 2 * NetWriter.LONG_BYTES;
    /** Period of the cookies, in nanoseconds. */
    private static final long PERIOD = Protocol.nanos(Protocol.COOKIE_PERIOD);

    /**
     * Creates the authenticator of a secret.
     *
     * @param secret The secret.
     * @return The authenticator.
     * @throws IllegalStateException If the platform lacks the algorithm, which it must provide.
     */
    private static Mac createMac(NetWriter secret)
    {
        try
        {
            final Mac created = Mac.getInstance(ALGORITHM);
            created.init(new SecretKeySpec(secret.getBuffer(), 0, secret.getSize(), ALGORITHM));
            return created;
        }
        catch (final GeneralSecurityException exception)
        {
            throw new IllegalStateException("Platform without " + ALGORITHM, exception);
        }
    }

    /** Message authenticated, reused. */
    private final NetWriter message = new NetWriter(MESSAGE_BYTES);
    /** Authenticator, holding the secret. */
    private final Mac mac;

    /**
     * Creates the cookies of a server, with a secret of their own.
     *
     * @param tokens The source the secret is drawn from.
     */
    JoinCookies(TokenSource tokens)
    {
        final NetWriter secret = new NetWriter(SECRET_LONGS * NetWriter.LONG_BYTES);
        for (int i = 0; i < SECRET_LONGS; i++)
        {
            secret.writeLong(tokens.nextLong());
        }
        mac = createMac(secret);
    }

    /**
     * Returns the cookie of a request, the same one during a period.
     *
     * @param sender The address the request came from.
     * @param nonce The nonce of the request.
     * @param now The current time, in nanoseconds.
     * @return The cookie.
     */
    long create(NetAddress sender, long nonce, long now)
    {
        return compute(sender, nonce, Math.floorDiv(now, PERIOD));
    }

    /**
     * Checks the cookie of a request.
     *
     * @param cookie The cookie the request carries, {@code 0} for none.
     * @param sender The address the request came from.
     * @param nonce The nonce of the request.
     * @param now The current time, in nanoseconds.
     * @return {@code true} if this server gave it for this address and nonce during the current period or the previous
     *         one.
     */
    boolean isValid(long cookie, NetAddress sender, long nonce, long now)
    {
        final long period = Math.floorDiv(now, PERIOD);
        return cookie == compute(sender, nonce, period) || cookie == compute(sender, nonce, period - 1L);
    }

    /**
     * Computes the cookie of a period.
     *
     * @param sender The address of the client.
     * @param nonce The nonce of the request.
     * @param period The number of the period.
     * @return The cookie.
     */
    private long compute(NetAddress sender, long nonce, long period)
    {
        final byte[] host = sender.getSocketAddress().getAddress().getAddress();
        message.clear();
        message.writeBytes(host, 0, host.length);
        message.writeInt(sender.getPort());
        message.writeLong(nonce);
        message.writeLong(period);
        mac.update(message.getBuffer(), 0, message.getSize());
        return PacketCodec.getLong(mac.doFinal(), 0);
    }
}
