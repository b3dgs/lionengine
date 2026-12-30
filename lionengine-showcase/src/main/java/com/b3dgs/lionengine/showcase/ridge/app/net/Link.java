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
package com.b3dgs.lionengine.showcase.ridge.app.net;

import com.b3dgs.lionengine.network.NetworkException;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;

/**
 * Opens the transports of a match over the network: the one place that names their kind, UDP on the local network. The
 * tests give a network in memory.
 *
 * @since 11.0.0
 */
public interface Link
{
    /** The local network, over UDP. */
    Link LOCAL = new Link()
    {
        @Override
        public Transport openHost()
        {
            return UdpTransport.open(UdpTransport.DEFAULT_PORT);
        }

        @Override
        public Transport openGuest()
        {
            return UdpTransport.open(UdpTransport.EPHEMERAL_PORT);
        }

        @Override
        public Transport openSearch()
        {
            return UdpTransport.openBroadcast();
        }
    };

    /**
     * Opens the transport where a host waits for its opponent.
     *
     * @return The transport.
     * @throws NetworkException If it cannot be opened.
     */
    Transport openHost();

    /**
     * Opens the transport of a machine that joins a host.
     *
     * @return The transport.
     * @throws NetworkException If it cannot be opened.
     */
    Transport openGuest();

    /**
     * Opens the transport that looks for the hosts.
     *
     * @return The transport.
     * @throws NetworkException If it cannot be opened.
     */
    Transport openSearch();

    /**
     * Returns the code both machines of the last match opened show, the same on both unless someone stands between
     * them.
     *
     * @return The code, empty while it is not known, or when the match is not encrypted.
     */
    default String getCode()
    {
        return "";
    }
}
