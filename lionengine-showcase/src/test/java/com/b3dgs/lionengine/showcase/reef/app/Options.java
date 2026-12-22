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
package com.b3dgs.lionengine.showcase.reef.app;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.showcase.MenuOption;

/**
 * The options of the menu by name, for the tests: each is the option of {@link MenuScene#PAGES} with its label.
 */
final class Options
{
    /** Number of players. */
    static final MenuOption<Game> PLAYERS = find("option.players");
    /** Side of the players. */
    static final MenuOption<Game> SIDE = find("option.side");
    /** Maze of the first level. */
    static final MenuOption<Game> MAZE = find("option.maze");
    /** Skill of the computer. */
    static final MenuOption<Game> DIFFICULTY = find("option.difficulty");
    /** Lives at the start. */
    static final MenuOption<Game> LIVES = find("option.lives");
    /** Starts a game. */
    static final MenuOption<Game> PLAY = find("option.play");
    /** Opens the options. */
    static final MenuOption<Game> OPTIONS = find("option.options");
    /** Music volume. */
    static final MenuOption<Game> MUSIC = find("option.music");
    /** The standard CRT, where the platform offers it. */
    static final MenuOption<Game> CRT = find("option.crt");
    /** Language of the texts. */
    static final MenuOption<Game> LANGUAGE = find("option.language");
    /** The CRT on or off, on its page. */
    static final MenuOption<Game> CRT_ON = find("option.enabled");
    /** Strength of the scanlines of the CRT. */
    static final MenuOption<Game> SCANLINE = find("option.scanlines");
    /** Strength of the aperture grille of the CRT. */
    static final MenuOption<Game> MASK = find("option.mask");
    /** Darkness of the corners of the CRT. */
    static final MenuOption<Game> VIGNETTE = find("option.vignette");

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
     * Returns the options of a page the platform offers, in their order on screen.
     *
     * @param game The game.
     * @param page The rank of the page.
     * @return The options shown.
     */
    static List<MenuOption<Game>> offered(Game game, int page)
    {
        final List<MenuOption<Game>> options = new ArrayList<>(MenuScene.PAGES.get(page));
        options.removeIf(option -> !option.isAvailable(game));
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
