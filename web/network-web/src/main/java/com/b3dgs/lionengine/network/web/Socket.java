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
package com.b3dgs.lionengine.network.web;

import java.util.List;

/**
 * Connection of the browser.
 */
interface Socket
{
    /**
     * Opens connections.
     */
    @FunctionalInterface
    interface Factory
    {
        /**
         * Starts a connection.
         *
         * @param url The address.
         * @param protocols The protocols proposed.
         * @param events Told what happens, never during this call.
         * @return The connection.
         */
        Socket open(String url, List<String> protocols, SocketEvents events);
    }

    /**
     * Sends a text.
     *
     * @param text The text.
     */
    void send(String text);

    /**
     * Sends bytes.
     *
     * @param data The bytes.
     */
    void send(byte[] data);

    /**
     * Returns the bytes that wait to be sent.
     *
     * @return The bytes.
     */
    int getBuffered();

    /**
     * Returns the protocol the server chose.
     *
     * @return The name, empty if none.
     */
    String getProtocol();

    /**
     * Says goodbye.
     *
     * @param code The code.
     * @param reason The reason.
     */
    void close(int code, String reason);
}
