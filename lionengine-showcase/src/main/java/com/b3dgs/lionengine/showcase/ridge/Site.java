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
package com.b3dgs.lionengine.showcase.ridge;

/**
 * What the rules of a match act on.
 *
 * @param space The world with its traits.
 * @param ground The ground.
 * @param water The water.
 * @param wind The wind.
 * @param events What happens in the step.
 */
record Site(Space space, Ground ground, Water water, Wind wind, Events events)
{
    /**
     * Creates the site of a match: a new world over a ground, the water at rest, no wind.
     *
     * @param ground The ground.
     * @param seed The seed of the random source of the world.
     * @param events What happens in the step.
     * @return The site.
     */
    static Site create(Ground ground, long seed, Events events)
    {
        return new Site(new Space(ground.getMap(), seed), ground, new Water(), new Wind(), events);
    }
}
