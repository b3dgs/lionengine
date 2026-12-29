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

import java.util.Arrays;

/**
 * What a server keeps of a client: its session and the handshake that made it. A client has no key of its own in the
 * handshake, so anyone who writes from its address can ask another one: once the client used the session, no handshake
 * replaces it, and nothing meant for this client is ever encrypted for someone else.
 */
final class SecurePeer
{
    /** Session of the last handshake. */
    private SecureSession session;
    /** {@code true} once the client used the session. */
    private boolean confirmed;
    /** Key of the client in the last handshake. */
    private byte[] hello;
    /** Message that answered it. */
    private byte[] answer;
    /** Time of the last authentic datagram or handshake, in nanoseconds. */
    private long lastReceive;

    /**
     * Creates a client without session.
     */
    SecurePeer()
    {
        super();
    }

    /**
     * Keeps the session of a handshake, in the place of one the client did not use.
     *
     * @param key The key of the client.
     * @param result The session and the answer.
     */
    void offer(byte[] key, Handshake.Answer result)
    {
        session = result.session();
        hello = key;
        answer = result.message();
    }

    /**
     * Checks whether a first message is a copy of the last one, its answer being lost or late.
     *
     * @param number The number of the session.
     * @param key The key of the client.
     * @return {@code true} if so: {@link #getAnswer()} is sent again.
     */
    boolean isAnswered(long number, byte[] key)
    {
        return session != null && session.getNonce() == number && Arrays.equals(hello, key);
    }

    /**
     * Tells that the client used the session.
     */
    void confirm()
    {
        confirmed = true;
    }

    /**
     * Checks whether the client used the session.
     *
     * @return {@code true} if so: no handshake replaces it.
     */
    boolean isConfirmed()
    {
        return confirmed;
    }

    /**
     * Keeps the time of an authentic datagram.
     *
     * @param now The time, in nanoseconds.
     */
    void touch(long now)
    {
        lastReceive = now;
    }

    /**
     * Returns the time without an authentic datagram.
     *
     * @param now The current time, in nanoseconds.
     * @return The duration, in nanoseconds.
     */
    long getSilence(long now)
    {
        return now - lastReceive;
    }

    /**
     * Returns the session of the last handshake.
     *
     * @return The session.
     */
    SecureSession getSession()
    {
        return session;
    }

    /**
     * Returns the message that answered the last handshake.
     *
     * @return The message, shared.
     */
    byte[] getAnswer()
    {
        return answer;
    }
}
