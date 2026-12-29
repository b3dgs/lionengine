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
package com.b3dgs.lionengine.showcase.ridge.app.save;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.EnumSet;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.showcase.ridge.Landscape;

/**
 * Tests the landscape of a match from the one asked for.
 */
final class LandTest
{
    /**
     * Each land gives its landscape, the random one every landscape from the seeds, negative ones included.
     */
    @Test
    void testLandscape()
    {
        for (final Landscape landscape : Landscape.values())
        {
            assertEquals(landscape, Land.valueOf(landscape.name()).getLandscape(-5L));
        }
        final EnumSet<Landscape> drawn = EnumSet.noneOf(Landscape.class);
        for (long seed = -2L; seed < 1L; seed++)
        {
            drawn.add(Land.RANDOM.getLandscape(seed));
        }
        assertEquals(EnumSet.allOf(Landscape.class), drawn);
    }
}
