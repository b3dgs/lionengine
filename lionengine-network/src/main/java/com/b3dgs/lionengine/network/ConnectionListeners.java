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

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Connection listeners of a client and the delivery of its changes of state (REQ-NET-006, ADR-0018, ADR-0103).
 *
 * <p>
 * The listeners are an array replaced on each registration, so that a listener added or removed during a delivery
 * takes effect from the next change. A change caused by a listener (it calls {@code connect()} or {@code close()}) is
 * queued and delivered once the current one reached every listener, so that every listener sees the changes in their
 * order. Runtime thread; not thread-safe.
 * </p>
 */
final class ConnectionListeners
{
    /** No listener. */
    private static final ConnectionListener[] NONE = new ConnectionListener[0];

    /**
     * Finds a listener.
     *
     * @param listeners The listeners.
     * @param listener The listener.
     * @return Its index, or {@code -1} if absent.
     */
    private static int indexOf(ConnectionListener[] listeners, ConnectionListener listener)
    {
        int index = -1;
        for (int i = 0; index < 0 && i < listeners.length; i++)
        {
            if (listeners[i] == listener)
            {
                index = i;
            }
        }
        return index;
    }

    /** Changes waiting for delivery. */
    private final Deque<ConnectionEvent> pending = new ArrayDeque<>();
    /** Registered listeners, in registration order. */
    private ConnectionListener[] listeners = NONE;
    /** {@code true} during a delivery. */
    private boolean delivering;

    /**
     * Creates an empty list.
     */
    ConnectionListeners()
    {
        super();
    }

    /**
     * Registers a listener, called after those registered before it.
     *
     * @param listener The listener, not registered yet.
     * @throws IllegalArgumentException If {@code null} or already registered.
     */
    void add(ConnectionListener listener)
    {
        if (listener == null || indexOf(listeners, listener) >= 0)
        {
            throw new IllegalArgumentException("Connection listener is null or already registered");
        }
        final ConnectionListener[] grown = new ConnectionListener[listeners.length + 1];
        System.arraycopy(listeners, 0, grown, 0, listeners.length);
        grown[listeners.length] = listener;
        listeners = grown;
    }

    /**
     * Unregisters a listener.
     *
     * @param listener A registered listener.
     * @throws IllegalArgumentException If not registered, {@code null} included.
     */
    void remove(ConnectionListener listener)
    {
        final int index = indexOf(listeners, listener);
        if (index < 0)
        {
            throw new IllegalArgumentException("Connection listener not registered");
        }
        final ConnectionListener[] shrunk = new ConnectionListener[listeners.length - 1];
        System.arraycopy(listeners, 0, shrunk, 0, index);
        System.arraycopy(listeners, index + 1, shrunk, index, shrunk.length - index);
        listeners = shrunk;
    }

    /**
     * Delivers a change to every listener, after the changes already waiting.
     *
     * @param event The change.
     */
    void deliver(ConnectionEvent event)
    {
        pending.add(event);
        if (!delivering)
        {
            delivering = true;
            try
            {
                ConnectionEvent next = pending.poll();
                while (next != null)
                {
                    notifyListeners(next);
                    next = pending.poll();
                }
            }
            finally
            {
                pending.clear();
                delivering = false;
            }
        }
    }

    /**
     * Delivers a change to the listeners registered when it starts.
     *
     * @param event The change.
     */
    private void notifyListeners(ConnectionEvent event)
    {
        for (final ConnectionListener listener : listeners)
        {
            listener.onConnectionChanged(event.state(), event.rejectReason(), event.disconnectReason(), event.text());
        }
    }
}
