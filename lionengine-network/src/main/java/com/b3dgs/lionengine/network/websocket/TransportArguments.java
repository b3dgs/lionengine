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
package com.b3dgs.lionengine.network.websocket;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.network.UdpTransport;

/**
 * Checks of the arguments of the transports over WebSocket.
 */
final class TransportArguments
{
    /**
     * Private constructor.
     */
    private TransportArguments()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Checks a local port.
     *
     * @param port The port.
     * @throws IllegalArgumentException If neither ephemeral nor in the range of a game.
     */
    static void checkPort(int port)
    {
        require(port == UdpTransport.EPHEMERAL_PORT
                || port >= UdpTransport.LOWEST_PORT && port <= UdpTransport.HIGHEST_PORT,
                "Port neither 0 nor in [1024, 65535]: ",
                port);
    }

    /**
     * Checks a maximum payload.
     *
     * @param maxPayload The maximum payload, in bytes.
     * @throws IllegalArgumentException If out of range.
     */
    static void checkMaxPayload(int maxPayload)
    {
        require(maxPayload >= UdpTransport.LOWEST_MAX_PAYLOAD && maxPayload <= UdpTransport.HIGHEST_MAX_PAYLOAD,
                "Maximum payload out of [512, 1472]: ",
                maxPayload);
    }

    /**
     * Checks a send.
     *
     * @param datagram The datagram.
     * @param target The destination.
     * @param maxPayload The maximum payload, in bytes.
     * @param closed {@code true} if the transport is closed.
     * @throws IllegalArgumentException If an argument is invalid.
     * @throws IllegalStateException If the transport is closed.
     */
    static void checkSend(NetWriter datagram, NetAddress target, int maxPayload, boolean closed)
    {
        Checks.notNull(datagram, "Datagram");
        Checks.notNull(target, "Destination");
        require(target.getPort() != 0, "Destination without port: ", target.getPort());
        require(datagram.getSize() <= maxPayload, "Datagram larger than the maximum payload: ", datagram.getSize());
        checkOpen(closed);
    }

    /**
     * Checks a poll.
     *
     * @param into The reader.
     * @param maxPayload The maximum payload, in bytes.
     * @param closed {@code true} if the transport is closed.
     * @throws IllegalArgumentException If the reader is missing or small.
     * @throws IllegalStateException If the transport is closed.
     */
    static void checkPoll(NetReader into, int maxPayload, boolean closed)
    {
        Checks.notNull(into, "Reader");
        require(into.getCapacity() >= maxPayload, "Reader smaller than the maximum payload: ", into.getCapacity());
        checkOpen(closed);
    }

    /**
     * Checks that a transport is open.
     *
     * @param closed {@code true} if closed.
     * @throws IllegalStateException If closed.
     */
    private static void checkOpen(boolean closed)
    {
        if (closed)
        {
            throw new IllegalStateException("Transport closed");
        }
    }

    /**
     * Checks a value.
     *
     * @param valid {@code true} if valid.
     * @param message What is wrong otherwise.
     * @param value The value.
     * @throws IllegalArgumentException If invalid.
     */
    private static void require(boolean valid, String message, int value)
    {
        if (!valid)
        {
            throw new IllegalArgumentException(message + value);
        }
    }
}
