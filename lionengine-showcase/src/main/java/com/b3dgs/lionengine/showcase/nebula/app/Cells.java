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
package com.b3dgs.lionengine.showcase.nebula.app;

import com.b3dgs.lionengine.showcase.nebula.Weapon;

/**
 * The cells of the sheets drawn without an animation: those of the effects sheet, after its animations, and those of
 * the rocks sheet.
 */
final class Cells
{
    /** Rocks sheet: the rock. */
    static final int ROCK = 0;
    /** Rocks sheet: the pebble. */
    static final int PEBBLE = 1;
    /** Effects sheet: a shield held. */
    static final int SHIELD_HELD = 13;
    /** Effects sheet: a shield lost. */
    static final int SHIELD_LOST = 14;

    /** Effects sheet: the bolt. */
    private static final int BOLT = 12;
    /** Effects sheet: the bullet of the spread. */
    private static final int SPREAD = 15;
    /** Effects sheet: the bullet of the all-round. */
    private static final int AROUND = 16;
    /** Effects sheet: the icon of the first weapon; the icons follow the order of the weapons. */
    private static final int ICONS = 17;

    /**
     * Returns the cell of the bullet of a weapon in the effects sheet.
     *
     * @param weapon The weapon.
     * @return The cell.
     */
    static int getBullet(Weapon weapon)
    {
        return switch (weapon)
        {
            case BOLT -> BOLT;
            case SPREAD -> SPREAD;
            case AROUND -> AROUND;
        };
    }

    /**
     * Returns the cell of the icon of a weapon in the effects sheet, shown by the display and on the pickup.
     *
     * @param weapon The weapon.
     * @return The cell.
     */
    static int getIcon(Weapon weapon)
    {
        return ICONS + weapon.ordinal();
    }

    /**
     * Private constructor.
     */
    private Cells()
    {
        throw new UnsupportedOperationException();
    }
}
