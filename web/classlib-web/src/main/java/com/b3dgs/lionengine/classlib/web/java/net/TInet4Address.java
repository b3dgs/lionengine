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
 * {@code java.net.Inet4Address} in the browser.
 *
 * @since 11.0.0
 */
public final class TInet4Address extends TInetAddress
{
    /**
     * Creates the address.
     *
     * @param bytes The 4 bytes.
     */
    TInet4Address(byte[] bytes)
    {
        super(bytes);
    }

    @Override
    public String getHostAddress()
    {
        final byte[] bytes = getAddress();
        return (bytes[0] & 0xFF) + "." + (bytes[1] & 0xFF) + '.' + (bytes[2] & 0xFF) + '.' + (bytes[3] & 0xFF);
    }
}
