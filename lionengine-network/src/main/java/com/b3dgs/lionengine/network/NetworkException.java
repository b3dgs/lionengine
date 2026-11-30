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

/**
 * Failure of a network socket, or a port already bound (ADR-0039 section 1, ADR-0101).
 *
 * <p>
 * Thrown when a transport cannot be opened or bound (port in use, address not local to the machine, address family
 * not available), when its socket fails while receiving or cannot be closed, and when a {@link LoopbackNetwork} port
 * is already bound or none is left. Datagram content is never the cause: a corrupted or malformed packet is dropped
 * and counted, and a datagram the system refuses to send is counted by its transport
 * ({@link Transport#getSendFailures()}). Immutable. Not meant to be serialized: no {@code serialVersionUID} is
 * declared (Sonar S4926).
 * </p>
 *
 * @since 11.0.0
 */
@SuppressWarnings("serial")
public final class NetworkException extends RuntimeException
{
    /**
     * Creates the exception.
     *
     * @param message The description of the failure, naming the address or port.
     */
    public NetworkException(String message)
    {
        super(message);
    }

    /**
     * Creates the exception with its cause.
     *
     * @param message The description of the failure, naming the address or port.
     * @param cause The underlying failure, usually an I/O error of the socket.
     */
    public NetworkException(String message, Throwable cause)
    {
        super(message, cause);
    }
}
