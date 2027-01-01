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
package com.b3dgs.lionengine.showcase.bog.app;

/**
 * The layers the game draws in, from the farthest to the nearest, and the colors its scenes, its panel and its world
 * share.
 */
final class Paint
{
    /** Layer of the ground. */
    static final int GROUND_LAYER = 1;
    /** Layer of the water. */
    static final int WATER_LAYER = 2;
    /** Layer of the mountains. */
    static final int MOUNTAINS_LAYER = 3;
    /** Layer of the forest. */
    static final int FOREST_LAYER = 4;
    /** Layer of the selection marks. */
    static final int MARK_LAYER = 5;
    /** Layer of the buildings, the mines, the units and what covers them: the shots, the particles, the fog. */
    static final int ACTOR_LAYER = 6;
    /** Layer of the health bars and the selection box. */
    static final int BAR_LAYER = 7;
    /** Layer of the frame of the top bar and the panel. */
    static final int FRAME_LAYER = 8;
    /** Layer of the overview of the minimap, over the frame. */
    static final int MINIMAP_LAYER = 9;
    /** Layer of the marks over the minimap. */
    static final int MINIMAP_MARK_LAYER = 10;
    /** Layer of the texts. */
    static final int TEXT_LAYER = 10;

    /** Bone white, the color of the texts. */
    static final int BONE = 0xFFE6DEC6;
    /** Ember, the color of what is chosen. */
    static final int EMBER = 0xFFE8A040;
    /** Moss of the bog, the start of the title. */
    static final int MOSS = 0xFF9CC45A;
    /** Ash, the color of the headings and the help. */
    static final int ASH = 0xFF8C8698;
    /** Color of an option that does not apply. */
    static final int DIM = 0xFF5C566A;
    /** Color of the selection box and of a whole health bar. */
    static final int GREEN = 0xFF56DC56;
    /** Color of a health bar above a quarter. */
    static final int YELLOW = 0xFFF0D040;
    /** Color of a health bar below a quarter. */
    static final int RED = 0xFFE04034;
    /** Color of the side 1. */
    static final int CRIMSON = 0xFFB02424;
    /** Color of the side 2. */
    static final int AZURE = 0xFF3070C8;

    /** Health of a gauge shown green, in parts of the whole. */
    private static final double HEALTHY = 0.5;
    /** Health of a gauge shown yellow, in parts of the whole. */
    private static final double HURT = 0.25;

    /**
     * Returns the color of a health gauge.
     *
     * @param part The health left, in parts of the whole.
     * @return Green above half, yellow above a quarter, red below.
     */
    static int healthColor(double part)
    {
        final int color;
        if (part > HEALTHY)
        {
            color = GREEN;
        }
        else
        {
            color = part > HURT ? YELLOW : RED;
        }
        return color;
    }

    /**
     * Returns the color of a side.
     *
     * @param side The side.
     * @return Crimson for the side 1, azure for the side 2.
     */
    static int sideColor(int side)
    {
        return side == 1 ? CRIMSON : AZURE;
    }

    /**
     * Private constructor.
     */
    private Paint()
    {
        throw new UnsupportedOperationException();
    }
}
