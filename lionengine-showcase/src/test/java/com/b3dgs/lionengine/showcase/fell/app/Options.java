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
package com.b3dgs.lionengine.showcase.fell.app;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.showcase.MenuOption;

/**
 * The options of the menu by name, for the tests: each is the option of {@link MenuScene#PAGES} with its label.
 */
final class Options
{
    /** Who plays. */
    static final MenuOption<Game> MODE = find("option.mode");
    /** How well the computer fights. */
    static final MenuOption<Game> DIFFICULTY = find("option.difficulty");
    /** The rounds to win. */
    static final MenuOption<Game> ROUNDS = find("option.rounds");
    /** The weather of a match. */
    static final MenuOption<Game> WEATHER = find("option.weather");
    /** Opens the page that arms the crimson soldier. */
    static final MenuOption<Game> LEFT = find("option.soldier.left");
    /** Opens the page that arms the azure soldier. */
    static final MenuOption<Game> RIGHT = find("option.soldier.right");
    /** Starts a match. */
    static final MenuOption<Game> PLAY = find("option.play");
    /** Opens the page of the special attacks. */
    static final MenuOption<Game> MOVES = find("option.moves");
    /** Opens the options. */
    static final MenuOption<Game> OPTIONS = find("option.options");
    /** Quits the game. */
    static final MenuOption<Game> QUIT = find("option.quit");
    /** The CRT, where the platform offers it. */
    static final MenuOption<Game> CRT = find("option.crt");
    /** The music volume. */
    static final MenuOption<Game> MUSIC = find("option.music");
    /** The effects volume. */
    static final MenuOption<Game> EFFECTS = find("option.effects");
    /** What a blow shows. */
    static final MenuOption<Game> GORE = find("option.gore");
    /** The rumble. */
    static final MenuOption<Game> RUMBLE = find("option.rumble");
    /** Opens the keys of the crimson player. */
    static final MenuOption<Game> KEYS_LEFT = find("option.keys.left");
    /** Opens the keys of the azure player. */
    static final MenuOption<Game> KEYS_RIGHT = find("option.keys.right");
    /** The language. */
    static final MenuOption<Game> LANGUAGE = find("option.language");

    /**
     * Returns the first option of the pages with a label.
     *
     * @param label The key of the text of the label.
     * @return The option.
     */
    private static MenuOption<Game> find(String label)
    {
        for (int page = 0; page < MenuScene.PAGES.size(); page++)
        {
            for (final MenuOption<Game> option : MenuScene.PAGES.get(page))
            {
                if (option.label().equals(label))
                {
                    return option;
                }
            }
        }
        throw new IllegalArgumentException(label);
    }

    /**
     * Returns the option of a page with a label.
     *
     * @param page The rank of the page.
     * @param label The key of the text of the label.
     * @return The option.
     */
    static MenuOption<Game> find(int page, String label)
    {
        return MenuScene.PAGES.get(page)
                              .stream()
                              .filter(option -> option.label().equals(label))
                              .findFirst()
                              .orElseThrow();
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
     * Private constructor.
     */
    private Options()
    {
        throw new UnsupportedOperationException();
    }
}
