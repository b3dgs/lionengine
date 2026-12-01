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

/**
 * Capability of a platform whose device receives broadcast datagrams only while a lock is held: the Wi-Fi multicast
 * lock of Android ({@code WifiManager.MulticastLock}), so that a hosting device receives the information requests
 * that a {@code Discovery} broadcasts on the local network (REQ-NET-013, ADR-0020, ADR-0039 section 11, ADR-0110).
 *
 * <p>
 * Looked up with {@code platform.getCapability(MulticastLock.class)}: {@code platform-android} provides it; a platform
 * whose device receives broadcasts without a lock, such as the desktop ({@code platform-awt}), returns {@code null},
 * and the game then has nothing to do. The game acquires the lock while it hosts a server that players find by
 * discovery, and releases it when the server closes, because holding it costs battery: the device wakes for every
 * broadcast and multicast packet of the network. Only the hosting device needs it; a discovering device receives the
 * answers addressed to it without the lock.
 * </p>
 *
 * <p>
 * Not counted: {@link #acquire()} on a held lock and {@link #release()} on a released one change nothing, so that one
 * release always ends the hold. Threads: the runtime thread. The Android implementation declares the permission
 * {@code android.permission.CHANGE_WIFI_MULTICAST_STATE} (normal, granted at installation) in its manifest.
 * </p>
 *
 * @since 11.0.0
 */
public interface MulticastLock
{
    /**
     * Holds the lock: the device receives broadcast and multicast datagrams until {@link #release()}. Nothing if
     * already held.
     */
    void acquire();

    /**
     * Releases the lock. Nothing if not held.
     */
    void release();

    /**
     * Tells whether the lock is held.
     *
     * @return {@code true} between {@link #acquire()} and {@link #release()}.
     */
    boolean isHeld();
}
