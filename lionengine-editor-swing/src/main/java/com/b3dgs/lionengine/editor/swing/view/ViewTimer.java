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
package com.b3dgs.lionengine.editor.swing.view;

import java.util.ArrayList;
import java.util.List;

import javax.swing.Timer;

import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * The timer of the views of the engine (desktop-editor.md decision 2, option A, ADR-0364): a Swing timer that iterates
 * each view shown once per tick, at the default update rate of the loop, on the Swing event thread, which is so the
 * runtime thread of every view; a change applied to a document is therefore always between two iterations. A hidden
 * view (its tab not shown) is not iterated. Thread: the Swing event thread.
 */
final class ViewTimer
{
    /** Milliseconds in one second. */
    private static final int MILLIS_PER_SECOND = 1000;
    /** Delay between two ticks, in milliseconds: one frame of the default update rate. */
    private static final int DELAY_MILLIS = MILLIS_PER_SECOND / LoopConfig.DEFAULT_UPDATE_RATE;

    /** Views iterated while shown, in the order they were added. */
    private final List<ViewPanel> views = new ArrayList<>();
    /** Swing timer, {@code null} until started. */
    private Timer timer;

    /**
     * Creates a timer with no view, stopped.
     */
    ViewTimer()
    {
        super();
    }

    /**
     * Adds a view, iterated from the next tick while it is shown; nothing if already added.
     *
     * @param view The view (never {@code null}).
     * @throws IllegalArgumentException If {@code view} is {@code null}.
     */
    void add(ViewPanel view)
    {
        if (view == null)
        {
            throw new IllegalArgumentException("View must not be null");
        }
        if (indexOf(view) < 0)
        {
            views.add(view);
        }
    }

    /**
     * Removes a view; nothing if it was not added.
     *
     * @param view The view.
     */
    void remove(ViewPanel view)
    {
        final int index = indexOf(view);
        if (index >= 0)
        {
            views.remove(index);
        }
    }

    /**
     * Returns the number of views added.
     *
     * @return The number of views.
     */
    int size()
    {
        return views.size();
    }

    /**
     * Starts the ticks; nothing if started.
     */
    void start()
    {
        if (timer == null)
        {
            timer = new Timer(DELAY_MILLIS, event -> tick());
        }
        timer.start();
    }

    /**
     * Stops the ticks; nothing if stopped.
     */
    void stop()
    {
        if (timer != null)
        {
            timer.stop();
        }
    }

    /**
     * Tells whether the ticks run.
     *
     * @return {@code true} between {@link #start()} and {@link #stop()}.
     */
    boolean isRunning()
    {
        return timer != null && timer.isRunning();
    }

    /**
     * Iterates once each view shown, in the order they were added.
     */
    void tick()
    {
        for (int i = 0; i < views.size(); i++)
        {
            final ViewPanel view = views.get(i);
            if (view.isShowing())
            {
                view.iterate();
            }
        }
    }

    /**
     * Returns the index of a view.
     *
     * @param view The view.
     * @return The index, {@code -1} if not added.
     */
    private int indexOf(ViewPanel view)
    {
        for (int i = 0; i < views.size(); i++)
        {
            if (views.get(i) == view)
            {
                return i;
            }
        }
        return -1;
    }
}
