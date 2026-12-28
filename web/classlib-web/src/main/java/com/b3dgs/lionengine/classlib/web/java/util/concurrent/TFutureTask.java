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
package com.b3dgs.lionengine.classlib.web.java.util.concurrent;

import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;

/**
 * {@code java.util.concurrent.FutureTask} in the browser: runs a work once and keeps its result or what it threw. No
 * cancellation, no wait with a time limit: the engine calls neither.
 *
 * @param <V> The type of the result.
 * @since 11.0.0
 */
public class TFutureTask<V> implements Runnable, TFuture<V>
{
    /** Work, {@code null} once started. */
    private Callable<V> work;
    /** Result. */
    private V result;
    /** What the work threw, {@code null} if nothing. */
    private Throwable failure;
    /** Whether the work ended. */
    private boolean done;

    /**
     * Creates the task.
     *
     * @param work The work.
     */
    public TFutureTask(Callable<V> work)
    {
        super();
        this.work = Objects.requireNonNull(work, "work");
    }

    @Override
    public void run()
    {
        final Callable<V> started = take();
        if (started != null)
        {
            V value = null;
            Throwable thrown = null;
            try
            {
                value = started.call();
            }
            // CHECKSTYLE IGNORE LINE: IllegalCatch
            catch (final Throwable throwable)
            {
                thrown = throwable;
            }
            end(value, thrown);
        }
    }

    /**
     * Takes the work, which runs once.
     *
     * @return The work, {@code null} if already taken.
     */
    private synchronized Callable<V> take()
    {
        final Callable<V> taken = work;
        work = null;
        return taken;
    }

    /**
     * Keeps the end of the work.
     *
     * @param value The result.
     * @param thrown What the work threw, {@code null} if nothing.
     */
    private synchronized void end(V value, Throwable thrown)
    {
        result = value;
        failure = thrown;
        done = true;
        notifyAll();
    }

    @Override
    public synchronized boolean isDone()
    {
        return done;
    }

    @Override
    public synchronized V get() throws InterruptedException, ExecutionException
    {
        while (!done)
        {
            wait();
        }
        if (failure != null)
        {
            throw new ExecutionException(failure);
        }
        return result;
    }
}
