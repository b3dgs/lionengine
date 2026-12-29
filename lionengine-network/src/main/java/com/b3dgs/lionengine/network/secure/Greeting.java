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

import java.security.GeneralSecurityException;
import java.security.KeyPair;

import com.b3dgs.lionengine.network.NetAddress;

/**
 * Handshake a client has under way: its key made for the occasion, its first message sent again until answered.
 */
final class Greeting
{
    /** Time between two sends of the first message, in nanoseconds. */
    private static final long RESEND = 250_000_000L;
    /** Duration after which the handshake is given up, in nanoseconds. */
    private static final long TIMEOUT = 5_000_000_000L;

    /** Keys made for this handshake. */
    private final KeyPair keys = Curve.generate();
    /** Encoded public key. */
    private final byte[] hello = Curve.encode(keys.getPublic());
    /** Number of the session. */
    private final long nonce;
    /** Time of the start, in nanoseconds. */
    private final long start;
    /** Time of the last send, in nanoseconds. */
    private long lastSend;
    /** Cookie of the server. */
    private long cookie;

    /**
     * Creates a handshake.
     *
     * @param nonce The number of the session.
     * @param now The current time, in nanoseconds.
     */
    Greeting(long nonce, long now)
    {
        this.nonce = nonce;
        start = now;
    }

    /**
     * Sends the first message.
     *
     * @param wire The datagrams.
     * @param server The server.
     * @param now The current time, in nanoseconds.
     */
    void send(Wire wire, NetAddress server, long now)
    {
        lastSend = now;
        wire.sendHello(nonce, cookie, hello, server);
    }

    /**
     * Sends the first message again when it is time.
     *
     * @param wire The datagrams.
     * @param server The server.
     * @param now The current time, in nanoseconds.
     */
    void update(Wire wire, NetAddress server, long now)
    {
        if (now - lastSend >= RESEND)
        {
            send(wire, server, now);
        }
    }

    /**
     * Checks whether the server let the handshake without answer for too long.
     *
     * @param now The current time, in nanoseconds.
     * @return {@code true} to give it up.
     */
    boolean isOver(long now)
    {
        return now - start >= TIMEOUT;
    }

    /**
     * Takes the cookie of the server.
     *
     * @param value The cookie.
     * @return {@code true} if it is another one, to send the first message again with.
     */
    boolean take(long value)
    {
        final boolean changed = cookie != value;
        cookie = value;
        return changed;
    }

    /**
     * Reads the answer of the server.
     *
     * @param answer The message.
     * @return What the server proved, or {@code null} if the message does not answer this handshake.
     */
    // Dropped, as anyone can send one: nothing to log or rethrow (S1166)
    @SuppressWarnings("java:S1166")
    Handshake.Proof finish(byte[] answer)
    {
        Handshake.Proof proof;
        try
        {
            proof = Handshake.finish(keys, nonce, answer);
        }
        catch (final GeneralSecurityException exception)
        {
            // Anyone on the way can send such a message: it is dropped, and the one of the server still awaited.
            proof = null;
        }
        return proof;
    }

    /**
     * Returns the number of the session.
     *
     * @return The number.
     */
    long getNonce()
    {
        return nonce;
    }
}
