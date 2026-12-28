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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * Test the task of the web that gives its result to the thread that waits (ADR-0545).
 */
@Timeout(30)
final class TFutureTaskTest
{
    /**
     * The work runs once, and its result is waited for.
     *
     * @throws InterruptedException Never.
     * @throws ExecutionException Never.
     */
    @Test
    void testResult() throws InterruptedException, ExecutionException
    {
        final AtomicInteger runs = new AtomicInteger();
        final TFutureTask<Integer> task = new TFutureTask<>(() -> Integer.valueOf(runs.incrementAndGet()));
        assertFalse(task.isDone());
        final Thread thread = new Thread(task);
        thread.start();
        assertEquals(1, task.get().intValue());
        thread.join();
        task.run();
        assertTrue(task.isDone());
        assertEquals(1, task.get().intValue());
        assertEquals(1, runs.get());
    }

    /**
     * The failure of the work is the cause of the exception of the reader.
     */
    @Test
    void testFailure()
    {
        final IllegalStateException failure = new IllegalStateException("test");
        final TFutureTask<String> task = new TFutureTask<>(() ->
        {
            throw failure;
        });
        task.run();
        assertSame(failure, assertThrows(ExecutionException.class, task::get).getCause());
        assertThrows(NullPointerException.class, () -> new TFutureTask<String>(null));
    }
}
