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
package com.b3dgs.lionengine.platform.web;

import java.util.ArrayDeque;
import java.util.Queue;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.LogSink;
import com.b3dgs.lionengine.WorkerPool;
import com.b3dgs.lionengine.WorkerTask;

/**
 * Worker pool of the page: one Java thread runs the tasks in the order they were given (REQ-RT-008, ADR-0545).
 *
 * <p>
 * The Java threads of a page take turns on its only thread: a task waiting for a file lets the loop run, a long
 * computation delays it. The thread gives its turn away after each task.
 * </p>
 */
final class WebWorkerPool implements WorkerPool
{
    /** Number of workers. */
    private static final int WORKERS = 1;

    /** Tasks not started. */
    private final Queue<WorkerTask> tasks = new ArrayDeque<>();
    /** Log sink. */
    private final LogSink logSink;
    /** Whether the thread runs. */
    private boolean running;
    /** Whether the pool is closed. */
    private boolean closed;

    /**
     * Creates the pool.
     *
     * @param logSink Told a task that fails.
     */
    WebWorkerPool(LogSink logSink)
    {
        super();
        this.logSink = logSink;
    }

    /**
     * Forgets the tasks not started, and refuses the next ones.
     */
    synchronized void close()
    {
        closed = true;
        tasks.clear();
    }

    @Override
    public synchronized void submit(WorkerTask task)
    {
        Checks.notNull(task, "Task");
        if (closed)
        {
            throw new IllegalStateException("The pool is closed");
        }
        tasks.add(task);
        if (!running)
        {
            running = true;
            final Thread thread = new Thread(this::run, "lionengine-worker");
            thread.setDaemon(true);
            thread.start();
        }
    }

    @Override
    public int getWorkerCount()
    {
        return WORKERS;
    }

    /**
     * Runs the tasks until none is left.
     */
    private void run()
    {
        WorkerTask task = next();
        while (task != null)
        {
            try
            {
                task.execute();
            }
            // CHECKSTYLE IGNORE LINE: IllegalCatch
            catch (final RuntimeException exception)
            {
                logSink.write(LogLevel.ERROR, "A worker task failed", exception);
            }
            Thread.yield();
            task = next();
        }
    }

    /**
     * Takes the next task.
     *
     * @return The task, {@code null} when none is left: the thread then ends.
     */
    private synchronized WorkerTask next()
    {
        final WorkerTask task = tasks.poll();
        running = task != null;
        return task;
    }
}
