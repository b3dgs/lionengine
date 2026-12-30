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
package com.b3dgs.lionengine.showcase.coast.app;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.showcase.MenuOption;

/**
 * The options of the menu by name, for the tests: each is the option of {@link MenuScene#PAGES} with its label.
 */
final class Options
{
    /** How hard a run is, a gameplay setting of the main page. */
    static final MenuOption<Game> DIFFICULTY = find("option.difficulty");
    /** The score to beat, read from the website. */
    static final MenuOption<Game> TARGET = find("option.target");
    /** Starts a run. */
    static final MenuOption<Game> PLAY = find("option.play");
    /** Opens the options page. */
    static final MenuOption<Game> OPTIONS = find("option.options");
    /** Quits the game. */
    static final MenuOption<Game> QUIT = find("option.quit");
    /** The screen mode. */
    static final MenuOption<Game> DISPLAY = find("option.display");
    /** The resolution of the window or of the full screen. */
    static final MenuOption<Game> RESOLUTION = find("option.resolution");
    /** The CRT filter, where the platform offers it. */
    static final MenuOption<Game> CRT = find("option.crt");
    /** The music volume. */
    static final MenuOption<Game> MUSIC = find("option.music");
    /** The effects volume. */
    static final MenuOption<Game> EFFECTS = find("option.effects");
    /** The rumble of the gamepad. */
    static final MenuOption<Game> RUMBLE = find("option.rumble");
    /** The language. */
    static final MenuOption<Game> LANGUAGE = find("option.language");
    /** Goes back to the main page. */
    static final MenuOption<Game> BACK = find("option.back");

    /**
     * Returns the first option of the pages with a label.
     *
     * @param label The key of the text of the label.
     * @return The option.
     */
    private static MenuOption<Game> find(String label)
    {
        for (final MenuOption<Game> option : all())
        {
            if (option.label().equals(label))
            {
                return option;
            }
        }
        throw new IllegalArgumentException(label);
    }

    /**
     * Returns every option of the menu, page after page.
     *
     * @return The options.
     */
    static List<MenuOption<Game>> all()
    {
        final List<MenuOption<Game>> options = new ArrayList<>();
        MenuScene.PAGES.forEach(options::addAll);
        return options;
    }

    /**
     * Tells whether an option is on the main page.
     *
     * @param option The option.
     * @return {@code true} on the main page, {@code false} on the options page.
     */
    static boolean isMain(MenuOption<Game> option)
    {
        return MenuScene.PAGES.get(MenuScene.MAIN).contains(option);
    }

    /**
     * Private constructor.
     */
    private Options()
    {
        throw new UnsupportedOperationException();
    }
}
