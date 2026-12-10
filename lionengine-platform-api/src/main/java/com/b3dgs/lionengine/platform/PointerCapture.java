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
 * Capability of a platform with a window and a mouse: captures the pointer to the game, so that it cannot leave the
 * window, and reports its relative motion (REQ-PLATFORM-004, ADR-0020, ADR-0306).
 *
 * <p>
 * Looked up with {@code platform.getCapability(PointerCapture.class)}: the desktop platforms ({@code platform-awt},
 * {@code platform-lwjgl}) provide it; a platform without a mouse pointer of its own, such as Android (a touch screen),
 * the libretro platform and the headless platform, return {@code null}, and the game keeps reading the absolute
 * positions of its input.
 * </p>
 *
 * <p>
 * Captured, the system cursor is not drawn over the window and is held inside it while the window has the focus,
 * whatever {@link SystemCursor} asks; the motion of the mouse is accumulated, in device pixels (the unit of the
 * positions the platform gives its input adapter; {@code PresentationGeometry} converts it to logical-frame pixels),
 * and read with {@link #takeMotionX()} and {@link #takeMotionY()}. While captured, the absolute positions of the
 * input have no meaning for the game: they may be virtual or brought back to the middle of the window. Released, the
 * pointer moves freely again, the system cursor shows as {@link SystemCursor} last asked, and no motion is
 * accumulated. A game captures the pointer only while it plays, and releases it on its pause, its menu and its end, so
 * that the player always gets the pointer back with the key that leaves the play (such as {@code ESCAPE}).
 * </p>
 *
 * <p>
 * Timing: {@link #setCaptured(boolean)} may be called before {@code Platform.start}, when the value is applied as the
 * window opens, and while the loop runs, when it is applied at the next frame boundary or on the event thread of the
 * window, without blocking the loop. The value is kept when the screen mode changes. It is not part of the display
 * request. Threads: any; the implementations are thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public interface PointerCapture
{
    /**
     * Captures or releases the pointer. Giving the value already set changes nothing; releasing forgets the motion not
     * taken.
     *
     * @param captured {@code true} to capture it, {@code false} to release it.
     */
    void setCaptured(boolean captured);

    /**
     * Tells whether the pointer is to be captured, as last given.
     *
     * @return {@code false} until {@link #setCaptured(boolean)} captures it, then the value last given.
     */
    boolean isCaptured();

    /**
     * Returns the horizontal motion of the mouse accumulated while captured since the last call, and forgets it.
     *
     * @return The motion in device pixels, positive to the right, {@code 0} when released or without motion.
     */
    double takeMotionX();

    /**
     * Returns the vertical motion of the mouse accumulated while captured since the last call, and forgets it.
     *
     * @return The motion in device pixels, positive down, {@code 0} when released or without motion.
     */
    double takeMotionY();
}
