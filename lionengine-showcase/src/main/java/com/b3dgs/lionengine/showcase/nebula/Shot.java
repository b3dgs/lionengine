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
package com.b3dgs.lionengine.showcase.nebula;

import com.b3dgs.lionengine.ecs.TraitType;

/**
 * Game trait of a bullet of the moth or of a weapon pickup: the weapon it belongs to, which gives the damage of the
 * bullet and the weapon a pickup hands over.
 */
final class Shot
{
    /** Type of the trait. */
    static final TraitType<Shot> TYPE = new TraitType<>()
    {
        @Override
        public Shot create()
        {
            return new Shot();
        }

        @Override
        public void reset(Shot trait)
        {
            trait.setWeapon(Weapon.BOLT);
        }
    };

    /** The weapon. */
    private Weapon weapon = Weapon.BOLT;

    /**
     * Creates the trait.
     */
    Shot()
    {
        super();
    }

    /**
     * Sets the weapon.
     *
     * @param weapon The weapon.
     */
    void setWeapon(Weapon weapon)
    {
        this.weapon = weapon;
    }

    /**
     * Returns the weapon.
     *
     * @return The weapon of the bullet or of the pickup.
     */
    Weapon getWeapon()
    {
        return weapon;
    }
}
