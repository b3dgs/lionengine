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

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;

/**
 * Address of a network peer: an IPv4 or IPv6 address and a port (REQ-NET-002, ADR-0039 section 1, ADR-0101).
 *
 * <p>
 * Created from an IP literal by {@link #parse(String, int)}, which never looks a name up (a DNS lookup would block the
 * runtime thread), or returned by a transport: its {@link Transport#getLocalAddress() local address} and the sender
 * of each datagram it receives. An IPv4-mapped IPv6 literal ({@code ::ffff:192.0.2.1}) gives the IPv4 address, so
 * that it equals the address a UDP socket reports for that peer. IPv6 zone indexes ({@code fe80::1%eth0}) and host
 * names are not supported.
 * </p>
 *
 * <p>
 * Immutable value, thread-safe: two addresses are equal when their IP address and port are equal, so a session can
 * key its connections by them. A transport returns the same instance for a sender it knows, so that receiving
 * allocates nothing on the engine side (REQ-NET-016); {@link #getHost()} and {@link #toString()} build their text on
 * each call.
 * </p>
 *
 * @since 11.0.0
 */
public final class NetAddress
{
    /** The IPv4 limited broadcast address {@code 255.255.255.255} (RFC 919), port {@code 0} (ADR-0110). */
    static final NetAddress BROADCAST = create(new byte[]
    {
        -1, -1, -1, -1
    }, 0);
    /** The IPv4 wildcard address {@code 0.0.0.0}, port {@code 0}: an ephemeral port of every IPv4 interface. */
    static final NetAddress IPV4_WILDCARD = create(new byte[IpLiterals.IPV4_BYTES], 0);

    /** Highest port. */
    private static final int PORT_MAX = 65_535;
    /** Error message of an invalid literal. */
    private static final String ERROR_LITERAL = "Not an IP literal: ";
    /** Error message of an invalid port. */
    private static final String ERROR_PORT = "Port out of [0, 65535]: ";
    /** Error message of an impossible address length. */
    private static final String ERROR_LENGTH = "IP address neither of 4 nor of 16 bytes";

    /**
     * Parses an IPv4 or IPv6 literal, without any name lookup.
     *
     * <p>
     * IPv4: four decimal parts from {@code 0} to {@code 255} separated by dots, without leading zero
     * ({@code 192.0.2.1}). IPv6 (RFC 4291): eight groups of one to four hexadecimal digits separated by colons, one
     * {@code ::} standing for one or more zero groups, the last 32 bits optionally as an IPv4 literal
     * ({@code 2001:db8::1}, {@code ::1}, {@code ::ffff:192.0.2.1}); no brackets and no zone index.
     * </p>
     *
     * @param literal The literal (never {@code null}).
     * @param port The port, in {@code [0, 65535]}; {@code 0} asks a transport for an ephemeral port when binding and
     *            is refused as a destination.
     * @return The address.
     * @throws IllegalArgumentException If {@code literal} is {@code null} or not an IP literal (a host name included),
     *             or the port is out of range.
     */
    public static NetAddress parse(String literal, int port)
    {
        if (port < 0 || port > PORT_MAX)
        {
            throw new IllegalArgumentException(ERROR_PORT + port);
        }
        final byte[] ip = literal == null ? null : IpLiterals.parse(literal);
        if (ip == null)
        {
            throw new IllegalArgumentException(ERROR_LITERAL + literal);
        }
        return create(ip, port);
    }

    /**
     * Returns the address of a JDK socket address, received or bound by a socket; an IPv4-mapped IPv6 address gives
     * the IPv4 address.
     *
     * @param socket The socket address, resolved (never {@code null}).
     * @return The address, wrapping {@code socket} itself unless it was mapped.
     */
    static NetAddress of(InetSocketAddress socket)
    {
        final byte[] ip = socket.getAddress().getAddress();
        final NetAddress address;
        if (IpLiterals.isMapped(ip))
        {
            address = create(ip, socket.getPort());
        }
        else
        {
            address = new NetAddress(socket);
        }
        return address;
    }

    /**
     * Creates an address from its bytes, without any name lookup ({@code InetAddress.getByAddress}, which also turns
     * an IPv4-mapped IPv6 address into the IPv4 address).
     *
     * @param ip The address, 4 or 16 bytes.
     * @param port The port, in {@code [0, 65535]}.
     * @return The address.
     */
    static NetAddress create(byte[] ip, int port)
    {
        final InetAddress address;
        try
        {
            address = InetAddress.getByAddress(ip);
        }
        catch (final UnknownHostException exception)
        {
            throw new IllegalStateException(ERROR_LENGTH, exception);
        }
        return new NetAddress(new InetSocketAddress(address, port));
    }

    /** Socket address of the JDK, resolved, for the UDP socket. */
    private final InetSocketAddress socket;

    /**
     * Creates an address.
     *
     * @param socket The socket address of the JDK, resolved.
     */
    private NetAddress(InetSocketAddress socket)
    {
        this.socket = socket;
    }

    /**
     * Returns the IP address as its literal: dotted decimal for IPv4, the RFC 5952 form for IPv6 (lower case, the
     * longest run of zero groups written {@code ::}), so that equal addresses give the same text on every platform.
     *
     * @return The literal, without brackets; built on each call.
     */
    public String getHost()
    {
        return IpLiterals.format(socket.getAddress().getAddress());
    }

    /**
     * Returns the port.
     *
     * @return The port, in {@code [0, 65535]}.
     */
    public int getPort()
    {
        return socket.getPort();
    }

    /**
     * Returns the address with the same IP address and another port.
     *
     * @param port The port, in {@code [0, 65535]}.
     * @return The address.
     */
    NetAddress withPort(int port)
    {
        return new NetAddress(new InetSocketAddress(socket.getAddress(), port));
    }

    /**
     * Tells whether the IP address is the IPv4 limited broadcast address {@code 255.255.255.255}.
     *
     * @return {@code true} if so, whatever the port.
     */
    boolean isBroadcast()
    {
        return socket.getAddress().equals(BROADCAST.socket.getAddress());
    }

    /**
     * Returns the socket address of the JDK, for the UDP socket.
     *
     * @return The socket address, resolved.
     */
    InetSocketAddress getSocketAddress()
    {
        return socket;
    }

    /**
     * Tells whether an object is an address with the same IP address and port.
     *
     * @param object The object, {@code null} allowed.
     * @return {@code true} if equal.
     */
    @Override
    public boolean equals(Object object)
    {
        return object == this || object instanceof final NetAddress other && socket.equals(other.socket);
    }

    /**
     * Returns the hash code of the IP address and port.
     *
     * @return The hash code.
     */
    @Override
    public int hashCode()
    {
        return socket.hashCode();
    }

    /**
     * Returns the address as {@code host:port}, an IPv6 host in brackets ({@code [2001:db8::1]:19880}).
     *
     * @return The text, built on each call.
     */
    @Override
    public String toString()
    {
        final String host = getHost();
        final String text;
        if (host.indexOf(':') >= 0)
        {
            text = "[" + host + "]:" + getPort();
        }
        else
        {
            text = host + ':' + getPort();
        }
        return text;
    }
}
