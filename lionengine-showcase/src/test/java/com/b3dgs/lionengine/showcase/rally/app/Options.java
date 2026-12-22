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
package com.b3dgs.lionengine.showcase.rally.app;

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
    /** Skill of the computer, only when it plays. */
    static final MenuOption<Game> DIFFICULTY = find("option.difficulty");
    /** Game speed. */
    static final MenuOption<Game> SPEED = find("option.speed");
    /** Starts a match. */
    static final MenuOption<Game> PLAY = find("option.play");
    /** Opens the options. */
    static final MenuOption<Game> OPTIONS = find("option.options");
    /** Quits the game. */
    static final MenuOption<Game> QUIT = find("option.quit");
    /** Smoothness of the paddles of the players. */
    static final MenuOption<Game> SMOOTHNESS = find("option.smoothness");
    /** Paddle length, or the shrink mode. */
    static final MenuOption<Game> LENGTH = find("option.length");
    /** View of the court. */
    static final MenuOption<Game> VIEW = find("option.view");
    /** Window, full window or full screen. */
    static final MenuOption<Game> DISPLAY = find("option.display");
    /** Window size, or display mode in full screen. */
    static final MenuOption<Game> RESOLUTION = find("option.resolution");
    /** The standard CRT, where the platform offers it. */
    static final MenuOption<Game> CRT = find("option.crt");
    /** Language of the texts. */
    static final MenuOption<Game> LANGUAGE = find("option.language");
    /** Opens the keys. */
    static final MenuOption<Game> KEYS = find("option.keys");
    /** The CRT on or off, on its page. */
    static final MenuOption<Game> ENABLED = find("option.enabled");
    /** Strength of the scanlines of the CRT. */
    static final MenuOption<Game> SCANLINES = find("option.scanlines");
    /** Curvature of the CRT. */
    static final MenuOption<Game> CURVATURE = find("option.curvature");
    /** Key serving the ball. */
    static final MenuOption<Game> SERVE = find("option.serve");
    /** Back to the previous page. */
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
