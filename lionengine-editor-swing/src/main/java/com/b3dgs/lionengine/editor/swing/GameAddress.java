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
package com.b3dgs.lionengine.editor.swing;

import com.b3dgs.lionengine.edit.session.SessionProtocol;
import com.b3dgs.lionengine.edit.session.SessionWay;

/**
 * Where and how the window attaches to a game: the address and port of its session, the way, the pairing code it shows
 * (editor-attachment.md decision 11, ADR-0404).
 *
 * @param host The address of the game, an IP literal (never {@code null}).
 * @param port The port of its session, from 1 to 65535.
 * @param way The way: UDP, or TCP for a device behind {@code adb forward} (never {@code null}).
 * @param code The pairing code the game shows (never {@code null}).
 */
record GameAddress(String host, int port, SessionWay way, String code)
{
    /** The address offered first: the session of a game on this computer, over UDP, no code. */
    static final GameAddress DEFAULT = new GameAddress(SessionWay.LOOPBACK, SessionProtocol.DEFAULT_PORT,
                                                       SessionWay.UDP,
                                                       "");
    /** The highest port. */
    static final int MAX_PORT = 65_535;

    /**
     * Checks the values.
     *
     * @throws IllegalArgumentException If a value is {@code null} or the port out of range.
     */
    GameAddress
    {
        if (host == null || way == null || code == null)
        {
            throw new IllegalArgumentException("Host, way and code must not be null");
        }
        if (port < 1 || port > MAX_PORT)
        {
            throw new IllegalArgumentException("Port out of range: " + port);
        }
    }
}
