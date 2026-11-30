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
import java.util.Arrays;
import java.util.Deque;

/**
 * Listeners of a session and the delivery of its events, connection changes, player events and chat in one order
 * (REQ-NET-006, REQ-NET-007, REQ-NET-010, ADR-0018, ADR-0103, ADR-0108, ADR-0109).
 *
 * <p>
 * The listeners are arrays replaced on each registration, so that a listener added or removed during a delivery takes
 * effect from the next event. Events are queued, then delivered in their order by {@link #flush()}; an event caused by
 * a listener (it calls {@code connect()}, {@code close()}, {@code kick(...)}) is queued and delivered once the current
 * one reached every listener, so that every listener sees the events in their order. A listener that throws stops the
 * delivery, the events still queued are dropped and the exception reaches the caller. Runtime thread; not thread-safe.
 * </p>
 */
final class SessionListeners
{
    /** No connection listener. */
    private static final ConnectionListener[] NO_CONNECTION = new ConnectionListener[0];
    /** No player listener. */
    private static final PlayerListener[] NO_PLAYER = new PlayerListener[0];
    /** No chat listener. */
    private static final ChatListener[] NO_CHAT = new ChatListener[0];

    /**
     * Finds a listener.
     *
     * @param listeners The listeners.
     * @param listener The listener.
     * @return Its index, or {@code -1} if absent.
     */
    private static int indexOf(Object[] listeners, Object listener)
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

    /**
     * Returns a copy of listeners with one more after them.
     *
     * @param <T> The listener type.
     * @param listeners The listeners.
     * @param listener The listener to add.
     * @return The new listeners.
     */
    private static <T> T[] with(T[] listeners, T listener)
    {
        final T[] grown = Arrays.copyOf(listeners, listeners.length + 1);
        grown[listeners.length] = listener;
        return grown;
    }

    /**
     * Returns a copy of listeners without one.
     *
     * @param <T> The listener type.
     * @param listeners The listeners.
     * @param index The index of the listener to remove.
     * @return The new listeners.
     */
    private static <T> T[] without(T[] listeners, int index)
    {
        final T[] shrunk = Arrays.copyOf(listeners, listeners.length - 1);
        System.arraycopy(listeners, index + 1, shrunk, index, shrunk.length - index);
        return shrunk;
    }

    /** Events waiting for delivery. */
    private final Deque<SessionEvent> pending = new ArrayDeque<>();
    /** Registered connection listeners, in registration order. */
    private ConnectionListener[] connectionListeners = NO_CONNECTION;
    /** Registered player listeners, in registration order. */
    private PlayerListener[] playerListeners = NO_PLAYER;
    /** Registered chat listeners, in registration order. */
    private ChatListener[] chatListeners = NO_CHAT;
    /** {@code true} during a delivery. */
    private boolean delivering;

    /**
     * Creates the listeners of a session, none registered.
     */
    SessionListeners()
    {
        super();
    }

    /**
     * Registers a connection listener, called after those registered before it.
     *
     * @param listener The listener, not registered yet.
     * @throws IllegalArgumentException If {@code null} or already registered.
     */
    void add(ConnectionListener listener)
    {
        if (listener == null || indexOf(connectionListeners, listener) >= 0)
        {
            throw new IllegalArgumentException("Connection listener is null or already registered");
        }
        connectionListeners = with(connectionListeners, listener);
    }

    /**
     * Unregisters a connection listener.
     *
     * @param listener A registered listener.
     * @throws IllegalArgumentException If not registered, {@code null} included.
     */
    void remove(ConnectionListener listener)
    {
        final int index = indexOf(connectionListeners, listener);
        if (index < 0)
        {
            throw new IllegalArgumentException("Connection listener not registered");
        }
        connectionListeners = without(connectionListeners, index);
    }

    /**
     * Registers a player listener, called after those registered before it.
     *
     * @param listener The listener, not registered yet.
     * @throws IllegalArgumentException If {@code null} or already registered.
     */
    void add(PlayerListener listener)
    {
        if (listener == null || indexOf(playerListeners, listener) >= 0)
        {
            throw new IllegalArgumentException("Player listener is null or already registered");
        }
        playerListeners = with(playerListeners, listener);
    }

    /**
     * Unregisters a player listener.
     *
     * @param listener A registered listener.
     * @throws IllegalArgumentException If not registered, {@code null} included.
     */
    void remove(PlayerListener listener)
    {
        final int index = indexOf(playerListeners, listener);
        if (index < 0)
        {
            throw new IllegalArgumentException("Player listener not registered");
        }
        playerListeners = without(playerListeners, index);
    }

    /**
     * Registers a chat listener, called after those registered before it.
     *
     * @param listener The listener, not registered yet.
     * @throws IllegalArgumentException If {@code null} or already registered.
     */
    void add(ChatListener listener)
    {
        if (listener == null || indexOf(chatListeners, listener) >= 0)
        {
            throw new IllegalArgumentException("Chat listener is null or already registered");
        }
        chatListeners = with(chatListeners, listener);
    }

    /**
     * Unregisters a chat listener.
     *
     * @param listener A registered listener.
     * @throws IllegalArgumentException If not registered, {@code null} included.
     */
    void remove(ChatListener listener)
    {
        final int index = indexOf(chatListeners, listener);
        if (index < 0)
        {
            throw new IllegalArgumentException("Chat listener not registered");
        }
        chatListeners = without(chatListeners, index);
    }

    /**
     * Queues an event after those already waiting, delivered by the next {@link #flush()}.
     *
     * @param event The event.
     */
    void post(SessionEvent event)
    {
        pending.add(event);
    }

    /**
     * Queues an event and delivers every waiting event, unless a delivery is running (it then delivers it).
     *
     * @param event The event.
     */
    void deliver(SessionEvent event)
    {
        post(event);
        flush();
    }

    /**
     * Queues a change of state of a client and delivers every waiting event, unless a delivery is running.
     *
     * @param state The new state.
     * @param rejectReason The reason of a refusal, or {@code null}.
     * @param disconnectReason The reason of another end, or {@code null}.
     * @param text The text of the refusal or of the end, empty when none.
     */
    void deliver(ConnectionState state, RejectReason rejectReason, DisconnectReason disconnectReason, String text)
    {
        deliver(new ConnectionEvent(state, rejectReason, disconnectReason, text));
    }

    /**
     * Delivers every waiting event in its order, unless a delivery is running (it then delivers them).
     */
    void flush()
    {
        if (!delivering && !pending.isEmpty())
        {
            delivering = true;
            try
            {
                SessionEvent next = pending.poll();
                while (next != null)
                {
                    next.deliverTo(connectionListeners, playerListeners, chatListeners);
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
}
