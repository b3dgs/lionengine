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

/**
 * The pages of the menu and their options, in their order on screen.
 */
enum Page
{
    /** The main page: who plays, the maze, and the start. */
    MAIN("A LIONENGINE SHOWCASE",
         Option.PLAYERS,
         Option.SIDE,
         Option.JELLIES,
         Option.MAZE,
         Option.PLAY,
         Option.OPTIONS,
         Option.QUIT),
    /** The options: difficulty, lives, display and sound. */
    OPTIONS("OPTIONS",
            Option.DIFFICULTY,
            Option.LIVES,
            Option.DISPLAY,
            Option.RESOLUTION,
            Option.MUSIC,
            Option.EFFECTS,
            Option.KEYS,
            Option.BACK),
    /** The keys of the players. */
    KEYS("KEYS",
         Option.P1_UP,
         Option.P1_LEFT,
         Option.P1_DOWN,
         Option.P1_RIGHT,
         Option.P2_UP,
         Option.P2_LEFT,
         Option.P2_DOWN,
         Option.P2_RIGHT,
         Option.BACK);

    /** Heading shown under the title. */
    private final String heading;
    /** Options, in their order on screen. */
    private final Option[] options;

    /**
     * Creates a page.
     *
     * @param heading The heading shown under the title.
     * @param options The options, in their order on screen.
     */
    Page(String heading, Option... options)
    {
        this.heading = heading;
        this.options = options;
    }

    /**
     * Returns the heading shown under the title.
     *
     * @return The heading.
     */
    String getHeading()
    {
        return heading;
    }

    /**
     * Returns the number of options.
     *
     * @return The number.
     */
    int size()
    {
        return options.length;
    }

    /**
     * Returns an option.
     *
     * @param index The index, in their order on screen.
     * @return The option.
     */
    Option get(int index)
    {
        return options[index];
    }

    /**
     * Returns the index of an option.
     *
     * @param option The option.
     * @return The index, {@code 0} if the option is not on the page.
     */
    int indexOf(Option option)
    {
        int index = 0;
        for (int i = 0; i < options.length; i++)
        {
            if (options[i] == option)
            {
                index = i;
            }
        }
        return index;
    }

    /**
     * Returns the page that {@code ESCAPE} or {@link Option#BACK} goes back to.
     *
     * @return The parent page, itself for the main page.
     */
    Page getParent()
    {
        return this == KEYS ? OPTIONS : MAIN;
    }
}
