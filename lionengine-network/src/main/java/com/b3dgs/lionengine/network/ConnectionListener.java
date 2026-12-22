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

/**
 * Receives the changes of state of a {@link NetworkClient}, one method per change with the reason it has
 * (REQ-NET-006, ADR-0039 section 5, ADR-0103, ADR-0466).
 *
 * <p>
 * Called on the runtime thread: during {@link NetworkClient#update()} for a change coming from the network (accepted,
 * refused, timed out, disconnected by the server), and during {@link NetworkClient#connect()},
 * {@link NetworkClient#disconnect()} and {@link NetworkClient#close()} for a change the game asked for. Changes arrive
 * in their order, also when a listener calls one of these methods: the change it causes is delivered after the current
 * one reached every listener. A listener registered during a call receives the changes after it (ADR-0018). A join
 * attempt is told by {@link #onConnecting()}, then by {@link #onConnected()}, {@link #onRejected(RejectReason, String)}
 * or {@link #onDisconnected(DisconnectReason, String)}; a connection ends with
 * {@link #onDisconnected(DisconnectReason, String)}. Each method does nothing by default, so that a game overrides only
 * those it needs.
 * </p>
 *
 * @since 11.0.0
 */
public interface ConnectionListener
{
    /**
     * A join attempt starts: the client is {@link ConnectionState#CONNECTING}.
     */
    default void onConnecting()
    {
        // Nothing by default
    }

    /**
     * The server accepted the client, which is {@link ConnectionState#CONNECTED}; the player list arrives next.
     */
    default void onConnected()
    {
        // Nothing by default
    }

    /**
     * The server refused the client, which is {@link ConnectionState#DISCONNECTED}.
     *
     * @param reason The reason (never {@code null}).
     * @param text The text of the {@link Authenticator} of the server, at most 128 characters, empty when none.
     */
    default void onRejected(RejectReason reason, String text)
    {
        // Nothing by default
    }

    /**
     * The connection, or a join attempt without answer, ended: the client is {@link ConnectionState#DISCONNECTED}.
     *
     * @param reason The reason (never {@code null}).
     * @param text The text given by the server, at most 128 characters, empty when none.
     */
    default void onDisconnected(DisconnectReason reason, String text)
    {
        // Nothing by default
    }
}
