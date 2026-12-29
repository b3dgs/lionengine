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
package com.b3dgs.lionengine.showcase.bog.app;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;

import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;
import com.b3dgs.lionengine.network.websocket.WebSockets;

/**
 * Where the transports of network play come from (ADR-0288): the UDP sockets of the machine in the game
 * ({@link #udp(Log)}), a loopback network with conditions in the tests. Opened on the runtime thread when a player
 * hosts, joins or searches, owned by the session or the search that opened them.
 */
interface Lan
{
    /** The address shown when the machine has no other: the loopback. */
    String LOOPBACK = "127.0.0.1";

    /** The message logged when the interfaces of the machine cannot be listed. */
    String NO_ADDRESSES = "The network interfaces could not be listed; the loopback is shown";

    /**
     * Returns the UDP sockets of the machine.
     *
     * @param log The log of the game, told when the interfaces cannot be listed.
     * @return The transports.
     */
    static Lan udp(Log log)
    {
        return new Lan()
        {
            @Override
            public Transport open(int port)
            {
                return UdpTransport.open(port);
            }

            @Override
            public Transport openBroadcast()
            {
                return UdpTransport.openBroadcast();
            }

            @Override
            public List<String> getAddresses()
            {
                return Lan.findAddresses(log);
            }
        };
    }

    /**
     * Returns the connections of a web page (ADR-0580).
     *
     * @param sockets The connections of the page.
     * @param link The address of the host the page was opened with, empty for none.
     * @param secure {@code true} for a page read over {@code https://}.
     * @param time The time.
     * @return The transports.
     */
    static Lan page(WebSockets sockets, String link, boolean secure, Clock time)
    {
        return new WebLan(sockets, link, secure, time);
    }

    /**
     * Returns the IPv4 addresses of the interfaces of the machine that are up, the loopback left out; the loopback
     * alone when none is found or the system refuses to list them.
     *
     * @param log The log of the game, told when the system refuses to list the interfaces.
     * @return The addresses, as text.
     */
    static List<String> findAddresses(Log log)
    {
        final List<String> found = new ArrayList<>();
        try
        {
            final Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces != null && interfaces.hasMoreElements())
            {
                addAddresses(interfaces.nextElement(), found);
            }
        }
        catch (final SocketException exception)
        {
            log.log(LogLevel.WARNING, NO_ADDRESSES, exception);
            found.clear();
        }
        if (found.isEmpty())
        {
            found.add(LOOPBACK);
        }
        return found;
    }

    /**
     * Adds the IPv4 addresses of an interface, if it is up and not the loopback.
     *
     * @param face The interface.
     * @param found The addresses found.
     * @throws SocketException If the system refuses to tell whether the interface is up.
     */
    private static void addAddresses(NetworkInterface face, List<String> found) throws SocketException
    {
        if (face.isUp() && !face.isLoopback())
        {
            final Enumeration<InetAddress> addresses = face.getInetAddresses();
            while (addresses.hasMoreElements())
            {
                final InetAddress address = addresses.nextElement();
                if (address instanceof Inet4Address)
                {
                    found.add(address.getHostAddress());
                }
            }
        }
    }

    /**
     * Opens a transport on a port.
     *
     * @param port The port: {@link UdpTransport#DEFAULT_PORT} for a host, {@link UdpTransport#EPHEMERAL_PORT} for a
     *            player joining.
     * @return The transport.
     * @throws com.b3dgs.lionengine.network.NetworkException If it cannot be opened (the port in use).
     */
    Transport open(int port);

    /**
     * Opens a transport allowed to broadcast, for the search of the games of the local network.
     *
     * @return The transport.
     * @throws com.b3dgs.lionengine.network.NetworkException If it cannot be opened.
     */
    Transport openBroadcast();

    /**
     * Returns the addresses a host shows, so that a player may join it by address.
     *
     * @return The addresses, as text.
     */
    List<String> getAddresses();

    /**
     * Opens what a host listens on beside its port, such as WebSocket for the players in a web page (ADR-0580).
     *
     * @return The transports, none by default.
     */
    default List<Transport> openBeside()
    {
        return List.of();
    }

    /**
     * Tells whether the player may host and search the local network, which a web page may not.
     *
     * @return {@code true} by default.
     */
    default boolean isLocal()
    {
        return true;
    }

    /**
     * Returns the address the game was started with, joined without typing it.
     *
     * @return The address, empty by default.
     */
    default String getLink()
    {
        return "";
    }

    /**
     * Returns the characters of an address typed.
     *
     * @return The characters, those of an IP literal and a port by default.
     */
    default String getCharacters()
    {
        return Typist.ADDRESS;
    }

    /**
     * Reads the address of a host, reached by the next transport opened.
     *
     * @param text The address typed.
     * @return The address to join.
     * @throws IllegalArgumentException If it is no address.
     */
    default NetAddress resolve(String text)
    {
        return Lobby.parse(text);
    }
}
