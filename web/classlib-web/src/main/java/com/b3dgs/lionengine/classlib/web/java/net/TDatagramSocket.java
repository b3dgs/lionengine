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
 * {@code java.net.DatagramSocket} in the browser, which gives none to a page.
 *
 * @since 11.0.0
 */
public abstract class TDatagramSocket
{
    /**
     * Private constructor: there is none.
     */
    private TDatagramSocket()
    {
        super();
    }

    /**
     * Binds the socket.
     *
     * @param address The address.
     * @throws TSocketException If it fails.
     */
    public abstract void bind(TSocketAddress address) throws TSocketException;

    /**
     * Allows the broadcast.
     *
     * @param broadcast Whether it is allowed.
     * @throws TSocketException If it fails.
     */
    public abstract void setBroadcast(boolean broadcast) throws TSocketException;

    /**
     * Tells whether the broadcast is allowed.
     *
     * @return {@code true} if it is.
     * @throws TSocketException If it fails.
     */
    public abstract boolean getBroadcast() throws TSocketException;

    /**
     * Returns the address of the socket.
     *
     * @return The address.
     */
    public abstract TSocketAddress getLocalSocketAddress();
}
