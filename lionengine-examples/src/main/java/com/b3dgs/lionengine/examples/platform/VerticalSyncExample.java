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
package com.b3dgs.lionengine.examples.platform;

import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.VerticalSync;

/**
 * Turns the vertical synchronization on or off from a settings menu, on any platform (REQ-DISPLAY-013, ADR-0525).
 *
 * <p>
 * The menu shows the entry only where the player has a choice, reads what is in effect, and changes this one setting of
 * the request in force. A game that wants a value from its first frame gives it to the request of its
 * {@code LaunchOptions}. The game saves the choice of the player itself.
 * </p>
 *
 * @since 11.0.0
 */
public final class VerticalSyncExample
{
    /**
     * Private constructor.
     */
    private VerticalSyncExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Tells whether the menu offers the setting.
     *
     * @param platform The platform.
     * @return {@code true} if the platform can turn the vertical synchronization on and off.
     */
    public static boolean isOffered(Platform platform)
    {
        return platform.isVerticalSyncSupported(VerticalSync.ON) && platform.isVerticalSyncSupported(VerticalSync.OFF);
    }

    /**
     * Tells what the menu shows.
     *
     * @param platform The platform.
     * @return {@code true} if the vertical synchronization is in effect.
     */
    public static boolean isOn(Platform platform)
    {
        return platform.getEffectiveResult().effective().verticalSync() == VerticalSync.ON;
    }

    /**
     * Changes the setting, from the next frame.
     *
     * @param platform The platform.
     * @param enabled {@code true} to wait for the screen before each frame is shown.
     */
    public static void set(Platform platform, boolean enabled)
    {
        platform.apply(platform.getDisplayRequest().withVerticalSync(enabled ? VerticalSync.ON : VerticalSync.OFF));
    }
}
