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
package com.b3dgs.lionengine.showcase.demos.app;

import com.b3dgs.lionengine.showcase.DesktopLauncher;
import com.b3dgs.lionengine.showcase.GameIcon;

/**
 * Launcher of the technical demos on the desktop, with the launch arguments of {@link DesktopLauncher}.
 *
 * @since 11.0.0
 */
public final class TechDemos
{
    /** Title of the window. */
    public static final String TITLE = "LionEngine Tech Demos";

    /**
     * Private constructor.
     */
    private TechDemos()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs the demos.
     *
     * @param arguments The launch arguments.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String... arguments)
    {
        DesktopLauncher.launch(arguments,
                               DesktopLauncher.createOptions(TITLE, Game.WIDTH, Game.HEIGHT, GameIcon.load(Game.class)),
                               Game::create);
    }
}
