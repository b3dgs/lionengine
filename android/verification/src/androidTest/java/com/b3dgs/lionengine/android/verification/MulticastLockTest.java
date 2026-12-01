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
package com.b3dgs.lionengine.android.verification;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;

import android.content.Context;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.b3dgs.lionengine.platform.MulticastLock;
import com.b3dgs.lionengine.platform.android.AndroidMulticastLock;

/**
 * Runs the Wi-Fi multicast lock capability of {@code platform-android} on Android API 21 (ADR-0110): created from the
 * context of the application, released at first, held after {@code acquire()} until {@code release()}, neither counted
 * nor failing when acquired twice or released twice, and acquired again. The rules are those of the JVM contract
 * {@code MulticastLockContract} of the {@code platform-api} test JAR. The permission
 * {@code android.permission.CHANGE_WIFI_MULTICAST_STATE} comes from the manifest of {@code platform-android}; without
 * it the system refuses {@code acquire()} with a {@code SecurityException}.
 */
@RunWith(AndroidJUnit4.class)
public final class MulticastLockTest
{
    /**
     * The lock of the device follows the capability contract.
     */
    @Test
    public void testLock()
    {
        final Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        final MulticastLock lock = AndroidMulticastLock.create(context);
        assertNotNull(lock);
        try
        {
            assertFalse(lock.isHeld());
            lock.acquire();
            assertTrue(lock.isHeld());
            lock.acquire();
            assertTrue(lock.isHeld());
            lock.release();
            assertFalse(lock.isHeld());
            lock.release();
            assertFalse(lock.isHeld());
            lock.acquire();
            assertTrue(lock.isHeld());
        }
        finally
        {
            lock.release();
        }
        assertFalse(lock.isHeld());
    }

    /**
     * A missing context is refused.
     */
    @Test
    public void testMissingContext()
    {
        assertThrows(IllegalArgumentException.class, () -> AndroidMulticastLock.create(null));
    }
}
