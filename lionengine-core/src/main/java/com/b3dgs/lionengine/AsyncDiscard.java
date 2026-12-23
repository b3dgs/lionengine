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
package com.b3dgs.lionengine;

/**
 * Receiver of the result of an asynchronous load that its completion will never get, so that a result holding more than
 * Java memory, such as an open stream or a native decoder, is freed (ADR-0473, REQ-RT-004).
 *
 * <p>
 * The result of a work goes to one of the two, once: to the {@link AsyncCompletion} of a request still {@link
 * AsyncState#PENDING} at its delivery, or here when the request was cancelled before it, or when the inbox never
 * accepted the result. A work that failed has no result, so nothing is discarded; a completion that fails keeps the
 * charge of the result it was given.
 * </p>
 *
 * <p>
 * Threads: called on the runtime thread, at the inbox delivery of a cancelled request, or during the submission when
 * the pool has no worker and the inbox refused the result. When the pool is closed while its worker still waits for a
 * full inbox, it is called on that worker: it frees the result and touches no engine state.
 * </p>
 *
 * @param <R> The type of the result of the work.
 * @since 11.0.0
 */
@FunctionalInterface
public interface AsyncDiscard<R>
{
    /**
     * Frees a result no completion will get. It must not throw: nothing reports its failure to the code that made the
     * request.
     *
     * @param result The result of the work (never {@code null}).
     */
    void discard(R result);
}
