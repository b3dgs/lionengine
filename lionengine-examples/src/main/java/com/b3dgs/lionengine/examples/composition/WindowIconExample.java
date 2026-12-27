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
package com.b3dgs.lionengine.examples.composition;

import com.b3dgs.lionengine.composition.LaunchOptions;
import com.b3dgs.lionengine.composition.WindowIcons;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The launch options of a game whose window shows a packaged image as its icon ({@link WindowIcons}, REQ-PLATFORM-003).
 *
 * <p>
 * The icon is read before the window opens, so that the window shows it at once. A real game packages an image of 64
 * by 64 pixels; here it is the sprite of the hero of {@link PlatformGameExample}.
 * </p>
 *
 * @since 11.0.0
 */
public final class WindowIconExample
{
    /** Title of the window. */
    public static final String TITLE = "LionEngine - hills";

    /**
     * Creates the options, to give to the launcher of the desktop.
     *
     * @param resources The resources, from {@link PlatformGameExample#createResources()}.
     * @return The options, with the title and the icon of the game.
     */
    public static LaunchOptions createOptions(Resources resources)
    {
        return LaunchOptions.of(TITLE, PlatformGameExample.WIDTH, PlatformGameExample.HEIGHT)
                            .withIcon(WindowIcons.load(resources, HillsFiles.HERO));
    }

    /**
     * Private constructor.
     */
    private WindowIconExample()
    {
        throw new UnsupportedOperationException();
    }
}
