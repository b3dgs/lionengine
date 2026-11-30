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

import java.util.List;

/**
 * Argument and state checks shared by the transports, and the closing of the transports of a session (REQ-NET-002,
 * ADR-0039 section 1, ADR-0101, ADR-0108).
 */
final class TransportChecks
{
    /** Error message of an invalid local port. */
    private static final String ERROR_PORT = "Port neither 0 nor in [1024, 65535]: ";
    /** Error message of an invalid maximum payload. */
    private static final String ERROR_PAYLOAD = "Maximum payload out of [512, 1472]: ";
    /** Error message of a missing datagram. */
    private static final String ERROR_DATAGRAM = "Missing datagram";
    /** Error message of a missing or invalid destination. */
    private static final String ERROR_TARGET = "Missing destination, or port 0: ";
    /** Error message of a datagram larger than the maximum payload. */
    private static final String ERROR_SIZE = "Datagram larger than the maximum payload: ";
    /** Error message of a missing or small reader. */
    private static final String ERROR_READER = "Missing reader, or capacity below the maximum payload: ";
    /** Error message of a closed transport. */
    private static final String ERROR_CLOSED = "Transport closed";

    /**
     * Checks a local port to bind.
     *
     * @param port The port.
     * @throws IllegalArgumentException If neither {@link UdpTransport#EPHEMERAL_PORT} nor in
     *             {@code [UdpTransport.LOWEST_PORT, UdpTransport.HIGHEST_PORT]}.
     */
    static void checkPort(int port)
    {
        if (port != UdpTransport.EPHEMERAL_PORT
            && (port < UdpTransport.LOWEST_PORT || port > UdpTransport.HIGHEST_PORT))
        {
            throw new IllegalArgumentException(ERROR_PORT + port);
        }
    }

    /**
     * Checks a maximum payload.
     *
     * @param maxPayload The maximum payload, in bytes.
     * @throws IllegalArgumentException If out of
     *             {@code [UdpTransport.LOWEST_MAX_PAYLOAD, UdpTransport.HIGHEST_MAX_PAYLOAD]}.
     */
    static void checkMaxPayload(int maxPayload)
    {
        if (maxPayload < UdpTransport.LOWEST_MAX_PAYLOAD || maxPayload > UdpTransport.HIGHEST_MAX_PAYLOAD)
        {
            throw new IllegalArgumentException(ERROR_PAYLOAD + maxPayload);
        }
    }

    /**
     * Checks the arguments and state of a send.
     *
     * @param datagram The datagram.
     * @param target The destination.
     * @param maxPayload The maximum payload of the transport.
     * @param closed {@code true} if the transport is closed.
     * @throws IllegalArgumentException If an argument is {@code null}, the target port is {@code 0}, or the datagram is
     *             larger than {@code maxPayload}.
     * @throws IllegalStateException If the transport is closed.
     */
    static void checkSend(NetWriter datagram, NetAddress target, int maxPayload, boolean closed)
    {
        if (datagram == null)
        {
            throw new IllegalArgumentException(ERROR_DATAGRAM);
        }
        if (target == null || target.getPort() == UdpTransport.EPHEMERAL_PORT)
        {
            throw new IllegalArgumentException(ERROR_TARGET + target);
        }
        if (datagram.getSize() > maxPayload)
        {
            throw new IllegalArgumentException(ERROR_SIZE + datagram.getSize());
        }
        checkOpen(closed);
    }

    /**
     * Checks the arguments and state of a poll.
     *
     * @param into The reader.
     * @param maxPayload The maximum payload of the transport.
     * @param closed {@code true} if the transport is closed.
     * @throws IllegalArgumentException If {@code into} is {@code null} or smaller than {@code maxPayload}.
     * @throws IllegalStateException If the transport is closed.
     */
    static void checkPoll(NetReader into, int maxPayload, boolean closed)
    {
        if (into == null || into.getCapacity() < maxPayload)
        {
            throw new IllegalArgumentException(ERROR_READER + maxPayload);
        }
        checkOpen(closed);
    }

    /**
     * Checks that a transport is open.
     *
     * @param closed {@code true} if the transport is closed.
     * @throws IllegalStateException If the transport is closed.
     */
    private static void checkOpen(boolean closed)
    {
        if (closed)
        {
            throw new IllegalStateException(ERROR_CLOSED);
        }
    }

    /**
     * Closes every transport of a session, keeping the first failure.
     *
     * @param transports The transports.
     * @throws NetworkException If a transport cannot be closed; every transport is closed all the same, the first
     *             failure thrown with the others suppressed.
     */
    static void closeAll(List<Transport> transports)
    {
        NetworkException failure = null;
        for (int i = 0; i < transports.size(); i++)
        {
            try
            {
                transports.get(i).close();
            }
            catch (final NetworkException exception)
            {
                if (failure == null)
                {
                    failure = exception;
                }
                else
                {
                    failure.addSuppressed(exception);
                }
            }
        }
        if (failure != null)
        {
            throw failure;
        }
    }

    /**
     * Private constructor.
     */
    private TransportChecks()
    {
        throw new UnsupportedOperationException();
    }
}
