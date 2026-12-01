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

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Binds {@link MulticastLockContract} to {@link FakeMulticastLock}, and tests the count of its acquisitions
 * (ADR-0110).
 */
final class FakeMulticastLockTest extends MulticastLockContract
{
    @Override
    protected MulticastLock createLock()
    {
        return new FakeMulticastLock();
    }

    /**
     * Only a change from released to held counts as an acquisition.
     */
    @Test
    void testAcquisitions()
    {
        final FakeMulticastLock lock = new FakeMulticastLock();
        lock.acquire();
        lock.acquire();
        lock.release();
        lock.acquire();

        assertEquals(2, lock.getAcquisitions());
    }
}
