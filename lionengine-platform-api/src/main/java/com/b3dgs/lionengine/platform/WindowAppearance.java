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
 * Capability of a platform with a window of its own: the title and the icon of that window (REQ-PLATFORM-003,
 * ADR-0020, ADR-0139).
 *
 * <p>
 * Looked up with {@code platform.getCapability(WindowAppearance.class)}: the desktop platforms ({@code platform-awt},
 * {@code platform-lwjgl}) provide it; a platform without a window of its own, such as Android, which takes the title
 * and the icon from the manifest, and the headless platform return {@code null}, and the game then has nothing to do.
 * It is not part of the display request: a title and an icon have no fallback and no effective result.
 * </p>
 *
 * <p>
 * Timing: both may be called before {@code Platform.start}, when the value is applied as the window is created, and
 * while the loop runs, when it is applied at the next frame boundary without blocking the loop. Threads: the runtime
 * thread. The title and the icon are best effort, documented per platform: the icon is ignored where the window system
 * has no per-window icon (macOS, which takes it from the application bundle, and Wayland), and that is not an error.
 * </p>
 *
 * <p>
 * A window always has an icon: until the game sets its own, it shows the engine icon,
 * {@link WindowIcon#getEngineIcon()} (ADR-0187).
 * </p>
 *
 * @since 11.0.0
 */
public interface WindowAppearance
{
    /**
     * Sets the title of the window.
     *
     * @param title The title, possibly empty (never {@code null}).
     * @throws IllegalArgumentException If the title is {@code null}.
     */
    void setTitle(String title);

    /**
     * Returns the title last given.
     *
     * @return The title, the empty string until one is set.
     */
    String getTitle();

    /**
     * Sets the icon of the window.
     *
     * @param icon The icon (never {@code null}).
     * @throws IllegalArgumentException If the icon is {@code null}.
     */
    void setIcon(WindowIcon icon);

    /**
     * Returns the icon last given.
     *
     * @return The icon, the engine icon {@link WindowIcon#getEngineIcon()} until one is set (never {@code null}).
     */
    WindowIcon getIcon();
}
