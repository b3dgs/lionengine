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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Contract suite of {@link MulticastLock} (REQ-NET-013, ADR-0020, ADR-0045, ADR-0110).
 *
 * <p>
 * Published in the {@code platform-api} test JAR: an implementation binds it by extending this class and creating a
 * released lock. The Android implementation runs the same rules in the device test {@code MulticastLockTest} (JUnit 4
 * on the emulator).
 * </p>
 *
 * @since 11.0.0
 */
public abstract class MulticastLockContract
{
    /**
     * Creates the lock under test, released.
     *
     * @return The lock.
     */
    protected abstract MulticastLock createLock();

    /**
     * A new lock is released; {@link MulticastLock#acquire()} holds it until {@link MulticastLock#release()}.
     */
    @Test
    void testAcquireRelease()
    {
        final MulticastLock lock = createLock();
        assertFalse(lock.isHeld());

        lock.acquire();
        assertTrue(lock.isHeld());

        lock.release();
        assertFalse(lock.isHeld());

        lock.acquire();
        assertTrue(lock.isHeld());
        lock.release();
    }

    /**
     * The lock is not counted: a second acquire changes nothing and one release ends the hold; a release of a released
     * lock changes nothing.
     */
    @Test
    void testNotCounted()
    {
        final MulticastLock lock = createLock();
        lock.release();
        assertFalse(lock.isHeld());

        lock.acquire();
        lock.acquire();
        assertTrue(lock.isHeld());

        lock.release();
        assertFalse(lock.isHeld());
        lock.release();
        assertFalse(lock.isHeld());
    }
}
