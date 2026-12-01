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

import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import com.b3dgs.lionengine.WorkerPool;
import com.b3dgs.lionengine.WorkerTask;

/**
 * Loading worker pool of the LWJGL platform: daemon threads named {@code lionengine-worker-N}, started at the first
 * submissions, closed with the loop (ADR-0019, ADR-0031, ADR-0040).
 */
final class LwjglWorkerPool implements WorkerPool
{
    /** Prefix of the worker thread names. */
    private static final String PREFIX = "lionengine-worker-";

    /** Number of workers. */
    private final int workers;
    /** Executor of the tasks. */
    private final ExecutorService executor;

    /**
     * Creates the pool; its threads start with the first submissions.
     *
     * @param workers The number of workers (positive).
     */
    LwjglWorkerPool(int workers)
    {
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
     * Creates a daemon worker thread.
     *
     * @param task The task of the thread.
     * @param threads The number of the last worker thread, increased.
     * @return The thread, not started.
     */
    private static Thread newThread(Runnable task, AtomicInteger threads)
    {
        final Thread thread = new Thread(task, PREFIX + threads.incrementAndGet());
        thread.setDaemon(true);
        return thread;
    }

    /**
     * Closes the pool: the queued tasks are dropped and the running ones interrupted; later submissions are refused.
     */
    void close()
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
            throw new IllegalStateException("The worker pool is closed", exception);
        }
    }

    @Override
    public int getWorkerCount()
    {
        return workers;
    }
}
