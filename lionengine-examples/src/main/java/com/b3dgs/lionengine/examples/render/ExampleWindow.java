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
package com.b3dgs.lionengine.examples.render;

import java.util.Arrays;

import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.WindowAppearance;
import com.b3dgs.lionengine.platform.WindowIcon;

/**
 * Gives the window of the desktop examples a title and an icon, through the {@link WindowAppearance} capability of the
 * platform (REQ-PLATFORM-003, ADR-0139).
 *
 * <p>
 * The icon is a 32 by 32 square of the color of the moving rectangle, with a 4 pixels border. A game decodes its own
 * image with the decoders of {@code graphics} and gives the pixels the same way. A platform without a window of its own
 * has no such capability, and nothing is set.
 * </p>
 *
 * @since 11.0.0
 */
final class ExampleWindow
{
    /** Title of the window. */
    static final String TITLE = "LionEngine - moving rectangle";
    /** Side of the icon, in pixels. */
    static final int ICON_SIDE = 32;
    /** Width of the border of the icon, in pixels. */
    private static final int BORDER = 4;
    /** Color of the border. */
    private static final int DARK = 0xFF202020;
    /** Color of the inside. */
    private static final int LIGHT = 0xFFF0C030;

    /**
     * Sets the title and the icon of the window of a platform, if it has a window of its own.
     *
     * @param platform The platform.
     */
    static void apply(Platform platform)
    {
        final WindowAppearance appearance = platform.getCapability(WindowAppearance.class);
        if (appearance != null)
        {
            appearance.setTitle(TITLE);
            appearance.setIcon(createIcon());
        }
    }

    /**
     * Creates the icon.
     *
     * @return The icon.
     */
    static WindowIcon createIcon()
    {
        final int[] pixels = new int[ICON_SIDE * ICON_SIDE];
        Arrays.fill(pixels, DARK);
        for (int y = BORDER; y < ICON_SIDE - BORDER; y++)
        {
            Arrays.fill(pixels, y * ICON_SIDE + BORDER, y * ICON_SIDE + ICON_SIDE - BORDER, LIGHT);
        }
        return new WindowIcon(ICON_SIDE, ICON_SIDE, pixels);
    }

    /**
     * Private constructor.
     */
    private ExampleWindow()
    {
        throw new UnsupportedOperationException();
    }
}
