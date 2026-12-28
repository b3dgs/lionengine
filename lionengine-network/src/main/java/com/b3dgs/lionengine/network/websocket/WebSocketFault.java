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
package com.b3dgs.lionengine.network.websocket;

import java.io.IOException;

/**
 * A server that breaks the protocol, or a message that is refused: the connection ends with a code. Not meant to be
 * serialized.
 */
@SuppressWarnings("serial")
final class WebSocketFault extends IOException
{
    /** The code told to the server and to the listener. */
    private final int code;

    /**
     * Creates the fault.
     *
     * @param code The code.
     * @param message What is wrong.
     */
    WebSocketFault(int code, String message)
    {
        super(message);
        this.code = code;
    }

    /**
     * Returns the code.
     *
     * @return The code.
     */
    int getCode()
    {
        return code;
    }
}
