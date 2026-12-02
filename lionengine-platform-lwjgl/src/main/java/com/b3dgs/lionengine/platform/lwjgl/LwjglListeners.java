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
package com.b3dgs.lionengine.platform.lwjgl;

import java.util.Arrays;

import com.b3dgs.lionengine.platform.CloseListener;
import com.b3dgs.lionengine.platform.FocusListener;
import com.b3dgs.lionengine.platform.LifecycleListener;

/**
 * Listeners of the LWJGL platform: the close, focus and lifecycle listeners, told on the loop thread in the order they
 * were added. The arrays are replaced at each change and never modified, so that a change made during a delivery
 * takes effect after it (ADR-0060, ADR-0121, ADR-0146).
 */
final class LwjglListeners
{
    /** No close listener. */
    private static final CloseListener[] NO_CLOSE_LISTENER = new CloseListener[0];
    /** No focus listener. */
    private static final FocusListener[] NO_FOCUS_LISTENER = new FocusListener[0];
    /** No lifecycle listener. */
    private static final LifecycleListener[] NO_LIFECYCLE_LISTENER = new LifecycleListener[0];

    /**
     * Returns a copy of the listeners with one more at the end.
     *
     * @param <T> The listener type.
     * @param listeners The listeners.
     * @param listener The listener to add.
     * @return The new array.
     */
    static <T> T[] add(T[] listeners, T listener)
    {
        final T[] added = Arrays.copyOf(listeners, listeners.length + 1);
        added[listeners.length] = listener;
        return added;
    }

    /**
     * Returns a copy of the listeners without the first occurrence of one, or the same array if it is not there.
     *
     * @param <T> The listener type.
     * @param listeners The listeners.
     * @param listener The listener to remove.
     * @return The new array, or {@code listeners} if unchanged.
     */
    static <T> T[] remove(T[] listeners, T listener)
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

    /** Close listeners. */
    private CloseListener[] close = NO_CLOSE_LISTENER;
    /** Focus listeners. */
    private FocusListener[] focus = NO_FOCUS_LISTENER;
    /** Lifecycle listeners. */
    private LifecycleListener[] lifecycle = NO_LIFECYCLE_LISTENER;

    /**
     * Creates the listeners of a platform, none added.
     */
    LwjglListeners()
    {
        super();
    }

    /**
     * Adds a close listener.
     *
     * @param listener The listener (never {@code null}).
     * @throws IllegalArgumentException If {@code listener} is {@code null}.
     */
    void addClose(CloseListener listener)
    {
        if (listener == null)
        {
            throw new IllegalArgumentException("Close listener must not be null");
        }
        close = add(close, listener);
    }

    /**
     * Removes a close listener; no effect if it was not added.
     *
     * @param listener The listener.
     */
    void removeClose(CloseListener listener)
    {
        close = remove(close, listener);
    }

    /**
     * Asks the close listeners, in the order they were added, until the first veto.
     *
     * @return {@code true} if no listener vetoed the close.
     */
    boolean isCloseAccepted()
    {
        final CloseListener[] current = close;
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
    void addFocus(FocusListener listener)
    {
        if (listener == null)
        {
            throw new IllegalArgumentException("Focus listener must not be null");
        }
        focus = add(focus, listener);
    }

    /**
     * Removes a focus listener; no effect if it was not added.
     *
     * @param listener The listener.
     */
    void removeFocus(FocusListener listener)
    {
        focus = remove(focus, listener);
    }

    /**
     * Tells the focus listeners, in the order they were added, that the window gained or lost the focus.
     *
     * @param focused {@code true} if the window gained the focus.
     */
    void focusChanged(boolean focused)
    {
        final FocusListener[] current = focus;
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
    void addLifecycle(LifecycleListener listener)
    {
        if (listener == null)
        {
            throw new IllegalArgumentException("Lifecycle listener must not be null");
        }
        lifecycle = add(lifecycle, listener);
    }

    /**
     * Removes a lifecycle listener; no effect if it was not added.
     *
     * @param listener The listener.
     */
    void removeLifecycle(LifecycleListener listener)
    {
        lifecycle = remove(lifecycle, listener);
    }

    /**
     * Tells the lifecycle listeners, in the order they were added, that the window went to the background or came
     * back.
     *
     * @param foreground {@code true} if the window came back to the foreground.
     */
    void lifecycleChanged(boolean foreground)
    {
        final LifecycleListener[] current = lifecycle;
        for (int i = 0; i < current.length; i++)
        {
            current[i].onForegroundChanged(foreground);
        }
    }
}
