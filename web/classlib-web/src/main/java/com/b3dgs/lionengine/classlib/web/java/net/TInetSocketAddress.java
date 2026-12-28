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
package com.b3dgs.lionengine.classlib.web.java.net;

/**
 * {@code java.net.InetSocketAddress} in the browser: an address and a port.
 *
 * @since 11.0.0
 */
public class TInetSocketAddress extends TSocketAddress
{
    /** Highest port. */
    private static final int PORT_MAX = 65_535;

    /** Address. */
    private final TInetAddress address;
    /** Port. */
    private final int port;

    /**
     * Creates the wildcard address with a port.
     *
     * @param port The port.
     * @throws IllegalArgumentException If the port is out of range.
     */
    public TInetSocketAddress(int port)
    {
        this(null, port);
    }

    /**
     * Creates the address.
     *
     * @param address The address, {@code null} for the wildcard.
     * @param port The port.
     * @throws IllegalArgumentException If the port is out of range.
     */
    public TInetSocketAddress(TInetAddress address, int port)
    {
        super();
        if (port < 0 || port > PORT_MAX)
        {
            throw new IllegalArgumentException("Port out of range: " + port);
        }
        this.address = address == null ? new TInet4Address(new byte[4]) : address;
        this.port = port;
    }

    /**
     * Returns the address.
     *
     * @return The address.
     */
    public final TInetAddress getAddress()
    {
        return address;
    }

    /**
     * Returns the port.
     *
     * @return The port.
     */
    public final int getPort()
    {
        return port;
    }

    @Override
    public final boolean equals(Object object)
    {
        return object instanceof final TInetSocketAddress other && port == other.port && address.equals(other.address);
    }

    @Override
    public final int hashCode()
    {
        return address.hashCode() + port;
    }
}
