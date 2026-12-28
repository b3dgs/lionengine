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
package com.b3dgs.lionengine.render;

/**
 * Rules of {@code HQ2X} and {@code HQ3X} made for the tests of the renderers, which do not depend on the module of the
 * hqx rules (ADR-0045, ADR-0567): not those of hqx, but valid, and different for each scale, state and pixel.
 */
public final class TestHqxRules implements HqxRules
{
    /** Number of neighbours of a pixel, itself included. */
    private static final int NEIGHBOURS = 9;

    /**
     * Packs a slot.
     *
     * @param neighbour The neighbour.
     * @param weight The weight.
     * @return The slot.
     */
    private static int slot(int neighbour, int weight)
    {
        return neighbour % NEIGHBOURS * Hqx.SLOT_BASE + weight;
    }

    /**
     * Creates the rules.
     */
    public TestHqxRules()
    {
        super();
    }

    @Override
    public int getRule(int scale, int pattern, int edges, int pixel)
    {
        return slot(Hqx.CENTER, 8) | slot(pattern + pixel, 5) << 8 | slot(edges + scale * pixel, 3) << 16;
    }
}
