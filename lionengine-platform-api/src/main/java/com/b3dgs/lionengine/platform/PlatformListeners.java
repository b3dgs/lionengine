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
package com.b3dgs.lionengine.platform;

import java.util.Arrays;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Close, focus and lifecycle listeners of a platform, told in the order they were added: the registration every
 * platform implementation shares (ADR-0060, ADR-0121, ADR-0146, ADR-0154,
 * ADR-0459).
 *
 * <p>
 * Each list is an array replaced at each change and never modified, so that a listener added or removed during a
 * delivery takes effect after it, and a delivery allocates nothing. A platform keeps one instance, forwards its
 * {@code add} and {@code remove} methods to it and calls the delivery methods from the thread that delivers its
 * events.
 * </p>
 *
 * <p>
 * Threads: the listeners may be added and removed from any thread, also during a delivery on another one; a delivery
 * tells the listeners registered when it starts.
 * </p>
 *
 * @since 11.0.0
 */
public final class PlatformListeners
{
    /** No display listener, for {@link DisplayState}. */
    static final DisplayListener[] NO_DISPLAY_LISTENER = new DisplayListener[0];
    /** No close listener. */
    private static final CloseListener[] NO_CLOSE_LISTENER = new CloseListener[0];
    /** No focus listener. */
    private static final FocusListener[] NO_FOCUS_LISTENER = new FocusListener[0];
    /** No lifecycle listener. */
    private static final LifecycleListener[] NO_LIFECYCLE_LISTENER = new LifecycleListener[0];

    /**
     * Returns a copy of an array of listeners with one more at the end, for a platform that keeps listeners of its own
     * type, such as those of its input, the way this class keeps its lists.
     *
     * @param <T> The listener type.
     * @param listeners The listeners, not modified (never {@code null}).
     * @param listener The listener to add (never {@code null}).
     * @return The new array.
     */
    public static <T> T[] added(T[] listeners, T listener)
    {
        final T[] added = Arrays.copyOf(listeners, listeners.length + 1);
        added[listeners.length] = listener;
        return added;
    }

    /**
     * Returns a copy of an array of listeners without the first occurrence of one, or the same array if it is not
     * there.
     *
     * @param <T> The listener type.
     * @param listeners The listeners, not modified (never {@code null}).
     * @param listener The listener to remove.
     * @return The new array, or {@code listeners} if unchanged.
     */
    public static <T> T[] removed(T[] listeners, T listener)
    {
        for (int i = 0; i < listeners.length; i++)
        {
            if (listeners[i] == listener)
            {
                final T[] removed = Arrays.copyOf(listeners, listeners.length - 1);
                System.arraycopy(listeners, i + 1, removed, i, listeners.length - i - 1);
                return removed;
            }
        }
        return listeners;
    }

    /** Lock of the changes. */
    private final Object lock = new Object();
    /** Close listeners. */
    private final AtomicReference<CloseListener[]> close = new AtomicReference<>(NO_CLOSE_LISTENER);
    /** Focus listeners. */
    private final AtomicReference<FocusListener[]> focus = new AtomicReference<>(NO_FOCUS_LISTENER);
    /** Lifecycle listeners. */
    private final AtomicReference<LifecycleListener[]> lifecycle = new AtomicReference<>(NO_LIFECYCLE_LISTENER);

    /**
     * Creates the listeners of a platform, none added.
     */
    public PlatformListeners()
    {
        super();
    }

    /**
     * Adds a close listener.
     *
     * @param listener The listener (never {@code null}).
     * @throws IllegalArgumentException If {@code listener} is {@code null}.
     */
    public void addClose(CloseListener listener)
    {
        if (listener == null)
        {
            throw new IllegalArgumentException("Close listener must not be null");
        }
        synchronized (lock)
        {
            close.set(added(close.get(), listener));
        }
    }

    /**
     * Removes a close listener; no effect if it was not added.
     *
     * @param listener The listener.
     */
    public void removeClose(CloseListener listener)
    {
        synchronized (lock)
        {
            close.set(removed(close.get(), listener));
        }
    }

    /**
     * Asks the close listeners, in the order they were added, until the first veto.
     *
     * @return {@code true} if no listener vetoed the close.
     */
    public boolean isCloseAccepted()
    {
        final CloseListener[] current = close.get();
        boolean accepted = true;
        for (int i = 0; i < current.length && accepted; i++)
        {
            accepted = current[i].onCloseRequested();
        }
        return accepted;
    }

    /**
     * Adds a focus listener.
     *
     * @param listener The listener (never {@code null}).
     * @throws IllegalArgumentException If {@code listener} is {@code null}.
     */
    public void addFocus(FocusListener listener)
    {
        if (listener == null)
        {
            throw new IllegalArgumentException("Focus listener must not be null");
        }
        synchronized (lock)
        {
            focus.set(added(focus.get(), listener));
        }
    }

    /**
     * Removes a focus listener; no effect if it was not added.
     *
     * @param listener The listener.
     */
    public void removeFocus(FocusListener listener)
    {
        synchronized (lock)
        {
            focus.set(removed(focus.get(), listener));
        }
    }

    /**
     * Tells the focus listeners, in the order they were added, that the application gained or lost the focus.
     *
     * @param focused {@code true} if the application gained the focus.
     */
    public void focusChanged(boolean focused)
    {
        final FocusListener[] current = focus.get();
        for (int i = 0; i < current.length; i++)
        {
            current[i].onFocusChanged(focused);
        }
    }

    /**
     * Adds a lifecycle listener.
     *
     * @param listener The listener (never {@code null}).
     * @throws IllegalArgumentException If {@code listener} is {@code null}.
     */
    public void addLifecycle(LifecycleListener listener)
    {
        if (listener == null)
        {
            throw new IllegalArgumentException("Lifecycle listener must not be null");
        }
        synchronized (lock)
        {
            lifecycle.set(added(lifecycle.get(), listener));
        }
    }

    /**
     * Removes a lifecycle listener; no effect if it was not added.
     *
     * @param listener The listener.
     */
    public void removeLifecycle(LifecycleListener listener)
    {
        synchronized (lock)
        {
            lifecycle.set(removed(lifecycle.get(), listener));
        }
    }

    /**
     * Tells the lifecycle listeners, in the order they were added, that the application went to the background or
     * came back.
     *
     * @param foreground {@code true} if the application came back to the foreground.
     */
    public void lifecycleChanged(boolean foreground)
    {
        final LifecycleListener[] current = lifecycle.get();
        for (int i = 0; i < current.length; i++)
        {
            current[i].onForegroundChanged(foreground);
        }
    }
}
