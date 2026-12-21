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
package com.b3dgs.lionengine.showcase.coast;

/**
 * The road rolling by itself behind the menu (ADR-0454).
 */
final class Attract
{
    /**
     * Creates the attract mode.
     *
     * @param game The game.
     */
    Attract(Game game)
    {
        super();
    }

    /**
     * Advances the drive by one update step.
     *
     * @param stepSeconds The step, in seconds.
     */
    void update(double stepSeconds)
    {
        // Filled in by the race batch.
    }

    /**
     * Draws the road on the layers below the menu.
     *
     * @param alpha The position of the frame between the last two steps, in {@code [0, 1]}.
     */
    void render(double alpha)
    {
        // Filled in by the race batch.
    }
}
