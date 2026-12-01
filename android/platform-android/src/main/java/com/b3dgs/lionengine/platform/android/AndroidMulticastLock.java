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
package com.b3dgs.lionengine.platform.android;

import android.content.Context;
import android.net.wifi.WifiManager;

import com.b3dgs.lionengine.platform.MulticastLock;

/**
 * Wi-Fi multicast lock of an Android device, the {@link MulticastLock} capability of the Android platform: while held,
 * the device receives the broadcast information requests of a {@code Discovery} (REQ-NET-013, ADR-0020, ADR-0039
 * section 11, ADR-0110).
 *
 * <p>
 * Wraps a {@code WifiManager.MulticastLock} (API 4) of the application context, created not reference-counted, so that
 * {@link #acquire()} on a held lock and {@link #release()} on a released one change nothing. The manifest of this
 * module declares {@code android.permission.CHANGE_WIFI_MULTICAST_STATE}, merged into the game's manifest. The Android
 * platform object returns it from {@code getCapability(MulticastLock.class)}; until that object exists (Android
 * frontend, roadmap Phase 4), {@link #create(Context)} gives it. Threads: the runtime thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class AndroidMulticastLock implements MulticastLock
{
    /** Tag of the lock, shown by the system tools ({@code dumpsys wifi}). */
    public static final String TAG = "lionengine";

    /**
     * Creates the multicast lock of the device, released.
     *
     * @param context A context of the game (never {@code null}); its application context is used, so that the lock
     *            does not keep an activity alive.
     * @return The lock, or {@code null} if the device has no Wi-Fi service (then it needs no lock).
     * @throws IllegalArgumentException If {@code context} is {@code null}.
     */
    public static AndroidMulticastLock create(Context context)
    {
        if (context == null)
        {
            throw new IllegalArgumentException("Missing context");
        }
        final Object service = context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        AndroidMulticastLock lock = null;
        if (service instanceof final WifiManager manager)
        {
            lock = new AndroidMulticastLock(manager);
        }
        return lock;
    }

    /** Lock of the Wi-Fi service. */
    private final WifiManager.MulticastLock lock;

    /**
     * Creates the lock.
     *
     * @param manager The Wi-Fi service.
     */
    private AndroidMulticastLock(WifiManager manager)
    {
        lock = manager.createMulticastLock(TAG);
        lock.setReferenceCounted(false);
    }

    @Override
    public void acquire()
    {
        if (!lock.isHeld())
        {
            lock.acquire();
        }
    }

    @Override
    public void release()
    {
        if (lock.isHeld())
        {
            lock.release();
        }
    }

    @Override
    public boolean isHeld()
    {
        return lock.isHeld();
    }
}
