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

import java.util.Collections;
import java.util.Enumeration;

/**
 * {@code java.net.NetworkInterface} in the browser, which shows none to a page.
 *
 * @since 11.0.0
 */
public abstract class TNetworkInterface
{
    /**
     * Returns the interfaces of the machine.
     *
     * @return None.
     */
    public static Enumeration<TNetworkInterface> getNetworkInterfaces()
    {
        return Collections.emptyEnumeration();
    }

    /**
     * Private constructor: there is none.
     */
    private TNetworkInterface()
    {
        super();
    }

    /**
     * Tells whether the interface is up.
     *
     * @return {@code true} if it is.
     */
    public abstract boolean isUp();

    /**
     * Tells whether the interface is the loopback.
     *
     * @return {@code true} if it is.
     */
    public abstract boolean isLoopback();

    /**
     * Returns the addresses of the interface.
     *
     * @return The addresses.
     */
    public abstract Enumeration<TInetAddress> getInetAddresses();
}
