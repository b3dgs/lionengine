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
package com.b3dgs.lionengine.edit.session;

import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.StreamTransport;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;

/**
 * The ways from the editor to a game (ADR-0402): UDP on the same computer or over Wi-Fi, TCP over USB through
 * {@code adb forward tcp:19890 tcp:19890}.
 *
 * @since 11.0.0
 */
public enum SessionWay
{
    /** UDP: the same computer, or a device over Wi-Fi. */
    UDP,
    /** TCP: a device over USB, through {@code adb forward}, the editor connecting to {@code 127.0.0.1}. */
    TCP;

    /** The loopback address. */
    public static final String LOOPBACK = "127.0.0.1";
    /** Every interface. */
    public static final String EVERY_INTERFACE = "0.0.0.0";

    /**
     * Opens the transport of a game on this way.
     *
     * @param host The local address: {@link #LOOPBACK} on a computer and for TCP on a device, {@link #EVERY_INTERFACE}
     *            for UDP on a device (never {@code null}).
     * @param port The port, {@link SessionProtocol#DEFAULT_PORT} by default, or {@code 0} for one the system chooses.
     * @return The transport, open, at the default maximum payload of {@code network}.
     * @throws IllegalArgumentException If the address or the port is invalid.
     * @throws com.b3dgs.lionengine.network.NetworkException If it cannot be opened (a port taken).
     */
    public Transport openGame(String host, int port)
    {
        final NetAddress local = NetAddress.parse(host, port);
        final Transport transport;
        if (this == UDP)
        {
            transport = UdpTransport.open(local, UdpTransport.DEFAULT_MAX_PAYLOAD);
        }
        else
        {
            transport = StreamTransport.open(local, UdpTransport.DEFAULT_MAX_PAYLOAD);
        }
        return transport;
    }

    /**
     * Opens the transport of the editor on this way, on a port the system chooses: UDP on every interface, TCP on
     * {@link #LOOPBACK}.
     *
     * @return The transport, open.
     * @throws com.b3dgs.lionengine.network.NetworkException If it cannot be opened.
     */
    public Transport openEditor()
    {
        final Transport transport;
        if (this == UDP)
        {
            transport = UdpTransport.open(UdpTransport.EPHEMERAL_PORT);
        }
        else
        {
            transport = StreamTransport.open(NetAddress.parse(LOOPBACK, 0), UdpTransport.DEFAULT_MAX_PAYLOAD);
        }
        return transport;
    }
}
