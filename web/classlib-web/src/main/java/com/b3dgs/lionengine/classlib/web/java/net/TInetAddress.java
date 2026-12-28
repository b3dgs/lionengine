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

import java.util.Arrays;

/**
 * {@code java.net.InetAddress} in the browser: the bytes of an address, without any name lookup.
 *
 * @since 11.0.0
 */
public class TInetAddress
{
    /** Bytes of an IPv4 address. */
    private static final int IPV4 = 4;
    /** Bytes of an IPv6 address. */
    private static final int IPV6 = 16;

    /**
     * Creates an address from its bytes.
     *
     * @param address The bytes, 4 or 16.
     * @return The address.
     * @throws TUnknownHostException If there is another number of bytes.
     */
    public static TInetAddress getByAddress(byte[] address) throws TUnknownHostException
    {
        return switch (address.length)
        {
            case IPV4 -> new TInet4Address(address);
            case IPV6 -> new TInetAddress(address);
            default -> throw new TUnknownHostException("Address of " + address.length + " bytes");
        };
    }

    /** Bytes. */
    private final byte[] bytes;

    /**
     * Creates the address.
     *
     * @param bytes The bytes, copied.
     */
    TInetAddress(byte[] bytes)
    {
        super();
        this.bytes = bytes.clone();
    }

    /**
     * Returns the bytes.
     *
     * @return A copy of the bytes.
     */
    public byte[] getAddress()
    {
        return bytes.clone();
    }

    /**
     * Returns the text of the address.
     *
     * @return The text, eight groups for an IPv6 address.
     */
    public String getHostAddress()
    {
        final StringBuilder text = new StringBuilder();
        for (int i = 0; i < bytes.length; i += 2)
        {
            if (i > 0)
            {
                text.append(':');
            }
            text.append(Integer.toHexString((bytes[i] & 0xFF) << Byte.SIZE | bytes[i + 1] & 0xFF));
        }
        return text.toString();
    }

    @Override
    public boolean equals(Object object)
    {
        return object instanceof final TInetAddress other && Arrays.equals(bytes, other.bytes);
    }

    @Override
    public int hashCode()
    {
        return Arrays.hashCode(bytes);
    }
}
