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
 * The values of a kind in a fight (ADR-0272, "Units and buildings"; ADR-0286): its health, its armor, the damage of a
 * blow or a shot, the time of an attack, its range and its sight. A blow or a shot takes {@code max(1, damage -
 * armor)} health, the same rule for the buildings.
 *
 * @param health The health when whole.
 * @param armor The armor.
 * @param damage The damage of a blow or a shot; {@code 0} for a building.
 * @param attack The time of an attack, in seconds; {@code 0} for a building.
 * @param range The range, in meters between centers (to the nearest point of a footprint for a building); {@code 0}
 *            for a building.
 * @param sight The sight, in cells.
 */
record Arms(int health, int armor, int damage, double attack, double range, int sight)
{
    /**
     * Returns the values of a building, which does not attack.
     *
     * @param health The health when whole.
     * @param armor The armor.
     * @param sight The sight, in cells.
     * @return The values.
     */
    static Arms wall(int health, int armor, int sight)
    {
        return new Arms(health, armor, 0, 0.0, 0.0, sight);
    }
}
