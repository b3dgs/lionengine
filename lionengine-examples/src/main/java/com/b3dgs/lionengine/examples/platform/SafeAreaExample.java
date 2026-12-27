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
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.platform.SafeArea;

/**
 * Places a touch button in the bottom left corner of the frame, clear of the areas where the system takes the gestures
 * of its own navigation (ADR-0020).
 *
 * <p>
 * On a phone, a thumb that slides from the left edge goes back and one that slides from the bottom goes home: a button
 * there would leave the game instead of playing. The game looks the {@link SafeArea} capability up once: Android offers
 * it; the desktop and headless platforms do not, and the button then stays in the corner.
 * </p>
 *
 * <p>
 * The insets are in device pixels of the surface, which the presentation geometry converts to logical-frame pixels: a
 * bar beside the frame takes its part of the inset, and an inset that ends in the bar moves nothing. The position is
 * computed at each read, so that it follows a rotation or another navigation mode; the button is drawn and touched at
 * the same place.
 * </p>
 *
 * @since 11.0.0
 */
public final class SafeAreaExample
{
    /** Logical frame width in pixels. */
    public static final int WIDTH = 160;
    /** Logical frame height in pixels. */
    public static final int HEIGHT = 120;
    /** Side of the button, in logical-frame pixels. */
    public static final int SIZE = 32;

    /** The platform. */
    private final Platform platform;
    /** The safe area, {@code null} where the system takes no gesture. */
    private final SafeArea area;

    /**
     * Looks the safe area up; called on the runtime thread, before the start or while the loop runs.
     *
     * @param platform The platform.
     */
    public SafeAreaExample(Platform platform)
    {
        this.platform = platform;
        area = platform.getCapability(SafeArea.class);
    }

    /**
     * Returns the left edge of the button: the left edge of the frame, or the end of the gesture of the left side.
     *
     * @return The position in logical-frame pixels.
     */
    public double getX()
    {
        double left = 0.0;
        if (area != null)
        {
            final PresentationGeometry geometry = platform.getPresentationGeometry();
            left = Math.max(left, geometry.toLogicalX(area.getLeft()));
        }
        return left;
    }

    /**
     * Returns the top edge of the button, which stands on the bottom edge of the frame, or on the gesture of the
     * bottom.
     *
     * @return The position in logical-frame pixels, Y down.
     */
    public double getY()
    {
        double bottom = HEIGHT;
        if (area != null)
        {
            final PresentationGeometry geometry = platform.getPresentationGeometry();
            bottom = Math.min(bottom, geometry.toLogicalY((double) platform.getSurfaceHeight() - area.getBottom()));
        }
        return bottom - SIZE;
    }
}
