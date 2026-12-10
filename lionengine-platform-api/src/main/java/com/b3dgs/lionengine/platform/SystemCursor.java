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
 * Capability of a platform with a window and a mouse cursor drawn by the system: whether that cursor is visible over
 * the content of the window (REQ-PLATFORM-004, ADR-0020, ADR-0272, ADR-0277).
 *
 * <p>
 * Looked up with {@code platform.getCapability(SystemCursor.class)}: the desktop platforms ({@code platform-awt},
 * {@code platform-lwjgl}) provide it; a platform without a system cursor, such as Android (a touch screen has none,
 * and a mouse plugged into a phone keeps its pointer), the libretro platform and the headless platform, return
 * {@code null}, and the game then draws no cursor of its own. A game that draws its own cursor hides the system one, so
 * that the player does not see two.
 * </p>
 *
 * <p>
 * Hidden, the system cursor is not drawn while it is over the content of the window, in every screen mode; over the
 * title bar, the borders and outside the window it shows as usual. The pointer is reported as before: absolute
 * positions, flagged outside beyond the presented frame; the cursor is not captured and gives no relative motion
 * (ADR-0129 decision 4, as superseded in part by ADR-0272), unless the game captures it with {@link PointerCapture}
 * (ADR-0306).
 * </p>
 *
 * <p>
 * Timing: {@link #setVisible(boolean)} may be called before {@code Platform.start}, when the value is applied as the
 * window opens, and while the loop runs, when it is applied at the next frame boundary without blocking the loop. The
 * value is kept when the screen mode changes and when the platform makes its window again. It is not part of the
 * display request: it has no fallback and no effective result. Threads: the runtime thread.
 * </p>
 *
 * @since 11.0.0
 */
public interface SystemCursor
{
    /**
     * Shows or hides the system cursor over the content of the window. Giving the value already set changes nothing.
     *
     * @param visible {@code true} to show it, {@code false} to hide it.
     */
    void setVisible(boolean visible);

    /**
     * Tells whether the system cursor is to be shown, as last given.
     *
     * @return {@code true} until {@link #setVisible(boolean)} hides it, then the value last given.
     */
    boolean isVisible();
}
