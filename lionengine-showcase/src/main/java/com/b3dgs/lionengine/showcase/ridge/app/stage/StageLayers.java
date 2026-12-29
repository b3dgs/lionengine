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
package com.b3dgs.lionengine.showcase.ridge.app.stage;

/**
 * The layers of the stage, from the back to the front. The four first ones are those of the background files, and
 * {@link #WATER} is the one of the water files.
 */
final class StageLayers
{
    /** The line of hills or of isles nearest to the battle. */
    static final int NEAR = 3;
    /** The windmill, on the near line. */
    static final int MILL = NEAR + 1;
    /** The crates. */
    static final int CRATES = MILL + 1;
    /** The carts, behind the grass their wheels stand in. */
    static final int CARTS = CRATES + 1;
    /** The ground. */
    static final int GROUND = CARTS + 1;
    /** The crops in flight. */
    static final int SHOTS = GROUND + 1;
    /** What flies over the shots, under the water. */
    static final int AIR = SHOTS + 1;
    /** The water, whose ripple moves every layer under it. */
    static final int WATER = AIR + 1;
    /** The crests of the water. */
    static final int CRESTS = WATER + 1;
    /** The marks of the carts and of the shots out of the frame. */
    static final int MARKS = CRESTS + 1;
    /** Number of layers. */
    static final int COUNT = MARKS + 1;

    /**
     * Private constructor.
     */
    private StageLayers()
    {
        throw new UnsupportedOperationException();
    }
}
