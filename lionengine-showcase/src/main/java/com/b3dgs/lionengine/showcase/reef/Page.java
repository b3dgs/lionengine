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
package com.b3dgs.lionengine.showcase.reef;

import java.util.Arrays;

/**
 * The pages of the menu and their options, in their order on screen.
 */
enum Page
{
    /** The main page: who plays, the maze, the difficulty and the lives, then, after a gap, the start. */
    MAIN("page.main",
         Option.PLAYERS,
         Option.SIDE,
         Option.JELLIES,
         Option.MAZE,
         Option.DIFFICULTY,
         Option.LIVES,
         Option.PLAY,
         Option.OPTIONS,
         Option.QUIT),
    /** The options: display, sound, language and keys. */
    OPTIONS("page.options",
            Option.DISPLAY,
            Option.RESOLUTION,
            Option.MUSIC,
            Option.EFFECTS,
            Option.CRT,
            Option.LANGUAGE,
            Option.KEYS,
            Option.BACK),
    /** The standard CRT: on or off, and its four parameters. */
    CRT("page.crt",
        Option.CRT_ON,
        Option.SCANLINE,
        Option.MASK,
        Option.CURVATURE,
        Option.VIGNETTE,
        Option.BACK),
    /** The keys of the players. */
    KEYS("page.keys",
         Option.P1_UP,
         Option.P1_LEFT,
         Option.P1_DOWN,
         Option.P1_RIGHT,
         Option.P2_UP,
         Option.P2_LEFT,
         Option.P2_DOWN,
         Option.P2_RIGHT,
         Option.BACK);

    /** Key of the text of the heading shown under the title. */
    private final String heading;
    /** The pages, by ordinal. */
    private static final Page[] VALUES = values();
    /** Options, in their order on screen. */
    private final Option[] options;

    /**
     * Creates a page.
     *
     * @param heading The key of the text of the heading shown under the title.
     * @param options The options, in their order on screen.
     */
    Page(String heading, Option... options)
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
    static Option[][] getRows()
    {
        final Option[][] rows = new Option[VALUES.length][];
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
    Option[] getAll()
    {
        return options.clone();
    }

    /**
     * Returns the options the platform offers, in their order on screen.
     *
     * @param game The game.
     * @return The options, without the CRT where it is not offered.
     */
    Option[] getOptions(Game game)
    {
        return Arrays.stream(options).filter(option -> option.isAvailable(game)).toArray(Option[]::new);
    }

    /**
     * Returns the page that {@code ESCAPE} or {@link Option#BACK} goes back to.
     *
     * @return The parent page, itself for the main page.
     */
    Page getParent()
    {
        return this == KEYS || this == CRT ? OPTIONS : MAIN;
    }
}
