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
package com.b3dgs.lionengine.showcase.launcher.app;

import com.b3dgs.lionengine.showcase.bog.app.BogAndBone;
import com.b3dgs.lionengine.showcase.coast.app.CopperCoast;
import com.b3dgs.lionengine.showcase.colonnade.MoonlitColonnade;
import com.b3dgs.lionengine.showcase.fell.app.CrimsonFell;
import com.b3dgs.lionengine.showcase.hollow.app.GrimHollow;
import com.b3dgs.lionengine.showcase.launcher.CatalogGame;
import com.b3dgs.lionengine.showcase.meadow.app.FoxHop;
import com.b3dgs.lionengine.showcase.nebula.app.StarMoth;
import com.b3dgs.lionengine.showcase.rally.app.NeonRally;
import com.b3dgs.lionengine.showcase.reef.app.PearlPuff;
import com.b3dgs.lionengine.showcase.ridge.app.WindfallRidge;

/**
 * The desktop program of each game, the one class of the launcher that names the games.
 */
final class DesktopGames
{
    /**
     * Returns the program of a game. The {@code switch} covers the whole catalog: a new game does not compile without
     * its line.
     *
     * @param game The game.
     * @return Its program, given the launch arguments.
     */
    // CHECKSTYLE IGNORE LINE: CyclomaticComplexity
    @SuppressWarnings("java:S1541")
    static Program get(CatalogGame game)
    {
        return switch (game)
        {
            case FOX_HOP -> FoxHop::main;
            case CRIMSON_FELL -> CrimsonFell::main;
            case WINDFALL_RIDGE -> WindfallRidge::main;
            case GRIM_HOLLOW -> GrimHollow::main;
            case COPPER_COAST -> CopperCoast::main;
            case STAR_MOTH -> StarMoth::main;
            case BOG_AND_BONE -> BogAndBone::main;
            case PEARL_PUFF -> PearlPuff::main;
            case NEON_RALLY -> NeonRally::main;
            case MOONLIT_COLONNADE -> MoonlitColonnade::main;
        };
    }

    /**
     * Private constructor.
     */
    private DesktopGames()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * The program of a game.
     */
    @FunctionalInterface
    interface Program
    {
        /**
         * Runs the game until it ends.
         *
         * @param arguments The launch arguments.
         */
        void run(String... arguments);
    }
}
