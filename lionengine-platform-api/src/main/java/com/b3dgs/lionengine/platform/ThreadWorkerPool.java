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

import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import com.b3dgs.lionengine.WorkerPool;
import com.b3dgs.lionengine.WorkerTask;

/**
 * Loading worker pool on a fixed number of threads, shared by the platforms that run their workers on plain Java
 * threads: the AWT, LWJGL and Android platforms (ADR-0019, ADR-0031, ADR-0040, ADR-0153, REQ-RT-004, REQ-RT-010).
 *
 * <p>
 * Daemon threads named {@code lionengine-worker-1}, {@code lionengine-worker-2}, and so on, started at the first
 * submissions, never before; tasks start in submission order. The platform that creates the pool owns it and closes
 * it when its loop ends: this class starts no thread on its own, only for the platform that submits to it.
 * </p>
 *
 * <p>
 * Threads: {@link #submit(WorkerTask)} from any thread; {@link #close()} from the thread that owns the platform.
 * </p>
 *
 * @since 11.0.0
 */
public final class ThreadWorkerPool implements WorkerPool
{
    /** Prefix of the worker thread names. */
    private static final String THREAD_PREFIX = "lionengine-worker-";

    /**
     * Creates a daemon worker thread.
     *
     * @param task The task of the thread.
     * @param threads The number of the last worker thread, increased.
     * @return The thread, not started.
     */
    private static Thread newThread(Runnable task, AtomicInteger threads)
    {
        final Thread thread = new Thread(task, THREAD_PREFIX + threads.incrementAndGet());
        thread.setDaemon(true);
        return thread;
    }

    /** Executor of the tasks. */
    private final ThreadPoolExecutor executor;
    /** Number of workers. */
    private final int workers;

    /**
     * Creates the pool; no thread is started before the first submission.
     *
     * @param workers The number of workers (positive).
     * @throws IllegalArgumentException If {@code workers} is not positive.
     */
    public ThreadWorkerPool(int workers)
    {
        if (workers <= 0)
        {
            throw new IllegalArgumentException("Workers must be positive: " + workers);
        }
        this.workers = workers;
        final AtomicInteger threads = new AtomicInteger();
        executor = new ThreadPoolExecutor(workers,
                                          workers,
                                          0L,
                                          TimeUnit.MILLISECONDS,
                                          new LinkedBlockingQueue<>(),
                                          task -> newThread(task, threads));
    }

    /**
     * Closes the pool: the queued tasks are dropped and the running ones interrupted; later submissions are refused.
     * Nothing if already closed.
     */
    public void close()
    {
        executor.shutdownNow();
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalStateException If the pool is closed.
     */
    @Override
    public void submit(WorkerTask task)
    {
        if (task == null)
        {
            throw new IllegalArgumentException("Task must not be null");
        }
        try
        {
            executor.execute(task::execute);
        }
        catch (final RejectedExecutionException exception)
        {
            throw new IllegalStateException("The pool is closed", exception);
        }
    }

    @Override
    public int getWorkerCount()
    {
        return workers;
    }
}
