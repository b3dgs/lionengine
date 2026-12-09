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
package com.b3dgs.lionengine.showcase.bog;

/**
 * The price of a kind (ADR-0272, "Units and buildings"): its gold, its wood and the time to train it or to build it.
 *
 * @param gold The gold.
 * @param wood The wood.
 * @param seconds The time to train the unit, or the work to build the building, in seconds.
 */
record Price(int gold, int wood, double seconds)
{
    // Value type of the kinds.
}
