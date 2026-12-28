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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import com.b3dgs.lionengine.LogLevel;

/**
 * Test the worker of the web (REQ-RT-005, ADR-0545).
 */
@Timeout(30)
final class WebWorkerPoolTest
{
    /**
     * The tasks all run, one that fails is logged and stops no other, and the worker starts again after a rest.
     *
     * @throws InterruptedException Never.
     */
    @Test
    void testTasks() throws InterruptedException
    {
        final List<Throwable> logged = new CopyOnWriteArrayList<>();
        final WebWorkerPool pool = new WebWorkerPool((level, message, error) ->
        {
            assertEquals(LogLevel.ERROR, level);
            logged.add(error);
        });
        assertEquals(1, pool.getWorkerCount());
        final RuntimeException failure = new IllegalStateException("test");
        for (int round = 0; round < 3; round++)
        {
            final CountDownLatch latch = new CountDownLatch(3);
            pool.submit(new CountTask(latch, null));
            pool.submit(new CountTask(latch, failure));
            pool.submit(new CountTask(latch, null));
            latch.await();
            assertEquals(round + 1, logged.size());
            assertSame(failure, logged.get(round));
        }
        assertThrows(IllegalArgumentException.class, () -> pool.submit(null));
        pool.close();
        final CountTask late = new CountTask(new CountDownLatch(1), null);
        assertThrows(IllegalStateException.class, () -> pool.submit(late));
    }
}
