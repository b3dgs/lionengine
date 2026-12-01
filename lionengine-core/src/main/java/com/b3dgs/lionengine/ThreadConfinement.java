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

import java.util.concurrent.atomic.AtomicReference;

/**
 * Check that an object is used on one thread only, the runtime thread, for the caches of the consuming modules
 * (ADR-0018, ADR-0055, ADR-0119, REQ-RT-003).
 *
 * <p>
 * The owner is the thread of the first {@link #check()}, not the thread that created the object: the application
 * creates its caches while wiring the game (ADR-0040), then the platform runs the loop on the runtime thread, where
 * the first cache operation happens. Every later check on another thread throws an {@link IllegalStateException}
 * naming both threads, so that a cache touched by a loading worker or a platform thread fails at once instead of
 * corrupting its state.
 * </p>
 *
 * <p>
 * Hand-off (ADR-0119): the owner changes only once its thread has ended. A check on another thread while the owner is
 * alive throws; a check after the owner thread has terminated makes the calling thread the owner. Once the platform has
 * ended its runtime thread (the desktop platform joins it before {@code start} returns, the Android platform ends its
 * GL thread when the activity is destroyed), the game can therefore clear its scenes and release its cached content on
 * the thread that started the platform. The end of a thread happens-before any thread that sees it ended (Java Language
 * Specification 17.4.5), so the new owner sees every change of the former one; two threads cannot use the object at
 * the same time.
 * </p>
 *
 * <p>
 * Configuration (ADR-0119): {@link #checkConfiguration()}, called by the configuration of a cache such as the
 * registration of a decoder, accepts any thread while the object has no owner, without binding it, so that the game
 * configures its caches while wiring it and the runtime thread still becomes the owner at the first use; once the
 * object has an owner, it checks as {@link #check()}.
 * </p>
 *
 * <p>
 * Threads: {@link #check()} may be called from any thread, that is its purpose. Once the owner is known, a check by
 * the owner costs one volatile read and a comparison and allocates nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class ThreadConfinement
{
    /** Error message of a use on another thread: object name. */
    private static final String ERROR_THREAD = " used on the thread ";
    /** Error message of a use on another thread: owner. */
    private static final String ERROR_OWNER = ", but it belongs to the thread ";
    /** Error message of a use on another thread: rule. */
    private static final String ERROR_RULE = " (runtime thread only, ADR-0018)";

    /** Name of the confined object, for the messages. */
    private final String name;
    /** The owner thread, {@code null} until the first check. */
    private final AtomicReference<Thread> owner = new AtomicReference<>();

    /**
     * Creates the check of an object; the owner is the thread of the first {@link #check()}.
     *
     * @param name The name of the confined object, for the messages, for example {@code "ImageCache"} (never
     *            {@code null}).
     * @throws IllegalArgumentException If the name is {@code null}.
     */
    public ThreadConfinement(String name)
    {
        super();

        if (name == null)
        {
            throw new IllegalArgumentException("Name must not be null");
        }
        this.name = name;
    }

    /**
     * Checks a configuration call, such as the registration of a decoder: accepted on any thread while the object has
     * no owner, without making the calling thread the owner; afterwards, the same check as {@link #check()}.
     *
     * @throws IllegalStateException If another thread, still alive, owns the object.
     */
    public void checkConfiguration()
    {
        if (owner.get() != null)
        {
            check();
        }
    }

    /**
     * Checks that the calling thread owns the object; the first call makes the calling thread the owner, and so does a
     * call after the owner thread has ended.
     *
     * @throws IllegalStateException If another thread, still alive, owns the object.
     */
    public void check()
    {
        final Thread current = Thread.currentThread();
        Thread bound = owner.get();
        while (bound != current)
        {
            if (bound != null && bound.isAlive())
            {
                throw new IllegalStateException(name
                                                + ERROR_THREAD
                                                + current.getName()
                                                + ERROR_OWNER
                                                + bound.getName()
                                                + ERROR_RULE);
            }
            if (owner.compareAndSet(bound, current))
            {
                return;
            }
            bound = owner.get();
        }
    }
}
