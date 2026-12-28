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

import java.util.concurrent.CountDownLatch;

import com.b3dgs.lionengine.WorkerTask;

/**
 * Task that counts down, then fails when asked.
 */
final class CountTask implements WorkerTask
{
    /** Counted down by the execution. */
    private final CountDownLatch latch;
    /** Thrown by the execution, or {@code null}. */
    private final RuntimeException failure;

    /**
     * Creates the task.
     *
     * @param latch The latch counted down.
     * @param failure The exception thrown, or {@code null}.
     */
    CountTask(CountDownLatch latch, RuntimeException failure)
    {
        super();
        this.latch = latch;
        this.failure = failure;
    }

    @Override
    public void execute()
    {
        latch.countDown();
        if (failure != null)
        {
            throw failure;
        }
    }
}
