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

import java.util.concurrent.ExecutionException;

/**
 * {@code java.util.concurrent.Future} in the browser: a result given later.
 *
 * @param <V> The type of the result.
 * @since 11.0.0
 */
public interface TFuture<V>
{
    /**
     * Tells whether the work ended.
     *
     * @return {@code true} once it gave a result or failed.
     */
    boolean isDone();

    /**
     * Waits for the end of the work.
     *
     * @return The result.
     * @throws InterruptedException If the thread is interrupted while it waits.
     * @throws ExecutionException If the work failed.
     */
    V get() throws InterruptedException, ExecutionException;
}
