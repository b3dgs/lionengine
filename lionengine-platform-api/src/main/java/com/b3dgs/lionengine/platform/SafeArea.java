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
 * Capability of a platform whose system takes touch gestures of its own near the edges of the screen: the insets of
 * these gestures inside the output surface, which the touch controls of a game stay clear of
 * (ADR-0020).
 *
 * <p>
 * Looked up with {@code platform.getCapability(SafeArea.class)}: the Android platform ({@code platform-android})
 * provides it, from the system gesture insets of the window (the sides: back; the bottom: home; the top: the system
 * bars), and so does the iOS platform ({@code platform-ios}), from the safe area of its view (ADR-0543). The desktop
 * platforms ({@code platform-awt}, {@code platform-lwjgl}) and the headless platform return {@code null}: a game takes
 * an absent capability as a surface free to its edges.
 * </p>
 *
 * <p>
 * An inset is the part of the surface the gestures of a side cover, in device pixels, the unit of the surface size
 * ({@code Platform.getSurfaceWidth()}, {@code Platform.getSurfaceHeight()}): what the surface already leaves on that
 * side, such as the margin of a display cutout, is taken off. It is {@code 0} on a side where the system takes no
 * gesture, on every side below Android 10 (API 29), and until the platform has measured the window. The system still
 * gives the touches of these areas to the game until it recognizes its gesture: the insets tell where not to put a
 * control, they reserve nothing.
 * </p>
 *
 * <p>
 * {@link PresentationGeometry} converts the free part of the surface to logical-frame pixels, the bars around the
 * frame being counted; a bound outside the frame means that its side of the frame is free:
 * </p>
 *
 * <pre>
 * final PresentationGeometry geometry = platform.getPresentationGeometry();
 * final double left = Math.max(0.0, geometry.toLogicalX(area.getLeft()));
 * final double top = Math.max(0.0, geometry.toLogicalY(area.getTop()));
 * final double right = Math.min(platform.getLogicalWidth(),
 *                               geometry.toLogicalX(platform.getSurfaceWidth() - area.getRight()));
 * final double bottom = Math.min(platform.getLogicalHeight(),
 *                                geometry.toLogicalY(platform.getSurfaceHeight() - area.getBottom()));
 * </pre>
 *
 * <p>
 * The insets follow the device: a rotation, a resize, another screen mode or navigation mode changes them, without an
 * event in the inbox. A game reads them at each step, or when it lays its controls out. They change between two
 * iterations of the loop only, the four together. Threads: read on the runtime thread, at any time after the platform
 * is created. A read allocates nothing.
 * </p>
 *
 * @since 11.0.0
 */
public interface SafeArea
{
    /**
     * Returns the inset of the system gestures at the left edge of the surface.
     *
     * @return The width covered, in device pixels ({@code 0} or more).
     */
    int getLeft();

    /**
     * Returns the inset of the system gestures at the top edge of the surface.
     *
     * @return The height covered, in device pixels ({@code 0} or more).
     */
    int getTop();

    /**
     * Returns the inset of the system gestures at the right edge of the surface.
     *
     * @return The width covered, in device pixels ({@code 0} or more).
     */
    int getRight();

    /**
     * Returns the inset of the system gestures at the bottom edge of the surface.
     *
     * @return The height covered, in device pixels ({@code 0} or more).
     */
    int getBottom();
}
