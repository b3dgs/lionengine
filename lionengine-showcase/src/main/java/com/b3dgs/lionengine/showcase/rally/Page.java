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
package com.b3dgs.lionengine.showcase.rally;

import java.util.Arrays;

/**
 * The pages of the menu: the options of each one, in their order on screen, and the page each one goes back to. The
 * heading of a page is the text of its key in the language of the player (ADR-0204).
 */
enum Page
{
    /**
     * The main page: who plays, the skill of the computer and the speed, then, after a gap, the start, the options and
     * the end.
     */
    MAIN("page.main",
         MenuOption.MODE,
         MenuOption.DIFFICULTY,
         MenuOption.SPEED,
         MenuOption.PLAY,
         MenuOption.OPTIONS,
         MenuOption.QUIT),
    /** The options: the paddles, the view, the display, the CRT and the keys. */
    OPTIONS("page.options",
            MenuOption.SMOOTHNESS,
            MenuOption.LENGTH,
            MenuOption.VIEW,
            MenuOption.DISPLAY,
            MenuOption.RESOLUTION,
            MenuOption.CRT,
            MenuOption.LANGUAGE,
            MenuOption.KEYS,
            MenuOption.BACK),
    /** The standard CRT: on or off, and its four parameters. */
    CRT("page.crt",
        MenuOption.ENABLED,
        MenuOption.SCANLINES,
        MenuOption.MASK,
        MenuOption.CURVATURE,
        MenuOption.VIGNETTE,
        MenuOption.BACK),
    /** The keys of the keyboard player. */
    KEYS("page.keys",
         MenuOption.UP,
         MenuOption.DOWN,
         MenuOption.LEFT,
         MenuOption.RIGHT,
         MenuOption.SERVE,
         MenuOption.BACK);

    /** Key of the text of the heading shown under the title. */
    private final String heading;
    /** The pages, by ordinal. */
    private static final Page[] VALUES = values();
    /** Options, in their order on screen. */
    private final MenuOption[] options;

    /**
     * Creates a page.
     *
     * @param heading The key of the text of the heading shown under the title.
     * @param options The options, in their order on screen.
     */
    Page(String heading, MenuOption... options)
    {
        this.heading = heading;
        this.options = options;
    }

    /**
     * Returns the heading shown under the title, in the language of the player.
     *
     * @param game The game.
     * @return The heading.
     */
    String getHeading(Game game)
    {
        return game.getStrings().get(heading);
    }

    /**
     * Returns the options of every page, in their order on screen, the platform offering them or not.
     *
     * @return The options of each page, by the ordinal of the page.
     */
    static MenuOption[][] getRows()
    {
        final MenuOption[][] rows = new MenuOption[VALUES.length][];
        for (int i = 0; i < rows.length; i++)
        {
            rows[i] = VALUES[i].getAll();
        }
        return rows;
    }

    /**
     * Returns a page from its ordinal.
     *
     * @param index The ordinal of the page.
     * @return The page, {@code null} for none.
     */
    static Page of(int index)
    {
        return index >= 0 && index < VALUES.length ? VALUES[index] : null;
    }

    /**
     * Returns every option of the page, in their order on screen, the platform offering them or not.
     *
     * @return The options.
     */
    MenuOption[] getAll()
    {
        return options.clone();
    }

    /**
     * Returns the options the platform offers, in their order on screen.
     *
     * @param game The game.
     * @return The options, without the CRT where it is not offered.
     */
    MenuOption[] getOptions(Game game)
    {
        return Arrays.stream(options).filter(option -> option.isAvailable(game)).toArray(MenuOption[]::new);
    }

    /**
     * Returns the page that {@code ESCAPE} or {@link MenuOption#BACK} goes back to.
     *
     * @return The parent page, itself for the main page.
     */
    Page getParent()
    {
        final Page parent;
        if (this == KEYS || this == CRT)
        {
            parent = OPTIONS;
        }
        else
        {
            parent = MAIN;
        }
        return parent;
    }

    /**
     * Returns the option of the parent page that opens this page.
     *
     * @return The option, {@link MenuOption#OPTIONS} for the main page.
     */
    MenuOption getOpener()
    {
        final MenuOption opener;
        if (this == KEYS)
        {
            opener = MenuOption.KEYS;
        }
        else
        {
            opener = this == CRT ? MenuOption.CRT : MenuOption.OPTIONS;
        }
        return opener;
    }
}
