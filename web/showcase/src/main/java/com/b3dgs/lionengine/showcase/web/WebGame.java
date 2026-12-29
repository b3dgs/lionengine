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
package com.b3dgs.lionengine.showcase.web;

import java.util.Locale;

import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.Showcase;

/**
 * Games of the page (REQ-DOC-001, ADR-0554).
 *
 * @since 11.0.0
 */
enum WebGame
{
    /** Fox Hop. */
    FOX_HOP("Fox Hop", "meadow", com.b3dgs.lionengine.showcase.meadow.app.Game::create),
    /** Pearl Puff, a new maze at each launch. */
    PEARL_PUFF("Pearl Puff", "reef", (context, resources) ->
        com.b3dgs.lionengine.showcase.reef.app.Game.create(context, resources, context.getClock().nanoTime())),
    /** Star Moth. */
    STAR_MOTH("Star Moth", "nebula", com.b3dgs.lionengine.showcase.nebula.app.Game::create),
    /** Neon Rally, other rebounds at each launch. */
    NEON_RALLY("Neon Rally", "rally", (context, resources) ->
        com.b3dgs.lionengine.showcase.rally.app.Game.create(context, resources, context.getClock().nanoTime())),
    /** Grim Hollow. */
    GRIM_HOLLOW("Grim Hollow", "hollow", com.b3dgs.lionengine.showcase.hollow.app.Game::create),
    /** Bog and Bone, without its network play: a page opens no socket. */
    BOG_AND_BONE("Bog and Bone", "bog", (context, resources) ->
    {
        final com.b3dgs.lionengine.showcase.bog.app.Game game =
            com.b3dgs.lionengine.showcase.bog.app.Game.create(context, resources);
        game.disableNetwork();
        return game;
    }),
    /** Copper Coast. */
    COPPER_COAST("Copper Coast", "coast", com.b3dgs.lionengine.showcase.coast.app.Game::create),
    /** Crimson Fell. */
    CRIMSON_FELL("Crimson Fell", "fell", com.b3dgs.lionengine.showcase.fell.app.Game::create),
    /** Windfall Ridge, without its network match: a page opens no socket. */
    WINDFALL_RIDGE("Windfall Ridge", "ridge", (context, resources) ->
    {
        final com.b3dgs.lionengine.showcase.ridge.app.Game game =
            com.b3dgs.lionengine.showcase.ridge.app.Game.create(context, resources);
        game.disableNetwork();
        return game;
    });

    /** Logical width of every game, in pixels. */
    static final int WIDTH = 640;
    /** Logical height of every game, in pixels. */
    static final int HEIGHT = 360;

    /**
     * Finds the game of an address.
     *
     * @param name The title in lower case, with dashes, such as {@code fox-hop}.
     * @return The game, the first one if the name is of none.
     */
    static WebGame find(String name)
    {
        for (final WebGame game : values())
        {
            if (game.title.toLowerCase(Locale.ROOT).replace(' ', '-').equals(name))
            {
                return game;
            }
        }
        return FOX_HOP;
    }

    /** Title. */
    private final String title;
    /** Folder of its files. */
    private final String folder;
    /** Creates the game. */
    private final Factory factory;

    /**
     * Creates a game.
     *
     * @param title The title.
     * @param folder The folder of its files, the name of its package.
     * @param factory Creates it.
     */
    WebGame(String title, String folder, Factory factory)
    {
        this.title = title;
        this.folder = folder;
        this.factory = factory;
    }

    /**
     * Gives the title.
     *
     * @return The title.
     */
    String getTitle()
    {
        return title;
    }

    /**
     * Gives the folder of the files.
     *
     * @return The folder.
     */
    String getFolder()
    {
        return folder;
    }

    /**
     * Creates the game.
     *
     * @param context What the launcher gives.
     * @param resources The files of the game.
     * @return The game.
     */
    Showcase create(GameContext context, Resources resources)
    {
        return factory.create(context, resources);
    }

    /**
     * Creates a game.
     */
    @FunctionalInterface
    private interface Factory
    {
        /**
         * Creates the game.
         *
         * @param context What the launcher gives.
         * @param resources The files of the game.
         * @return The game.
         */
        Showcase create(GameContext context, Resources resources);
    }
}
