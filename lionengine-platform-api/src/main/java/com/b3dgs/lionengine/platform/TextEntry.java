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
 * Capability of a platform on which a player types a text: the input method of the system, and the on-screen keyboard
 * of a device that has one (REQ-PLATFORM-010, ADR-0020, ADR-0550).
 *
 * <p>
 * Looked up with {@code platform.getCapability(TextEntry.class)}: the desktop platforms ({@code platform-awt}, {@code
 * platform-lwjgl}), the Android platform ({@code platform-android}) and the web platform ({@code platform-web}) provide
 * it. The headless platform and the others return {@code null}: the player then types with a keyboard alone, or not at
 * all.
 * </p>
 *
 * <p>
 * The game calls {@link #start()} when a field opens or is touched, and {@link #stop()} when it closes. In between, the
 * input method composes: the characters it accepts arrive as the typed text of the input state, and the ones it still
 * composes as its composition, both of {@code input-api}. The keys of a physical keyboard give their characters whether
 * the entry is started or not. The enter key of an on-screen keyboard is a press and a release of the enter key.
 * </p>
 *
 * <p>
 * The on-screen keyboard shows when the entry starts on Android, unless the system knows it is not needed, for example
 * with a physical keyboard. In a web page the browser may want an action of the player first: the keyboard then shows
 * at the next touch of the canvas. The player closes it with the gesture of the system, which does not stop the entry:
 * {@link #start()} again, at the next touch of the field, shows it again.
 * </p>
 *
 * <p>
 * The keyboard covers the bottom of the surface without resizing it: {@link #getCoveredHeight()} tells how much, so
 * that the game keeps the field above it. {@link PresentationGeometry} converts it to the logical frame:
 * </p>
 *
 * <pre>
 * final PresentationGeometry geometry = platform.getPresentationGeometry();
 * final double visible = Math.min(platform.getLogicalHeight(),
 *                                 geometry.toLogicalY(platform.getSurfaceHeight() - entry.getCoveredHeight()));
 * </pre>
 *
 * <p>
 * Threads: the runtime thread, at any time after the platform is created; the system is asked without blocking the
 * loop, and what is asked before the start of the platform applies as it opens. Reading allocates nothing.
 * </p>
 *
 * @since 11.0.0
 */
public interface TextEntry
{
    /**
     * Starts the entry of a text, or shows the on-screen keyboard again when it is already started.
     */
    void start();

    /**
     * Stops the entry: hides the on-screen keyboard and drops what the input method composes. No effect if not started.
     */
    void stop();

    /**
     * Tells whether the entry is started, as last asked.
     *
     * @return {@code true} from {@link #start()} to {@link #stop()}.
     */
    boolean isStarted();

    /**
     * Tells where the caret of the field is, so that the system shows the choices of the input method beside it. Given
     * when the field opens and when the caret moves; the top left corner of the frame until then.
     *
     * @param x The left edge of the caret, in pixels of the logical frame.
     * @param y The top edge of the caret, in pixels of the logical frame, Y down.
     * @param height The height of the caret, in pixels of the logical frame (zero or more).
     * @throws IllegalArgumentException If a value is not finite, or the height is negative.
     */
    void setCaret(double x, double y, double height);

    /**
     * Returns the height the on-screen keyboard covers at the bottom of the surface.
     *
     * @return The height in device pixels, {@code 0} while no keyboard covers the surface.
     */
    int getCoveredHeight();
}
