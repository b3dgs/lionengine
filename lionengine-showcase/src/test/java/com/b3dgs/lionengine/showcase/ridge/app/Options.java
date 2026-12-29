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
package com.b3dgs.lionengine.showcase.ridge.app;

import java.util.List;

import com.b3dgs.lionengine.showcase.MenuOption;

/**
 * The options of the menu, by name, for the tests.
 */
final class Options
{
    /** Who plays. */
    static final MenuOption<Game> MODE = get(MenuPages.MAIN, 0);
    /** How well the computer plays. */
    static final MenuOption<Game> SKILL = get(MenuPages.MAIN, 1);
    /** The landscape. */
    static final MenuOption<Game> LAND = get(MenuPages.MAIN, 2);
    /** Starts a match. */
    static final MenuOption<Game> PLAY = get(MenuPages.MAIN, MenuPages.PLAY_ROW);
    /** Opens the options. */
    static final MenuOption<Game> OPTIONS = get(MenuPages.MAIN, 6);
    /** Match between two machines. */
    static final MenuOption<Game> NETWORK = get(MenuPages.MAIN, 4);
    /** Last match. */
    static final MenuOption<Game> REPLAY = get(MenuPages.MAIN, 5);
    /** Wait for an opponent. */
    static final MenuOption<Game> HOST = get(MenuPages.NETWORK, 0);
    /** First game found. */
    static final MenuOption<Game> JOIN = get(MenuPages.NETWORK, 1);
    /** Quits the game. */
    static final MenuOption<Game> QUIT = get(MenuPages.MAIN, 7);
    /** The CRT. */
    static final MenuOption<Game> CRT = get(MenuPages.OPTIONS, 2);
    /** The volume of the music. */
    static final MenuOption<Game> MUSIC = get(MenuPages.OPTIONS, 3);
    /** The volume of the effects. */
    static final MenuOption<Game> EFFECTS = get(MenuPages.OPTIONS, 4);
    /** The rumble. */
    static final MenuOption<Game> RUMBLE = get(MenuPages.OPTIONS, 5);
    /** The language. */
    static final MenuOption<Game> LANGUAGE = get(MenuPages.OPTIONS, 6);

    /**
     * Returns an option.
     *
     * @param page The page.
     * @param rank Its rank on the page.
     * @return The option.
     */
    private static MenuOption<Game> get(int page, int rank)
    {
        return MenuScene.PAGES.get(page).get(rank);
    }

    /**
     * Returns the options of every page.
     *
     * @return The options.
     */
    static List<MenuOption<Game>> all()
    {
        return MenuScene.PAGES.stream().flatMap(List::stream).toList();
    }

    /**
     * Private constructor.
     */
    private Options()
    {
        throw new UnsupportedOperationException();
    }
}
