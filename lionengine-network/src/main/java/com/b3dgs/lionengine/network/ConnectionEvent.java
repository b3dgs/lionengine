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
 * A change of state of a client waiting to reach its listeners, so that the changes caused by a listener arrive after
 * the current one (ADR-0018, ADR-0103, ADR-0466).
 */
@FunctionalInterface
interface ConnectionEvent extends SessionEvent
{
    /**
     * Creates the event of a join attempt that starts.
     *
     * @return The event.
     */
    static ConnectionEvent connecting()
    {
        return ConnectionListener::onConnecting;
    }

    /**
     * Creates the event of an accepted client.
     *
     * @return The event.
     */
    static ConnectionEvent connected()
    {
        return ConnectionListener::onConnected;
    }

    /**
     * Creates the event of a refused client.
     *
     * @param reason The reason.
     * @param text The text, empty when none.
     * @return The event.
     */
    static ConnectionEvent rejected(RejectReason reason, String text)
    {
        return listener -> listener.onRejected(reason, text);
    }

    /**
     * Creates the event of a connection, or of a join attempt, that ended otherwise.
     *
     * @param reason The reason.
     * @param text The text, empty when none.
     * @return The event.
     */
    static ConnectionEvent disconnected(DisconnectReason reason, String text)
    {
        return listener -> listener.onDisconnected(reason, text);
    }

    /**
     * Tells a listener.
     *
     * @param listener The listener.
     */
    void tell(ConnectionListener listener);

    @Override
    default void deliverTo(ConnectionListener[] connectionListeners,
                           PlayerListener[] playerListeners,
                           ChatListener[] chatListeners)
    {
        for (final ConnectionListener listener : connectionListeners)
        {
            tell(listener);
        }
    }
}
