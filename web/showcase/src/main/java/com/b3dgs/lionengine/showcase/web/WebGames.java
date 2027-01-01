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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.Showcase;
import com.b3dgs.lionengine.showcase.launcher.CatalogGame;

/**
 * Games of the page (REQ-DOC-001, ADR-0554): those of the catalog, the depth demonstration left out.
 *
 * @since 11.0.0
 */
final class WebGames
{
    /** Logical width of every game, in pixels. */
    static final int WIDTH = 640;
    /** Logical height of every game, in pixels. */
    static final int HEIGHT = 360;

    /**
     * Returns the games a page runs.
     *
     * @return The games, in the order of the catalog.
     */
    static List<CatalogGame> getGames()
    {
        final List<CatalogGame> games = new ArrayList<>();
        for (final CatalogGame game : CatalogGame.values())
        {
            if (game != CatalogGame.MOONLIT_COLONNADE)
            {
                games.add(game);
            }
        }
        return games;
    }

    /**
     * Finds the game of an address.
     *
     * @param identifier The identifier of the game, such as {@code fox-hop}.
     * @return The game, {@code null} if the page has none of this name.
     */
    static CatalogGame find(String identifier)
    {
        final CatalogGame game = CatalogGame.find(identifier);
        return getGames().contains(game) ? game : null;
    }

    /**
     * Creates a game. The {@code switch} covers the whole catalog: a new game does not compile without its line. Pearl
     * Puff has a new maze and Neon Rally other rebounds at each launch; Windfall Ridge comes without its network match,
     * since a page opens no socket; Bog and Bone joins a host over WebSocket ({@link WebShowcase}).
     *
     * @param game The game.
     * @param context What the launcher gives.
     * @param resources The files of the game.
     * @return The game.
     * @throws IllegalArgumentException If the page does not run the game.
     */
    static Showcase create(CatalogGame game, GameContext context, Resources resources)
    {
        final long seed = context.getClock().nanoTime();
        return switch (game)
        {
            case FOX_HOP -> com.b3dgs.lionengine.showcase.meadow.app.Game.create(context, resources);
            case CRIMSON_FELL -> com.b3dgs.lionengine.showcase.fell.app.Game.create(context, resources);
            case WINDFALL_RIDGE -> com.b3dgs.lionengine.showcase.ridge.app.Game.create(context, resources);
            case GRIM_HOLLOW -> com.b3dgs.lionengine.showcase.hollow.app.Game.create(context, resources);
            case COPPER_COAST -> com.b3dgs.lionengine.showcase.coast.app.Game.create(context, resources);
            case STAR_MOTH -> com.b3dgs.lionengine.showcase.nebula.app.Game.create(context, resources);
            case BOG_AND_BONE -> com.b3dgs.lionengine.showcase.bog.app.Game.create(context, resources);
            case PEARL_PUFF -> com.b3dgs.lionengine.showcase.reef.app.Game.create(context, resources, seed);
            case NEON_RALLY -> com.b3dgs.lionengine.showcase.rally.app.Game.create(context, resources, seed);
            case MOONLIT_COLONNADE -> throw new IllegalArgumentException("Not in a page: " + game.getTitle());
        };
    }

    /**
     * Private constructor.
     */
    private WebGames()
    {
        throw new UnsupportedOperationException();
    }
}
